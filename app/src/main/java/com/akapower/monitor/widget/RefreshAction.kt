package com.akapower.monitor.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.akapower.monitor.battery.BatteryReader
import com.akapower.monitor.data.UsageCache
import com.akapower.monitor.work.RefreshScheduler

/** Widget ↻ button: show "refreshing…", update battery now, and queue a data refresh. */
class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val cache = UsageCache.get(context)
        cache.ensureLoaded()
        cache.markRefreshRequested()
        cache.setBattery(BatteryReader.read(context))
        UsageWidget().update(context, glanceId)
        RefreshScheduler.refreshNow(context)
    }
}
