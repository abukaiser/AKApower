package com.akapower.monitor.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NetworkUsageQueryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private fun resolve(uid: Int) = ResolvedUid("uid$uid", emptyList(), RowKind.APP)

    /** Fake NetworkStatsManager: per network type, a list of (uid, rx, tx) buckets. */
    private class FakeSource(
        val wifi: List<Triple<Int, Long, Long>> = emptyList(),
        val mobile: List<Triple<Int, Long, Long>> = emptyList(),
        val failWifi: Throwable? = null,
        val failMobile: Throwable? = null,
    ) : StatsSource {
        val calls = mutableListOf<Pair<Int, String?>>()
        override fun forEachBucket(networkType: Int, subscriberId: String?, start: Long, end: Long, sink: (Int, Long, Long) -> Unit) {
            calls += networkType to subscriberId
            val (data, fail) = if (networkType == NetworkUsageQuery.TYPE_WIFI) wifi to failWifi else mobile to failMobile
            data.forEachIndexed { i, (uid, rx, tx) ->
                // Fail after the first bucket to prove partial results are discarded.
                if (fail != null && i == 1) throw fail
                sink(uid, rx, tx)
            }
            if (fail != null) throw fail
        }
    }

    private fun run(src: FakeSource, granted: () -> Boolean = { true }) = runBlocking {
        NetworkUsageQuery.query(context, UsageRange.TODAY, isGranted = granted, source = { src }, resolve = ::resolve)
    }

    @Test
    fun `wifi and mobile are queried separately with a null subscriber id`() {
        val src = FakeSource(
            wifi = listOf(Triple(10001, 1000L, 10L), Triple(10001, 500L, 5L)),
            mobile = listOf(Triple(10001, 70L, 7L), Triple(10002, 200L, 20L)),
        )
        val snap = run(src)
        assertEquals(listOf(NetworkUsageQuery.TYPE_WIFI to null, NetworkUsageQuery.TYPE_MOBILE to null), src.calls)
        val a = snap.rows.single { it.uid == 10001 }
        assertEquals(1500L to 15L, a.wifiRx to a.wifiTx)
        assertEquals(70L to 7L, a.mobileRx to a.mobileTx)
        val b = snap.rows.single { it.uid == 10002 }
        assertEquals(0L, b.wifi)
        assertEquals(220L, b.mobile)
        assertTrue(snap.wifiAvailable && snap.mobileAvailable)
    }

    @Test
    fun `mobile failure marks mobile unavailable, keeps wifi, and drops partial mobile buckets`() {
        val src = FakeSource(
            wifi = listOf(Triple(10001, 100L, 1L)),
            mobile = listOf(Triple(10001, 999L, 0L), Triple(10002, 5L, 0L)),
            failMobile = RuntimeException("modem stats offline"),
        )
        val snap = run(src)
        assertTrue(snap.wifiAvailable)
        assertFalse(snap.mobileAvailable)
        assertTrue(snap.mobileError!!.contains("modem stats offline"))
        assertEquals(0L, snap.rows.single().mobile) // the 999 bytes read before the failure are not kept
        assertEquals(101L, snap.rows.single().wifi)
    }

    @Test
    fun `both networks failing is a failed refresh`() {
        val src = FakeSource(failWifi = RuntimeException("a"), failMobile = RuntimeException("b"))
        try {
            run(src); fail("expected failure")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("no statistics"))
        }
    }

    @Test(expected = UsageAccessMissingException::class)
    fun `missing permission is reported as such, not as a failure`() {
        run(FakeSource(), granted = { false })
    }

    @Test
    fun `permission revoked during the query is reported as missing permission`() {
        var checks = 0
        val src = FakeSource(failWifi = SecurityException("denied"), failMobile = SecurityException("denied"))
        try {
            run(src, granted = { checks++ == 0 }) // granted at start, revoked afterwards
            fail("expected UsageAccessMissingException")
        } catch (_: UsageAccessMissingException) {
        }
    }

    @Test
    fun `no traffic gives an empty but available snapshot (real zero)`() {
        val snap = run(FakeSource())
        assertTrue(snap.rows.isEmpty())
        assertTrue(snap.wifiAvailable && snap.mobileAvailable)
        assertNull(snap.wifiError)
    }
}
