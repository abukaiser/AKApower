package com.akapower.monitor.battery

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import com.akapower.monitor.R

/**
 * Opens Android's own Battery usage screen. Per-app battery figures stay in that
 * system screen; this app never estimates them.
 */
object BatteryUsageLauncher {

    /** @return true if the system power-usage screen opened, false if we fell back. */
    fun open(context: Context): Boolean {
        val flags = if (context is Activity) 0 else Intent.FLAG_ACTIVITY_NEW_TASK
        if (tryStart(context, Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(flags))) return true

        // HiOS (or a future update) didn't handle it: open Settings and tell the user what to search.
        tryStart(context, Intent(Settings.ACTION_SETTINGS).addFlags(flags))
        Toast.makeText(context.applicationContext, R.string.battery_usage_fallback_hint, Toast.LENGTH_LONG).show()
        return false
    }

    private fun tryStart(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false // e.g. an OEM screen that exists but isn't exported
    }
}
