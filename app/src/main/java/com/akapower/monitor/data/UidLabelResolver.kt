package com.akapower.monitor.data

import android.app.usage.NetworkStats
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process

/** Turns UIDs into human-readable labels. Never drops a UID. */
class UidLabelResolver(context: Context) {
    private val pm = context.packageManager
    private val cache = HashMap<Int, ResolvedUid>()

    fun resolve(uid: Int): ResolvedUid = cache.getOrPut(uid) { compute(uid) }

    private fun compute(uid: Int): ResolvedUid {
        when (uid) {
            NetworkStats.Bucket.UID_REMOVED ->
                return ResolvedUid("Removed apps", emptyList(), RowKind.REMOVED)
            NetworkStats.Bucket.UID_TETHERING ->
                return ResolvedUid("Hotspot & tethering", emptyList(), RowKind.TETHERING)
        }
        val packages = try {
            pm.getPackagesForUid(uid)?.toList()?.sorted().orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }
        val appId = uid % PER_USER_RANGE

        if (appId < Process.FIRST_APPLICATION_UID) {
            val name = SYSTEM_NAMES[appId] ?: "System process"
            return ResolvedUid("$name (UID $uid)", packages, RowKind.SYSTEM)
        }
        if (packages.isEmpty()) {
            val hint = try { pm.getNameForUid(uid) } catch (_: Exception) { null }
            val label = if (hint.isNullOrBlank()) "Unknown app (UID $uid)" else "$hint (UID $uid)"
            return ResolvedUid(label, emptyList(), RowKind.UNKNOWN)
        }
        val labels = packages.map { labelFor(it) }
        return if (packages.size == 1) {
            ResolvedUid(labels.first(), packages, RowKind.APP)
        } else {
            val first = labels.distinct().sorted()
            val shown = first.take(2).joinToString(", ")
            val more = if (first.size > 2) " +${first.size - 2}" else ""
            ResolvedUid("$shown$more (shared UID $uid)", packages, RowKind.SHARED_UID)
        }
    }

    fun labelFor(pkg: String): String = try {
        val info: ApplicationInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getApplicationInfo(pkg, 0)
        }
        pm.getApplicationLabel(info).toString().ifBlank { pkg }
    } catch (_: PackageManager.NameNotFoundException) {
        pkg
    }

    companion object {
        private const val PER_USER_RANGE = 100_000
        private val SYSTEM_NAMES = mapOf(
            0 to "Android core (root)",
            1000 to "Android system",
            1001 to "Phone service",
            1013 to "Media server",
            1019 to "DRM service",
            1020 to "Multicast DNS",
            1021 to "GPS/location",
            1051 to "DNS resolver",
            1052 to "Network stack",
            1073 to "Network stack",
            2000 to "Shell (ADB)",
        )
    }
}
