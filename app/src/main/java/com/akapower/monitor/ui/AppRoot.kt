package com.akapower.monitor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akapower.monitor.ui.screens.DetailScreen
import com.akapower.monitor.ui.screens.MainScreen
import com.akapower.monitor.ui.screens.OnboardingScreen

@Composable
fun AppRoot(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onResume() }

    val selected = ui.selectedUid
    when {
        !ui.onboardingDone && data.usageAccessGranted != true ->
            OnboardingScreen(ui = ui, onOpenSettings = vm::openUsageAccessSettings, onSkip = vm::finishOnboarding)

        selected != null -> {
            BackHandler { vm.select(null) }
            DetailScreen(uid = selected, ui = ui, data = data, onBack = { vm.select(null) }, onRange = vm::setRange)
        }

        else -> MainScreen(vm = vm, ui = ui, data = data)
    }
}
