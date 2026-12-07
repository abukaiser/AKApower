package com.akapower.monitor.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akapower.monitor.data.CacheState
import com.akapower.monitor.data.Formatters
import com.akapower.monitor.data.UsageRange
import com.akapower.monitor.ui.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(uid: Int, ui: UiState, data: CacheState, onBack: () -> Unit, onRange: (UsageRange) -> Unit) {
    val snap = data.snapshots[ui.range]
    val row = snap?.rows?.firstOrNull { it.uid == uid }
        // Keep the header readable even if this UID had no traffic in the chosen range.
        ?: data.snapshots.values.firstNotNullOfOrNull { s -> s.rows.firstOrNull { it.uid == uid } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(row?.label ?: "UID $uid", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(row?.primaryPackage, 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(row?.label ?: "UID $uid", style = MaterialTheme.typography.titleMedium)
                        Text("Android UID $uid", style = MaterialTheme.typography.bodySmall)
                        row?.let { r -> kindLabel(r)?.let { Text(it, style = MaterialTheme.typography.bodySmall) } }
                    }
                }
            }
            item { RangeSelector(ui.range, onRange, Modifier.fillMaxWidth()) }
            if (ui.range in ui.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }

            val inRange = snap?.rows?.firstOrNull { it.uid == uid }
            when {
                snap == null -> item { Text("No data loaded for ${ui.range.label} yet.") }
                else -> {
                    if (inRange == null) {
                        item { Text("Android reported no traffic for this app in ${ui.range.label.lowercase()} (0 B).") }
                    }
                    val wr = inRange?.wifiRx ?: 0; val wt = inRange?.wifiTx ?: 0
                    val mr = inRange?.mobileRx ?: 0; val mt = inRange?.mobileTx ?: 0
                    item { TrafficCard("Wi-Fi", wr, wt, snap.wifiAvailable) }
                    item { TrafficCard("Mobile data (All SIMs combined)", mr, mt, snap.mobileAvailable) }
                    item { TrafficCard("Combined", wr + mr, wt + mt, snap.wifiAvailable && snap.mobileAvailable) }
                }
            }
            if (row != null && row.packages.size > 1) {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Packages sharing this UID", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Android counts traffic per UID, so it can't be split between these packages.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            row.packages.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            } else if (row?.primaryPackage != null) {
                item { Text("Package: ${row.primaryPackage}", style = MaterialTheme.typography.bodySmall) }
            }
            item {
                Text(
                    "Download = received (rx), upload = sent (tx). Android may publish recent traffic with a delay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TrafficCard(title: String, rx: Long, tx: Long, available: Boolean) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Line("Download", Formatters.cell(rx, available))
            Line("Upload", Formatters.cell(tx, available))
            Line("Total", Formatters.cell(rx + tx, available), bold = true)
        }
    }
}

@Composable
private fun Line(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f))
        Text(value, textAlign = TextAlign.End, fontWeight = if (bold) FontWeight.SemiBold else null)
    }
}
