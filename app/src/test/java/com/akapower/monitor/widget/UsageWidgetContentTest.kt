package com.akapower.monitor.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.testing.unit.assertHasRunCallbackClickAction
import androidx.glance.appwidget.testing.unit.hasRunCallbackClickAction
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.assertHasStartActivityClickAction
import androidx.glance.testing.unit.hasAnyDescendant
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasStartActivityClickAction
import androidx.glance.testing.unit.hasText
import androidx.glance.testing.unit.hasTextEqualTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.akapower.monitor.MainActivity
import com.akapower.monitor.SampleData
import com.akapower.monitor.battery.BatteryUsageActivity
import com.akapower.monitor.data.RefreshFailure
import com.akapower.monitor.data.UsageRange
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UsageWidgetContentTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val size4x2 = DpSize(340.dp, 160.dp)

    @Test
    fun `shows battery, top three apps by total with wifi and mobile, and refresh time`() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(size4x2)
        provideComposable { WidgetContent(SampleData.state()) }

        onNode(hasText("85%")).assertExists()
        onNode(hasText("Charging · USB")).assertExists()
        onNode(hasTextEqualTo("Today")).assertExists()
        onNode(hasText("Chrome")).assertExists()
        onNode(hasText("YouTube")).assertExists()
        onNode(hasText("WhatsApp")).assertExists()
        onAllNodes(hasText("Android system")).assertCountEquals(0) // 4th place is not shown
        onNode(hasText("430 MB")).assertExists() // Chrome Wi-Fi = 412 + 18 MB
        onNode(hasText("35.0 MB")).assertExists() // Chrome mobile = 31 + 4 MB
        onNode(hasText("Updated")).assertExists()
    }

    @Test
    fun `buttons are wired to battery usage, refresh and the app`() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(size4x2)
        provideComposable { WidgetContent(SampleData.state()) }

        onNode(hasAnyDescendant(hasContentDescription("Battery usage")).and(hasStartActivityClickAction<BatteryUsageActivity>()))
            .assertExists()
        onNode(hasAnyDescendant(hasContentDescription("Refresh")).and(hasRunCallbackClickAction<RefreshAction>()))
            .assertHasRunCallbackClickAction<RefreshAction>()
        // Tapping anywhere else opens the full list.
        onNode(hasAnyDescendant(hasText("Chrome")).and(hasStartActivityClickAction<MainActivity>()))
            .assertExists()
    }

    @Test
    fun `missing usage access shows a setup button instead of data`() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(size4x2)
        provideComposable { WidgetContent(SampleData.state(granted = false)) }

        onNode(hasTextEqualTo("Set up")).assertHasStartActivityClickAction<MainActivity>()
        onAllNodes(hasText("Chrome")).assertCountEquals(0)
        onNode(hasText("85%")).assertExists() // battery still works
    }

    @Test
    fun `unavailable mobile data shows a dash, real zero shows 0 B`() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(size4x2)
        val state = SampleData.state().let {
            it.copy(snapshots = mapOf(UsageRange.TODAY to SampleData.snapshot(mobileAvailable = false)))
        }
        provideComposable { WidgetContent(state) }
        onAllNodes(hasTextEqualTo("—")).assertCountEquals(3) // one per top-3 row
    }

    @Test
    fun `real zero mobile usage reads 0 B`() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(size4x2)
        provideComposable { WidgetContent(SampleData.state()) }
        onNode(hasTextEqualTo("0 B")).assertExists()
        onAllNodes(hasTextEqualTo("—")).assertCountEquals(0)
    }

    @Test
    fun `failed refresh and stale data are flagged in the footer`() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(size4x2)
        val now = System.currentTimeMillis()
        val state = SampleData.state().copy(
            snapshots = mapOf(UsageRange.TODAY to SampleData.snapshot(refreshedAt = now - 3 * 3_600_000L)),
            failures = mapOf(UsageRange.TODAY to RefreshFailure(UsageRange.TODAY, now, "x")),
        )
        provideComposable { WidgetContent(state) }
        onNode(hasText("may be out of date")).assertExists()
        onNode(hasText("last refresh failed")).assertExists()
    }

    @Test
    fun `data from an earlier day is not labelled Today`() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(size4x2)
        val yesterday = System.currentTimeMillis() - 26 * 3_600_000L
        val state = SampleData.state().copy(
            snapshots = mapOf(UsageRange.TODAY to SampleData.snapshot(now = yesterday, refreshedAt = yesterday)),
        )
        provideComposable { WidgetContent(state) }
        onAllNodes(hasTextEqualTo("Today")).assertCountEquals(0)
        onNode(hasText("From ")).assertExists()
    }

    @Test
    fun `compact 110dp layout still shows all three rows and the refresh time`() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(DpSize(250.dp, 110.dp))
        provideComposable { WidgetContent(SampleData.state()) }
        onNode(hasText("WhatsApp")).assertExists()
        onNode(hasText("Today · ")).assertExists() // time moves into the heading row
        onAllNodes(hasText("Updated")).assertCountEquals(0)
    }

    @Test
    fun `no data yet asks for a refresh`() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(size4x2)
        provideComposable { WidgetContent(SampleData.state().copy(snapshots = emptyMap())) }
        onNode(hasText("No data yet")).assertExists()
    }
}
