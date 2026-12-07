package com.akapower.monitor.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.akapower.monitor.battery.BatteryReader
import com.akapower.monitor.data.NetworkUsageQuery
import com.akapower.monitor.data.UsageAccess
import com.akapower.monitor.data.UsageAccessMissingException
import com.akapower.monitor.data.UsageCache
import com.akapower.monitor.data.UsageRange
import com.akapower.monitor.widget.UsageWidget

/**
 * Refreshes today's usage + battery and redraws widgets. Always recomputes "today"
 * at run time, so a job delayed past midnight still produces correct data.
 */
class UsageRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val cache = UsageCache.get(ctx)
        cache.ensureLoaded()
        cache.setBattery(BatteryReader.read(ctx))

        var retry = false
        if (!UsageAccess.isGranted(ctx)) {
            cache.setUsageAccess(false)
        } else {
            cache.setUsageAccess(true)
            try {
                cache.saveSnapshot(NetworkUsageQuery.query(ctx, UsageRange.TODAY))
            } catch (_: UsageAccessMissingException) {
                cache.setUsageAccess(false)
            } catch (e: Exception) {
                cache.recordFailure(UsageRange.TODAY, e.message ?: e.javaClass.simpleName)
                retry = runAttemptCount < 2
            }
        }
        cache.clearRefreshRequested()
        UsageWidget.refreshAll(ctx)
        return if (retry) Result.retry() else Result.success()
    }
}
