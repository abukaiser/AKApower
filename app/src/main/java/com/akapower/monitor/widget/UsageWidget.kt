package com.akapower.monitor.widget

import android.content.Context
import android.os.Build
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.akapower.monitor.MainActivity
import com.akapower.monitor.R
import com.akapower.monitor.battery.BatteryReader
import com.akapower.monitor.battery.BatteryUsageActivity
import com.akapower.monitor.data.CacheState
import com.akapower.monitor.data.Formatters
import com.akapower.monitor.data.SortBy
import com.akapower.monitor.data.TimeRanges
import com.akapower.monitor.data.UsageAccess
import com.akapower.monitor.data.UsageCache
import com.akapower.monitor.data.UsageRange
import com.akapower.monitor.ui.theme.AkaDarkColors
import com.akapower.monitor.ui.theme.AkaLightColors
import java.util.Date

class UsageWidget : GlanceAppWidget() {

    // Exact: lay out for the real size the launcher gives (HiOS 4×2 cells vary by grid setting).
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Render from the cache immediately; the worker fills in fresh data later.
        val cache = UsageCache.get(context)
        cache.ensureLoaded()
        cache.setBattery(BatteryReader.read(context))
        cache.setUsageAccess(UsageAccess.isGranted(context))

        provideContent {
            val state by cache.state.collectAsState()
            WidgetContent(state)
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) = UsageWidget().updateAll(context)
    }
}

/** Themed widget UI for a given cache state (also used by tests and screenshots). */
@Composable
internal fun WidgetContent(state: CacheState) {
    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        GlanceTheme.colors // Material You, follows light/dark automatically
    } else {
        ColorProviders(light = AkaLightColors, dark = AkaDarkColors)
    }
    GlanceTheme(colors = colors) { WidgetBody(state) }
}

/** Layout tier from the widget's real size (SizeMode.Exact). */
private enum class Tier { COMPACT, NORMAL, TALL }

@Composable
private fun WidgetBody(state: CacheState) {
    val context = LocalContext.current
    val size = LocalSize.current
    val tier = when {
        size.height < 130.dp -> Tier.COMPACT // 2 rows on dense launchers; everything must fit in ~110dp
        size.height < 170.dp -> Tier.NORMAL
        else -> Tier.TALL
    }
    val narrow = size.width < 230.dp
    val body: TextUnit = when (tier) { Tier.COMPACT -> 11.sp; Tier.NORMAL -> 12.sp; Tier.TALL -> 14.sp }
    val small: TextUnit = if (tier == Tier.TALL) 12.sp else 10.sp
    val onSurface = GlanceTheme.colors.onSurface
    val muted = GlanceTheme.colors.onSurfaceVariant
    val now = System.currentTimeMillis()
    val snap = state.snapshots[UsageRange.TODAY]
    val failure = state.failures[UsageRange.TODAY]

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .padding(horizontal = 12.dp, vertical = if (tier == Tier.COMPACT) 4.dp else 8.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Header(state, tier)

        when {
            state.usageAccessGranted == false -> {
                Text(
                    "Usage Access is off, so data can't be shown.",
                    style = TextStyle(color = onSurface, fontSize = body),
                    maxLines = 2,
                )
                Spacer(GlanceModifier.height(4.dp))
                Button(text = "Set up", onClick = actionStartActivity<MainActivity>())
            }

            snap == null -> Text(
                if (failure != null) "Couldn't read data. Tap ↻ to retry." else "No data yet. Tap ↻ to load.",
                style = TextStyle(color = onSurface, fontSize = body),
                modifier = GlanceModifier.defaultWeight(),
            )

            else -> Column(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                val isToday = snap.startMillis == TimeRanges.startOfToday(now)
                var title = if (isToday) "Today" else
                    "From " + DateFormat.getMediumDateFormat(context).format(Date(snap.startMillis))
                // Compact: no separate footer row, so the refresh time and flags go in the heading.
                if (tier == Tier.COMPACT) title = (listOf(title) + statusParts(context, state, short = true)).joinToString(" · ")
                ColumnHeadings(title, narrow, small, muted)
                val top = snap.sorted(SortBy.TOTAL).take(3)
                if (top.isEmpty()) {
                    Text("No app used data yet today.", style = TextStyle(color = onSurface, fontSize = body))
                }
                val rowPad = when (tier) { Tier.COMPACT -> 0.dp; Tier.NORMAL -> 1.dp; Tier.TALL -> 3.dp }
                top.forEach { row ->
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().padding(vertical = rowPad),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            row.label,
                            style = TextStyle(color = onSurface, fontSize = body),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight(),
                        )
                        ValueCell(Formatters.cell(row.wifi, snap.wifiAvailable), narrow, body, onSurface)
                        ValueCell(Formatters.cell(row.mobile, snap.mobileAvailable), narrow, body, onSurface)
                    }
                }
            }
        }

        if (tier != Tier.COMPACT || snap == null || state.usageAccessGranted == false) {
            val parts = statusParts(context, state, short = false)
            if (parts.isNotEmpty()) {
                Text(parts.joinToString(" · "), style = TextStyle(color = muted, fontSize = small), maxLines = 1)
            }
        }
    }
}

