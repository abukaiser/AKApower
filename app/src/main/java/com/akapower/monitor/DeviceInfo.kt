package com.akapower.monitor

import android.os.Build

/** Read at runtime, so an OTA update to the phone is picked up automatically. */
object DeviceInfo {
    val sdk: Int get() = Build.VERSION.SDK_INT

    fun summary(): String =
        "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · " +
            "${Build.MANUFACTURER} ${Build.MODEL} · build ${Build.DISPLAY}"

    /** Before Android 10, a null subscriber ID may not match any SIM on some phones. */
    val mobileAllSimsReliable: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
}
