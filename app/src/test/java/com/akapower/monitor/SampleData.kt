package com.akapower.monitor

import com.akapower.monitor.data.BatterySnapshot
import com.akapower.monitor.data.CacheState
import com.akapower.monitor.data.ChargeState
import com.akapower.monitor.data.RowKind
import com.akapower.monitor.data.TimeRanges
import com.akapower.monitor.data.UidUsage
import com.akapower.monitor.data.UsageRange
import com.akapower.monitor.data.UsageSnapshot

/** Realistic-looking fake data for tests and screenshots (not real measurements). */
object SampleData {
    private const val MB = 1_000_000L

    val rows = listOf(
        UidUsage(10123, "Chrome", listOf("com.android.chrome"), RowKind.APP, 412 * MB, 18 * MB, 31 * MB, 4 * MB),
        UidUsage(10187, "YouTube", listOf("com.google.android.youtube"), RowKind.APP, 220 * MB, 6 * MB, 0, 0),
        UidUsage(10201, "WhatsApp", listOf("com.whatsapp"), RowKind.APP, 9 * MB, 3 * MB, 7 * MB, 2 * MB),
        UidUsage(1000, "Android system (UID 1000)", listOf("android", "com.android.settings"), RowKind.SYSTEM, 4 * MB, 1 * MB, 2 * MB, 1 * MB),
        UidUsage(10077, "Google Play services, Google Services Framework (shared UID 10077)",
            listOf("com.google.android.gms", "com.google.android.gsf"), RowKind.SHARED_UID, 3 * MB, 2 * MB, 1 * MB, 1 * MB),
        UidUsage(-4, "Removed apps", emptyList(), RowKind.REMOVED, 800_000, 100_000, 0, 0),
        UidUsage(10999, "Unknown app (UID 10999)", emptyList(), RowKind.UNKNOWN, 0, 0, 120_000, 30_000),
    )

    fun snapshot(
        range: UsageRange = UsageRange.TODAY,
        now: Long = System.currentTimeMillis(),
        refreshedAt: Long = now - 4 * 60_000,
        rows: List<UidUsage> = SampleData.rows,
        mobileAvailable: Boolean = true,
    ) = UsageSnapshot(
        range = range,
        startMillis = TimeRanges.bounds(range, now).first,
        endMillis = now,
        refreshedAt = refreshedAt,
        wifiAvailable = true,
        mobileAvailable = mobileAvailable,
        wifiError = null,
        mobileError = if (mobileAvailable) null else "SecurityException: not allowed",
        rows = rows,
    )

    val battery = BatterySnapshot(85, ChargeState.CHARGING, "USB", System.currentTimeMillis())

    fun state(granted: Boolean? = true) = CacheState(
        snapshots = if (granted == true) mapOf(UsageRange.TODAY to snapshot()) else emptyMap(),
        usageAccessGranted = granted,
        battery = battery,
    )
}
