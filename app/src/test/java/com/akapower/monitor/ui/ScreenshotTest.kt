package com.akapower.monitor.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.akapower.monitor.SampleData
import com.akapower.monitor.data.CacheState
import com.akapower.monitor.data.UsageRange
import com.akapower.monitor.ui.screens.DetailScreen
import com.akapower.monitor.ui.screens.MainActions
import com.akapower.monitor.ui.screens.MainScreen
import com.akapower.monitor.ui.screens.OnboardingScreen
import com.akapower.monitor.ui.theme.AkaTheme
import com.akapower.monitor.widget.WidgetContent
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the real app screens and the real widget RemoteViews to PNGs in docs/screenshots.
 * Uses sample data. Colours follow Robolectric's default Material You palette; on the phone
 * they come from your wallpaper.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h852dp-xxhdpi") // close to the CAMON 30 (1080×2436 px)
class ScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val outDir = File(System.getProperty("screenshot.dir") ?: "build/screenshots").apply { mkdirs() }

    private fun save(name: String, bitmap: Bitmap) {
        File(outDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shoot(name: String, night: Boolean = false, content: @Composable () -> Unit) {
        if (night) RuntimeEnvironment.setQualifiers("+night")
        compose.setContent { AkaTheme { content() } }
        compose.waitForIdle()
        // Draw the real view tree directly (captureToImage waits for a GPU frame Robolectric never produces).
        val root = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        save(name, bmp)
    }

    private val ui = UiState(onboardingDone = true)

    @Test fun appMainLight() = shoot("app_main_light") { MainScreen(ui, SampleData.state(), MainActions()) }

    @Test fun appMainDark() = shoot("app_main_dark", night = true) { MainScreen(ui, SampleData.state(), MainActions()) }

    @Test fun appPermissionOff() = shoot("app_permission_off") {
        MainScreen(ui.copy(returnedWithoutAccess = true), SampleData.state(granted = false), MainActions())
    }

    @Test fun appDetail() = shoot("app_detail") {
        DetailScreen(10123, ui, SampleData.state(), onBack = {}, onRange = {})
    }

    @Test fun appOnboarding() = shoot("app_onboarding") {
        OnboardingScreen(UiState(), onOpenSettings = {}, onSkip = {})
    }

    // ---------------- Widget: real Glance RemoteViews, inflated and drawn ----------------

    private class FixedWidget(private val state: CacheState) : GlanceAppWidget() {
        override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { WidgetContent(state) }
    }

    private fun shootWidget(name: String, size: DpSize, state: CacheState, night: Boolean = false) {
        if (night) RuntimeEnvironment.setQualifiers("+night")
        val ctx = context
        val rv = runBlocking { FixedWidget(state).compose(ctx, size = size) }
        val density = ctx.resources.displayMetrics.density
        val w = (size.width.value * density).toInt()
        val h = (size.height.value * density).toInt()
        val pad = (16 * density).toInt()
        val host = FrameLayout(ctx)
        val view = rv.apply(ctx, host)
        host.addView(view, FrameLayout.LayoutParams(w, h))
        host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        host.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(if (night) Color.rgb(20, 24, 30) else Color.rgb(120, 150, 175)) // stand-in wallpaper
        canvas.translate(pad.toFloat(), pad.toFloat())
        host.draw(canvas)
        save(name, bmp)
    }

    private val size4x2 = DpSize(340.dp, 160.dp)

    @Test fun widget4x2Light() = shootWidget("widget_4x2_light", size4x2, SampleData.state())

    @Test fun widget4x2Dark() = shootWidget("widget_4x2_dark", size4x2, SampleData.state(), night = true)

    @Test fun widgetMinimum() = shootWidget("widget_min_250x110", DpSize(250.dp, 110.dp), SampleData.state())

    @Test fun widgetNarrow() = shootWidget("widget_narrow_180x110", DpSize(180.dp, 110.dp), SampleData.state())

    @Test fun widget4x3() = shootWidget("widget_4x3", DpSize(340.dp, 240.dp), SampleData.state())

    @Test fun widgetNeedsSetup() = shootWidget("widget_setup_needed", size4x2, SampleData.state(granted = false))

    @Test fun widgetStaleAndFailed() {
        val now = System.currentTimeMillis()
        val state = SampleData.state().copy(
            snapshots = mapOf(UsageRange.TODAY to SampleData.snapshot(refreshedAt = now - 3 * 3_600_000L)),
            failures = mapOf(UsageRange.TODAY to com.akapower.monitor.data.RefreshFailure(UsageRange.TODAY, now, "x")),
        )
        shootWidget("widget_stale_failed", size4x2, state)
    }
}
