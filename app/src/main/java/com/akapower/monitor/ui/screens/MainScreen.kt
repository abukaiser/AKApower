package com.akapower.monitor.ui.screens

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akapower.monitor.DeviceInfo
import com.akapower.monitor.battery.BatteryReader
import com.akapower.monitor.battery.BatteryUsageLauncher
import com.akapower.monitor.data.BatterySnapshot
import com.akapower.monitor.data.CacheState
import com.akapower.monitor.data.Formatters
import com.akapower.monitor.data.RowKind
import com.akapower.monitor.data.SortBy
import com.akapower.monitor.data.UidUsage
import com.akapower.monitor.data.UsageRange
import com.akapower.monitor.data.UsageSnapshot
import com.akapower.monitor.ui.UiState
import java.util.Date

/** Everything the main screen can ask for; keeps the screen previewable/testable without a ViewModel. */
class MainActions(
    val onRefresh: () -> Unit = {},
    val onRange: (UsageRange) -> Unit = {},
    val onSort: (SortBy) -> Unit = {},
    val onSelect: (Int) -> Unit = {},
    val onBattery: (BatterySnapshot) -> Unit = {},
    val onOpenUsageSettings: (android.content.Context) -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(ui: UiState, data: CacheState, actions: MainActions) {
    BatteryListener(actions.onBattery)
    val granted = data.usageAccessGranted == true
    val snap = data.snapshots[ui.range]
    val loading = ui.range in ui.loading

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AKApower") },
                actions = {
                    if (granted) {
                        IconButton(onClick = actions.onRefresh, enabled = !loading) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { BatteryCard(data.battery) }

            if (!granted) {
                item { PermissionCard(ui, actions.onOpenUsageSettings) }
            } else {
                item { RangeSelector(ui.range, actions.onRange, Modifier.fillMaxWidth()) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Sort:", style = MaterialTheme.typography.labelLarge)
                        SortBy.entries.forEach { s ->
                            FilterChip(selected = ui.sort == s, onClick = { actions.onSort(s) }, label = { Text(s.label) })
                        }
                    }
                }
                if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                item { StatusCard(ui, data, snap) }
                if (snap != null) {
                    item { TotalsRow(snap) }
                    item { ColumnLabels() }
                    val rows = snap.sorted(ui.sort)
                    if (rows.isEmpty()) {
                        item {
                            Text(
                                "No app has used Wi-Fi or mobile data in this period (Android reported 0 bytes).",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    items(rows, key = { it.uid }) { row ->
                        UsageRow(row, snap) { actions.onSelect(row.uid) }
                        HorizontalDivider()
                    }
                }
            }
            item {
                Text(
                    DeviceInfo.summary(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun BatteryCard(battery: BatterySnapshot?) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    battery?.percent?.let { "$it%" } ?: "–%",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(12.dp))
                Text(battery?.let { BatteryReader.describe(it) } ?: "Reading…", style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(onClick = { BatteryUsageLauncher.open(context) }) { Text("Battery usage") }
            Text(
                "Per-app battery use is shown by Android's own Battery usage screen. " +
                    "AKApower never estimates it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PermissionCard(ui: UiState, onOpenUsageSettings: (android.content.Context) -> Unit) {
    val context = LocalContext.current
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Usage Access is off", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(
                if (ui.returnedWithoutAccess) "It's still off. Turn on AKApower in the Usage access list, then press Back."
                else "Per-app Wi-Fi and mobile data can't be read without it. It may have been turned off in Settings.",
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Button(onClick = { onOpenUsageSettings(context) }) { Text("Open Usage Access settings") }
            RestrictedSettingsHelp(textColor = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

@Composable
private fun StatusCard(ui: UiState, data: CacheState, snap: UsageSnapshot?) {
    val context = LocalContext.current
    val failure = data.failures[ui.range]
    val now = System.currentTimeMillis()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (snap != null) {
            val time = DateFormat.getTimeFormat(context).format(Date(snap.refreshedAt))
            val rel = DateUtils.getRelativeTimeSpanString(snap.refreshedAt, now, DateUtils.MINUTE_IN_MILLIS)
            Text("Last successful refresh: $time ($rel)", style = MaterialTheme.typography.bodyMedium)
        } else if (failure == null) {
            Text("Not loaded yet.", style = MaterialTheme.typography.bodyMedium)
        }
        if (failure != null && (snap == null || failure.at > snap.refreshedAt)) {
            Text(
                "Refresh failed at ${DateFormat.getTimeFormat(context).format(Date(failure.at))}: ${failure.message}" +
                    if (snap != null) ". Showing the previous data." else "",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (snap != null && !snap.wifiAvailable) {
            Text("Wi-Fi data unavailable (${snap.wifiError}). Shown as —.", color = MaterialTheme.colorScheme.error)
        }
        if (snap != null && !snap.mobileAvailable) {
            Text("Mobile data unavailable (${snap.mobileError}). Shown as —.", color = MaterialTheme.colorScheme.error)
        }
        Text(
            "Mobile data = All SIMs combined." +
                if (!DeviceInfo.mobileAllSimsReliable) " (Android 9 or older may report it incompletely.)" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Android publishes these statistics with a delay, so very recent traffic may appear later. " +
                "“0 B” means Android reported no traffic; “—” means the value couldn't be read.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TotalsRow(snap: UsageSnapshot) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TotalCell("Wi-Fi", Formatters.cell(snap.totalWifi, snap.wifiAvailable))
            TotalCell("Mobile", Formatters.cell(snap.totalMobile, snap.mobileAvailable))
            TotalCell("Total", Formatters.cell(snap.totalWifi + snap.totalMobile, snap.wifiAvailable && snap.mobileAvailable))
        }
    }
}

@Composable
private fun TotalCell(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ColumnLabels() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("App", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        listOf("Wi-Fi", "Mobile", "Total").forEach {
            Text(it, Modifier.width(VALUE_WIDTH), textAlign = TextAlign.End, style = MaterialTheme.typography.labelMedium)
        }
    }
}

private val VALUE_WIDTH = 68.dp

@Composable
private fun UsageRow(row: UidUsage, snap: UsageSnapshot, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(row.primaryPackage, 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(row.label, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            kindLabel(row)?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        ValueText(Formatters.cell(row.wifi, snap.wifiAvailable))
        ValueText(Formatters.cell(row.mobile, snap.mobileAvailable))
        ValueText(Formatters.cell(row.total, snap.wifiAvailable && snap.mobileAvailable), bold = true)
    }
}

@Composable
private fun ValueText(text: String, bold: Boolean = false, color: Color = Color.Unspecified) {
    Text(
        text,
        Modifier.width(VALUE_WIDTH),
        textAlign = TextAlign.End,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = if (bold) FontWeight.SemiBold else null,
        color = color,
        maxLines = 1,
    )
}

fun kindLabel(row: UidUsage): String? = when (row.kind) {
    RowKind.APP -> null
    RowKind.SHARED_UID -> "${row.packages.size} apps share this UID · grouped"
    RowKind.SYSTEM -> "System · UID ${row.uid}"
    RowKind.REMOVED -> "Uninstalled apps"
    RowKind.TETHERING -> "Devices using your hotspot/tethering"
    RowKind.UNKNOWN -> "Name unavailable · UID ${row.uid}"
}
