package com.akapower.monitor.battery

import android.app.Activity
import android.os.Bundle

/**
 * Invisible activity behind the widget's "Battery usage" button. Starting the system
 * screen from a foreground activity avoids background-activity-start limits that
 * apply to broadcast receivers.
 */
class BatteryUsageActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BatteryUsageLauncher.open(this)
        finish()
    }
}
