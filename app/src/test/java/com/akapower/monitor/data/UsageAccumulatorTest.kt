package com.akapower.monitor.data

import com.akapower.monitor.data.UsageAccumulator.Net
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageAccumulatorTest {

    private fun resolve(uid: Int) = ResolvedUid("uid$uid", listOf("pkg.$uid"), RowKind.APP)

    @Test
    fun `buckets of the same uid are summed once per network`() {
        val acc = UsageAccumulator()
        // querySummary returns several disjoint buckets per UID (fg/bg, metered, roaming...)
        acc.add(10100, Net.WIFI, 1_000, 100)
        acc.add(10100, Net.WIFI, 2_000, 200)
        acc.add(10100, Net.MOBILE, 500, 50)
        acc.add(10200, Net.MOBILE, 7, 3)

        val rows = acc.build(::resolve).associateBy { it.uid }
        val a = rows.getValue(10100)
        assertEquals(3_000, a.wifiRx)
        assertEquals(300, a.wifiTx)
        assertEquals(500, a.mobileRx)
        assertEquals(50, a.mobileTx)
        assertEquals(3_850, a.total)
        assertEquals(10, rows.getValue(10200).mobile)
        assertEquals(0, rows.getValue(10200).wifi)
    }

    @Test
    fun `grand total equals the sum of all buckets`() {
        val acc = UsageAccumulator()
        var expected = 0L
        for (i in 0 until 500) {
            val uid = 10000 + (i % 37)
            val net = if (i % 3 == 0) Net.MOBILE else Net.WIFI
            acc.add(uid, net, i * 11L, i * 3L)
            expected += i * 14L
        }
        assertEquals(expected, acc.build(::resolve).sumOf { it.total })
    }

    @Test
    fun `zero-traffic and negative buckets do not create or reduce rows`() {
        val acc = UsageAccumulator()
        acc.add(10300, Net.WIFI, 0, 0)
        acc.add(10400, Net.WIFI, 100, 0)
        acc.add(10400, Net.WIFI, -50, -1)
        val rows = acc.build(::resolve)
        assertEquals(listOf(10400), rows.map { it.uid })
        assertEquals(100, rows.single().wifi)
    }

    @Test
    fun `special uids are preserved`() {
        val acc = UsageAccumulator()
        acc.add(-4, Net.WIFI, 10, 0) // UID_REMOVED
        acc.add(-5, Net.MOBILE, 20, 0) // UID_TETHERING
        acc.add(0, Net.WIFI, 5, 0) // root
        assertTrue(acc.build(::resolve).map { it.uid }.containsAll(listOf(-4, -5, 0)))
    }

    @Test
    fun `sorting by wifi, mobile and total`() {
        val snap = UsageSnapshot(
            UsageRange.TODAY, 0, 1, 1, true, true, null, null,
            listOf(
                UidUsage(1, "a", emptyList(), RowKind.APP, 100, 0, 0, 0),
                UidUsage(2, "b", emptyList(), RowKind.APP, 0, 0, 300, 0),
                UidUsage(3, "c", emptyList(), RowKind.APP, 50, 0, 60, 0),
            ),
        )
        assertEquals(listOf(2, 3, 1), snap.sorted(SortBy.TOTAL).map { it.uid })
        assertEquals(listOf(1, 3, 2), snap.sorted(SortBy.WIFI).map { it.uid })
        assertEquals(listOf(2, 3, 1), snap.sorted(SortBy.MOBILE).map { it.uid })
    }
}
