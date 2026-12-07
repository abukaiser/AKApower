package com.akapower.monitor.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.akapower.monitor.ui.UiState

@Composable
fun OnboardingScreen(ui: UiState, onOpenSettings: (android.content.Context) -> Unit, onSkip: () -> Unit) {
    val context = LocalContext.current
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Welcome to AKApower", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                "To show how much Wi-Fi and mobile data each app used, Android requires a special " +
                    "permission called Usage Access.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text("What it allows", style = MaterialTheme.typography.titleMedium)
            Text(
                "• Reading Android's own per-app network statistics.\n" +
                    "• Nothing is uploaded: the app has no internet permission, account or analytics. " +
                    "All numbers stay on this phone.\n" +
                    "• You can turn it off any time in Settings › Usage access.",
            )
            Text("How to turn it on", style = MaterialTheme.typography.titleMedium)
            Text(
                "1. Tap the button below.\n" +
                    "2. Find AKApower in the list and open it.\n" +
                    "3. Turn on “Permit usage access” (wording varies on HiOS).\n" +
                    "4. Press Back to return here.",
            )
            if (ui.returnedWithoutAccess) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(
                        "Usage Access is still off. Per-app data can't be shown until it's on. " +
                            "Battery level works without it.",
                        Modifier.padding(14.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Button(onClick = { onOpenSettings(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("Open Usage Access settings")
            }
            TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) {
                Text("Not now (battery only)")
            }
            RestrictedSettingsHelp()
        }
    }
}
