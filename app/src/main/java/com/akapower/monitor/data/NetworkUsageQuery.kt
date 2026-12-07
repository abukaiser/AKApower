package com.akapower.monitor.data

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UsageAccessMissingException : Exception("Usage Access is off")

/** Supplies per-UID summary buckets. The real one wraps NetworkStatsManager; tests use a fake. */
fun interface StatsSource {
    fun forEachBucket(
        networkType: Int,
        subscriberId: String?,
        start: Long,
        end: Long,
        sink: (uid: Int, rx: Long, tx: Long) -> Unit,
    )
}

/** Android's public NetworkStatsManager.querySummary(). */
class SystemStatsSource(context: Context) : StatsSource {
    private val nsm = context.getSystemService(NetworkStatsManager::class.java)
        ?: error("NetworkStatsManager is not available on this phone")

    override fun forEachBucket(
        networkType: Int,
        subscriberId: String?,
        start: Long,
        end: Long,
        sink: (uid: Int, rx: Long, tx: Long) -> Unit,
    ) {
        val stats: NetworkStats = nsm.querySummary(networkType, subscriberId, start, end) ?: return
        try {
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                sink(bucket.uid, bucket.rxBytes, bucket.txBytes)
            }
        } finally {
            stats.close()
        }
    }
}

/** Queries Wi-Fi and mobile usage separately. Always runs on Dispatchers.IO. */
object NetworkUsageQuery {

    @Suppress("DEPRECATION") // TYPE_* are still the documented NetworkStatsManager arguments.
    const val TYPE_WIFI = ConnectivityManager.TYPE_WIFI

    @Suppress("DEPRECATION")
    const val TYPE_MOBILE = ConnectivityManager.TYPE_MOBILE

    suspend fun query(
        context: Context,
        range: UsageRange,
        now: Long = System.currentTimeMillis(),
        isGranted: () -> Boolean = { UsageAccess.isGranted(context) },
        source: () -> StatsSource = { SystemStatsSource(context) },
        resolve: (Int) -> ResolvedUid = UidLabelResolver(context)::resolve,
    ): UsageSnapshot = withContext(Dispatchers.IO) {
        if (!isGranted()) throw UsageAccessMissingException()
        val src = source()
        val (start, end) = TimeRanges.bounds(range, now)
        val acc = UsageAccumulator()

        val wifiError = collect(src, TYPE_WIFI, start, end) { uid, rx, tx ->
            acc.add(uid, UsageAccumulator.Net.WIFI, rx, tx)
        }
        val mobileError = collect(src, TYPE_MOBILE, start, end) { uid, rx, tx ->
            acc.add(uid, UsageAccumulator.Net.MOBILE, rx, tx)
        }

        if (wifiError is SecurityException || mobileError is SecurityException) {
            // Revoked between the check above and the query.
            if (!isGranted()) throw UsageAccessMissingException()
        }
        if (wifiError != null && mobileError != null) {
            throw IllegalStateException("Android returned no statistics: ${describe(wifiError)}", wifiError)
        }

        UsageSnapshot(
            range = range,
            startMillis = start,
            endMillis = end,
            refreshedAt = System.currentTimeMillis(),
            wifiAvailable = wifiError == null,
            mobileAvailable = mobileError == null,
            wifiError = wifiError?.let(::describe),
            mobileError = mobileError?.let(::describe),
            rows = acc.build(resolve),
        )
    }

    /**
     * Sums one network type into a scratch accumulator first, so a query that fails
     * halfway can't leave partial numbers behind. subscriberId is null on purpose: on
     * Android 10+ that matches mobile traffic on every SIM ("All SIMs combined") without
     * needing READ_PHONE_STATE. Returns the error instead of throwing so the other
     * network type can still be shown.
     */
    private fun collect(
        src: StatsSource,
        networkType: Int,
        start: Long,
        end: Long,
        sink: (uid: Int, rx: Long, tx: Long) -> Unit,
    ): Throwable? {
        val pending = ArrayList<LongArray>()
        return try {
            src.forEachBucket(networkType, null, start, end) { uid, rx, tx ->
                pending += longArrayOf(uid.toLong(), rx, tx)
            }
            pending.forEach { sink(it[0].toInt(), it[1], it[2]) }
            null
        } catch (t: Throwable) {
            if (t is VirtualMachineError) throw t
            t
        }
    }

    private fun describe(t: Throwable): String =
        "${t.javaClass.simpleName}${t.message?.let { ": $it" } ?: ""}"
}
