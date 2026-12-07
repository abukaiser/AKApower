package com.akapower.monitor.data

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.os.BatteryManager
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.akapower.monitor.SampleData
import com.akapower.monitor.battery.BatteryReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** Tests that need real Android classes (org.json, PackageManager, AppOps, Intents) via Robolectric. */
@RunWith(AndroidJUnit4::class)
class AndroidBackedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `cache JSON round-trips every field`() {
        val state = SampleData.state().copy(
            snapshots = mapOf(
                UsageRange.TODAY to SampleData.snapshot(),
                UsageRange.THIS_MONTH to SampleData.snapshot(UsageRange.THIS_MONTH, mobileAvailable = false),
            ),
            failures = mapOf(UsageRange.LAST_7_DAYS to RefreshFailure(UsageRange.LAST_7_DAYS, 1234L, "boom")),
        )
        val decoded = UsageCache.decode(org.json.JSONObject(UsageCache.encode(state).toString()))
        assertEquals(state.copy(refreshRequestedAt = 0), decoded)
    }

    @Test
    fun `cache with unknown version is ignored`() {
        val json = UsageCache.encode(SampleData.state()).put("v", 999)
        assertEquals(CacheState(), UsageCache.decode(json))
    }

    @Test
    fun `usage access follows AppOps mode, including revocation`() {
        val appOps = shadowOf(context.getSystemService(AppOpsManager::class.java))
        val uid = Process.myUid()
        appOps.setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, uid, context.packageName, AppOpsManager.MODE_ALLOWED)
        assertTrue(UsageAccess.isGranted(context))
        appOps.setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, uid, context.packageName, AppOpsManager.MODE_IGNORED)
        assertFalse(UsageAccess.isGranted(context))
        // MODE_DEFAULT falls back to the manifest permission, which isn't granted here.
        appOps.setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, uid, context.packageName, AppOpsManager.MODE_DEFAULT)
        assertFalse(UsageAccess.isGranted(context))
    }

    private fun install(pkg: String, uid: Int, label: String) {
        val pm = shadowOf(context.packageManager)
        val app = ApplicationInfo().apply {
            packageName = pkg; this.uid = uid; nonLocalizedLabel = label; flags = 0
        }
        pm.installPackage(PackageInfo().apply { packageName = pkg; applicationInfo = app })
    }

    @Test
    fun `uid labels cover single, shared, system, removed, tethering and unknown`() {
        install("com.example.browser", 10500, "Browser")
        install("com.example.a", 10600, "Alpha")
        install("com.example.b", 10600, "Beta")
        install("com.example.c", 10600, "Gamma")
        val pm = shadowOf(context.packageManager)
        pm.setPackagesForUid(10500, "com.example.browser")
        pm.setPackagesForUid(10600, "com.example.a", "com.example.b", "com.example.c")

        val r = UidLabelResolver(context)
        assertEquals(ResolvedUid("Browser", listOf("com.example.browser"), RowKind.APP), r.resolve(10500))

        val shared = r.resolve(10600)
        assertEquals(RowKind.SHARED_UID, shared.kind)
        assertEquals(3, shared.packages.size)
        assertEquals("Alpha, Beta +1 (shared UID 10600)", shared.label)

        assertEquals(RowKind.SYSTEM, r.resolve(1000).kind)
        assertEquals("Android system (UID 1000)", r.resolve(1000).label)
        assertEquals(RowKind.SYSTEM, r.resolve(1051).kind)
        assertEquals(RowKind.REMOVED, r.resolve(NetworkStats.Bucket.UID_REMOVED).kind)
        assertEquals(RowKind.TETHERING, r.resolve(NetworkStats.Bucket.UID_TETHERING).kind)

        val unknown = r.resolve(10777)
        assertEquals(RowKind.UNKNOWN, unknown.kind)
        assertTrue(unknown.label.contains("UID 10777"))
    }

    private fun batteryIntent(level: Int, status: Int, plugged: Int) = Intent(Intent.ACTION_BATTERY_CHANGED)
        .putExtra(BatteryManager.EXTRA_LEVEL, level)
        .putExtra(BatteryManager.EXTRA_SCALE, 100)
        .putExtra(BatteryManager.EXTRA_STATUS, status)
        .putExtra(BatteryManager.EXTRA_PLUGGED, plugged)

    @Test
    fun `battery intent parsing`() {
        val charging = BatteryReader.fromIntent(
            context, batteryIntent(57, BatteryManager.BATTERY_STATUS_CHARGING, BatteryManager.BATTERY_PLUGGED_USB),
        )
        assertEquals(57, charging.percent)
        assertEquals(ChargeState.CHARGING, charging.state)
        assertEquals("USB", charging.source)
        assertEquals("Charging · USB", BatteryReader.describe(charging))

        val full = BatteryReader.fromIntent(
            context, batteryIntent(100, BatteryManager.BATTERY_STATUS_FULL, BatteryManager.BATTERY_PLUGGED_AC),
        )
        assertEquals(ChargeState.FULL, full.state)

        val onBattery = BatteryReader.fromIntent(context, batteryIntent(23, BatteryManager.BATTERY_STATUS_DISCHARGING, 0))
        assertEquals(ChargeState.DISCHARGING, onBattery.state)
        assertNull(onBattery.source)
        assertEquals("Not charging", BatteryReader.describe(onBattery))

        val pluggedNotCharging = BatteryReader.fromIntent(
            context, batteryIntent(80, BatteryManager.BATTERY_STATUS_NOT_CHARGING, BatteryManager.BATTERY_PLUGGED_AC),
        )
        assertEquals(ChargeState.NOT_CHARGING, pluggedNotCharging.state)
    }
}
