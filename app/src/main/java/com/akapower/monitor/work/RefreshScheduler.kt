package com.akapower.monitor.work

import android.content.Context
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.work.BackoffPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.akapower.monitor.widget.UsageWidget
import java.util.concurrent.TimeUnit

object RefreshScheduler {
    private const val PERIODIC = "widget-periodic-refresh"
    private const val ON_DEMAND = "widget-on-demand-refresh"

    /** Best-effort ~30 min refresh. Android/HiOS may delay it (Doze, battery saver). */
    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<UsageRefreshWorker>(30, TimeUnit.MINUTES, 10, TimeUnit.MINUTES)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancelPeriodic(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
    }

    fun refreshNow(context: Context) {
        val builder = OneTimeWorkRequestBuilder<UsageRefreshWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        // Expedited work on Android 11 and older would need a foreground notification;
        // on Android 12+ it runs as a regular expedited job.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        }
        WorkManager.getInstance(context)
            .enqueueUniqueWork(ON_DEMAND, ExistingWorkPolicy.REPLACE, builder.build())
    }

    /** Make periodic work match reality: on iff at least one widget is placed. */
    suspend fun reconcile(context: Context) {
        val hasWidget = try {
            GlanceAppWidgetManager(context).getGlanceIds(UsageWidget::class.java).isNotEmpty()
        } catch (_: Exception) {
            return
        }
        if (hasWidget) schedulePeriodic(context) else cancelPeriodic(context)
    }
}
