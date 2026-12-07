package com.akapower.monitor.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.akapower.monitor.battery.BatteryReader
import com.akapower.monitor.data.BatterySnapshot
import com.akapower.monitor.data.UsageRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun RangeSelector(selected: UsageRange, onSelect: (UsageRange) -> Unit, modifier: Modifier = Modifier) {
    val ranges = UsageRange.entries
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        ranges.forEachIndexed { i, r ->
            SegmentedButton(
                selected = r == selected,
                onClick = { onSelect(r) },
                shape = SegmentedButtonDefaults.itemShape(i, ranges.size),
            ) { Text(r.label, maxLines = 1) }
        }
    }
}

/** Live battery updates while the screen is visible (ACTION_BATTERY_CHANGED is a system broadcast). */
@Composable
fun BatteryListener(onChange: (BatterySnapshot) -> Unit) {
    val context = LocalContext.current
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = onChange(BatteryReader.fromIntent(c, intent))
        }
        val sticky = ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onChange(BatteryReader.fromIntent(context, sticky))
        onDispose { context.unregisterReceiver(receiver) }
    }
}

private val iconCache = LruCache<String, Bitmap>(120)

@Composable
fun AppIcon(pkg: String?, size: Dp = 40.dp) {
    val context = LocalContext.current
    val bitmap: ImageBitmap? by produceState<ImageBitmap?>(null, pkg) {
        if (pkg == null) return@produceState
        value = withContext(Dispatchers.IO) {
            val bmp = iconCache.get(pkg) ?: runCatching {
                val d: Drawable = context.packageManager.getApplicationIcon(pkg)
                d.toBitmap(96, 96).also { iconCache.put(pkg, it) }
            }.getOrNull()
            bmp?.asImageBitmap()
        }
    }
    val b = bitmap
    if (b != null) {
        Image(b, contentDescription = null, modifier = Modifier.size(size))
    } else {
        Box(
            Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) { Text("#", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Steps for Android 13+ "App was denied access" / "Restricted setting" on sideloaded apps. */
@Composable
fun RestrictedSettingsHelp(textColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified) {
    if (!com.akapower.monitor.data.UsageAccess.restrictedSettingsPossible) return
    val context = LocalContext.current
    androidx.compose.foundation.layout.Column(
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "Seeing “App was denied access” or “Restricted setting”?",
            style = MaterialTheme.typography.titleSmall,
            color = textColor,
        )
        Text(
            "Android blocks this permission for apps installed from a file until you allow it once:\n" +
                "1. Tap Open App info below.\n" +
                "2. Tap ⋮ (top-right) › Allow restricted settings, then confirm with your PIN or fingerprint.\n" +
                "3. Come back and tap Open Usage Access settings again.\n" +
                "The ⋮ option only appears after Android has denied access once.",
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
        )
        androidx.compose.material3.OutlinedButton(
            onClick = { com.akapower.monitor.data.UsageAccess.openAppInfo(context) },
        ) { Text("Open App info") }
    }
}
