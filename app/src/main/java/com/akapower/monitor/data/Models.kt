package com.akapower.monitor.data

enum class UsageRange(val label: String) {
    TODAY("Today"),
    LAST_7_DAYS("Last 7 days"),
    THIS_MONTH("This month"),
}

enum class SortBy(val label: String) {
    TOTAL("Total"),
    WIFI("Wi-Fi"),
    MOBILE("Mobile data"),
}

/** What kind of identity a usage row has. */
enum class RowKind {
    /** One installed app owns this UID. */
    APP,

    /** Several installed packages share this UID; their traffic can't be split. */
    SHARED_UID,

    /** Android/system UID (root, system, media, DNS, ...). */
    SYSTEM,

    /** Traffic Android has kept for apps that were uninstalled. */
    REMOVED,

    /** Hotspot / USB / Bluetooth tethering traffic. */
    TETHERING,

    /** An app UID that no longer (or not visibly) maps to a package. */
    UNKNOWN,
}

/**
 * Usage for one Android UID. Byte counts are exact sums of Android's buckets.
 * A row only exists if Android reported traffic for that UID in the range.
 */
data class UidUsage(
    val uid: Int,
    val label: String,
    val packages: List<String>,
    val kind: RowKind,
    val wifiRx: Long,
    val wifiTx: Long,
    val mobileRx: Long,
    val mobileTx: Long,
) {
    val wifi: Long get() = wifiRx + wifiTx
    val mobile: Long get() = mobileRx + mobileTx
    val total: Long get() = wifi + mobile
    val primaryPackage: String? get() = packages.firstOrNull()
}

/**
 * One successful query of a time range.
 *
 * [wifiAvailable]/[mobileAvailable] are false when Android refused or failed that
 * network type's query; values for that network are then "unavailable", not zero.
 */
data class UsageSnapshot(
    val range: UsageRange,
    val startMillis: Long,
    val endMillis: Long,
    val refreshedAt: Long,
    val wifiAvailable: Boolean,
    val mobileAvailable: Boolean,
    val wifiError: String?,
    val mobileError: String?,
    val rows: List<UidUsage>,
) {
    val totalWifi: Long get() = rows.sumOf { it.wifi }
    val totalMobile: Long get() = rows.sumOf { it.mobile }

    fun sorted(by: SortBy): List<UidUsage> = rows.sortedWith(
        when (by) {
            SortBy.TOTAL -> compareByDescending<UidUsage> { it.total }
            SortBy.WIFI -> compareByDescending<UidUsage> { it.wifi }.thenByDescending { it.total }
            SortBy.MOBILE -> compareByDescending<UidUsage> { it.mobile }.thenByDescending { it.total }
        }.thenBy { it.label.lowercase() },
    )
}

data class RefreshFailure(val range: UsageRange, val at: Long, val message: String)

enum class ChargeState(val label: String) {
    CHARGING("Charging"),
    FULL("Full"),
    NOT_CHARGING("Plugged in, not charging"),
    DISCHARGING("Not charging"),
    UNKNOWN("Unknown"),
}

data class BatterySnapshot(
    /** 0–100, or null if the system didn't report a level. */
    val percent: Int?,
    val state: ChargeState,
    /** "USB", "AC", "Wireless", "Dock" or null when unplugged/unknown. */
    val source: String?,
    val at: Long,
)

/** Everything the app and widget render. Persisted except for [refreshRequestedAt]. */
data class CacheState(
    val snapshots: Map<UsageRange, UsageSnapshot> = emptyMap(),
    val failures: Map<UsageRange, RefreshFailure> = emptyMap(),
    /** null = never checked yet. */
    val usageAccessGranted: Boolean? = null,
    val battery: BatterySnapshot? = null,
    val refreshRequestedAt: Long = 0L,
)
