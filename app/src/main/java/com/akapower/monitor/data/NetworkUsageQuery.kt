package com.akapower.monitor.data

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UsageAccessMissingException : Exception("Usage Access is off")

/** Queries Android's public NetworkStatsManager. Always runs on Dispatchers.IO. */
object NetworkUsageQuery {

    suspend fun query(context: Context, range: UsageRange, now: Long = System.currentTimeMillis()): UsageSnapshot =
        withContext(Dispatchers.IO) {
            if (!UsageAccess.isGranted(context)) throw UsageAccessMissingException()
            val nsm = context.getSystemService(NetworkStatsManager::class.java)
                ?: error("NetworkStatsManager is not available on this phone")
            val (start, end) = TimeRanges.bounds(range, now)
            val acc = UsageAccumulator()

            @Suppress("DEPRECATION") // TYPE_* are still the documented NetworkStatsManager arguments.
            val wifiError = collect(nsm, ConnectivityManager.TYPE_WIFI, start, end) { uid, rx, tx ->
                acc.add(uid, UsageAccumulator.Net.WIFI, rx, tx)
            }

            @Suppress("DEPRECATION")
            val mobileError = collect(nsm, ConnectivityManager.TYPE_MOBILE, start, end) { uid, rx, tx ->
                acc.add(uid, UsageAccumulator.Net.MOBILE, rx, tx)
            }

            if (wifiError is SecurityException || mobileError is SecurityException) {
                // Revoked between the check above and the query.
                if (!UsageAccess.isGranted(context)) throw UsageAccessMissingException()
            }
            if (wifiError != null && mobileError != null) {
                throw IllegalStateException("Android returned no statistics: ${describe(wifiError)}", wifiError)
            }

            val resolver = UidLabelResolver(context)
            UsageSnapshot(
                range = range,
                startMillis = start,
                endMillis = end,
                refreshedAt = System.currentTimeMillis(),
                wifiAvailable = wifiError == null,
                mobileAvailable = mobileError == null,
                wifiError = wifiError?.let(::describe),
                mobileError = mobileError?.let(::describe),
                rows = acc.build(resolver::resolve),
            )
        }

    /**
     * Sums one network type. subscriberId is null on purpose: on Android 10+ that
     * matches mobile traffic on every SIM ("All SIMs combined") without needing
     * READ_PHONE_STATE. Returns the error instead of throwing so the other network
     * type can still be shown.
     */
    private inline fun collect(
        nsm: NetworkStatsManager,
        networkType: Int,
        start: Long,
        end: Long,
        sink: (uid: Int, rx: Long, tx: Long) -> Unit,
    ): Throwable? {
        var stats: NetworkStats? = null
        return try {
            stats = nsm.querySummary(networkType, null, start, end)
            if (stats != null) {
                val bucket = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    sink(bucket.uid, bucket.rxBytes, bucket.txBytes)
                }
            }
            null
        } catch (t: Throwable) {
            if (t is VirtualMachineError) throw t
            t
        } finally {
            stats?.close()
        }
    }

    private fun describe(t: Throwable): String =
        "${t.javaClass.simpleName}${t.message?.let { ": $it" } ?: ""}"
}
