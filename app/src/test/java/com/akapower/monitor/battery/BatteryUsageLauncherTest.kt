package com.akapower.monitor.battery

import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast

@RunWith(AndroidJUnit4::class)
class BatteryUsageLauncherTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun strictActivities() {
        // Make startActivity throw ActivityNotFoundException like a real phone would.
        shadowOf(app).checkActivities(true)
    }

    private fun handle(action: String, data: android.net.Uri? = null) {
        shadowOf(app.packageManager).addResolveInfoForIntent(
            Intent(action, data),
            ResolveInfo().apply {
                activityInfo = ActivityInfo().apply { packageName = "com.android.settings"; name = "Screen"; exported = true }
            },
        )
    }

    @Test
    fun `opens the system power usage screen when the phone handles it`() {
        handle(Intent.ACTION_POWER_USAGE_SUMMARY)
        assertTrue(BatteryUsageLauncher.open(app))
        assertEquals(Intent.ACTION_POWER_USAGE_SUMMARY, shadowOf(app).nextStartedActivity.action)
        assertNull(ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `Open App info goes to this app's details page (for Allow restricted settings)`() {
        handle(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", app.packageName, null))
        assertTrue(com.akapower.monitor.data.UsageAccess.openAppInfo(app))
        val started = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.action)
        assertEquals("package:" + app.packageName, started.dataString)
    }

    @Test
    fun `falls back to Settings with a search hint when the intent is not handled`() {
        handle(Settings.ACTION_SETTINGS)
        assertFalse(BatteryUsageLauncher.open(app))
        assertEquals(Settings.ACTION_SETTINGS, shadowOf(app).nextStartedActivity.action)
        assertTrue(ShadowToast.getTextOfLatestToast().contains("Battery usage"))
    }
}