@Composable
private fun Header(state: CacheState, tier: Tier) {
    val b = state.battery
    val compact = tier == Tier.COMPACT
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            b?.percent?.let { "$it%" } ?: "–%",
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontSize = when (tier) { Tier.COMPACT -> 16.sp; Tier.NORMAL -> 18.sp; Tier.TALL -> 22.sp },
                fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(GlanceModifier.width(6.dp))
        Text(
            b?.let { BatteryReader.describe(it) } ?: "",
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = if (compact) 11.sp else 12.sp),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
        IconTarget(R.drawable.ic_battery_usage, "Battery usage", actionStartActivity<BatteryUsageActivity>(), compact)
        IconTarget(R.drawable.ic_refresh, "Refresh", actionRunCallback<RefreshAction>(), compact)
    }
}

@Composable
private fun IconTarget(res: Int, description: String, action: androidx.glance.action.Action, compact: Boolean) {
    // 32dp is the smallest comfortable touch target that still fits a 110dp-tall widget.
    val box = if (compact) 32.dp else 36.dp
    Box(
        modifier = GlanceModifier.size(box).cornerRadius(box / 2).clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(res),
            contentDescription = description,
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurface),
            modifier = GlanceModifier.size(if (compact) 20.dp else 22.dp),
        )
    }
}

@Composable
private fun ColumnHeadings(title: String, narrow: Boolean, size: TextUnit, color: ColorProvider) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        Text(title, style = TextStyle(color = color, fontSize = size), maxLines = 1, modifier = GlanceModifier.defaultWeight())
        ValueCell("Wi-Fi", narrow, size, color)
        ValueCell("Mobile", narrow, size, color)
    }
}

@Composable
private fun ValueCell(text: String, narrow: Boolean, size: TextUnit, color: ColorProvider) {
    Text(
        text,
        style = TextStyle(color = color, fontSize = size, textAlign = TextAlign.End),
        maxLines = 1,
        modifier = GlanceModifier.width(if (narrow) 54.dp else 66.dp),
    )
}

/** Refresh time and warnings: "Updated 3:50 PM · may be out of date · last refresh failed". */
private fun statusParts(context: Context, state: CacheState, short: Boolean): List<String> {
    val now = System.currentTimeMillis()
    val snap = state.snapshots[UsageRange.TODAY]
    val failure = state.failures[UsageRange.TODAY]
    val parts = mutableListOf<String>()
    if (snap != null) {
        val time = DateFormat.getTimeFormat(context).format(Date(snap.refreshedAt))
        parts += if (short) time else "Updated $time"
        if (now - snap.refreshedAt > 90 * DateUtils.MINUTE_IN_MILLIS) parts += if (short) "old" else "may be out of date"
    }
    if (failure != null && (snap == null || failure.at > snap.refreshedAt)) {
        parts += if (short) "failed" else "last refresh failed"
    }
    if (state.refreshRequestedAt > 0 && now - state.refreshRequestedAt < 2 * DateUtils.MINUTE_IN_MILLIS) {
        parts += "refreshing…"
    }
    return parts
}
