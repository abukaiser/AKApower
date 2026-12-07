package com.akapower.monitor.battery

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.akapower.monitor.data.BatterySnapshot
import com.akapower.monitor.data.ChargeState

/** Battery level + charging state from public APIs only (sticky ACTION_BATTERY_CHANGED). */
object BatteryReader {

    fun read(context: Context): BatterySnapshot {
        val app = context.applicationContext
        // Passing a null receiver just returns the last sticky broadcast; nothing is registered.
        val sticky: Intent? = ContextCompat.registerReceiver(
            app, null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        return fromIntent(app, sticky)
    }

    fun fromIntent(context: Context, intent: Intent?): BatterySnapshot {
        val bm = context.getSystemService(BatteryManager::class.java)
        var percent: Int? = null
        if (intent != null) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) percent = (level * 100f / scale).toInt().coerceIn(0, 100)
        }
        if (percent == null && bm != null) {
            val cap = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (cap in 0..100) percent = cap
        }

        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val state = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> ChargeState.CHARGING
            BatteryManager.BATTERY_STATUS_FULL -> ChargeState.FULL
            BatteryManager.BATTERY_STATUS_NOT_CHARGING ->
                if (plugged != 0) ChargeState.NOT_CHARGING else ChargeState.DISCHARGING
            BatteryManager.BATTERY_STATUS_DISCHARGING -> ChargeState.DISCHARGING
            else -> if (bm?.isCharging == true) ChargeState.CHARGING else ChargeState.UNKNOWN
        }
        val source = when {
            plugged and BatteryManager.BATTERY_PLUGGED_AC != 0 -> "AC"
            plugged and BatteryManager.BATTERY_PLUGGED_USB != 0 -> "USB"
            plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS != 0 -> "Wireless"
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                plugged and BatteryManager.BATTERY_PLUGGED_DOCK != 0 -> "Dock"
            else -> null
        }
        return BatterySnapshot(percent, state, source, System.currentTimeMillis())
    }

    fun describe(b: BatterySnapshot): String = buildString {
        append(b.state.label)
        if (b.source != null && b.state != ChargeState.DISCHARGING) append(" · ").append(b.source)
    }
}
