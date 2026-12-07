package com.akapower.monitor

import android.app.Application
import com.akapower.monitor.work.RefreshScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AkaPowerApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // If the launcher dropped our onDisabled/onEnabled (it happens after restores
        // or launcher crashes), make periodic work match the widgets actually placed.
        appScope.launch { RefreshScheduler.reconcile(this@AkaPowerApp) }
    }
}
