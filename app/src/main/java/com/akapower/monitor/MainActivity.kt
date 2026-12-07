package com.akapower.monitor

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.akapower.monitor.ui.AppRoot
import com.akapower.monitor.ui.MainViewModel
import com.akapower.monitor.ui.theme.AkaTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { AkaTheme { AppRoot(viewModel) } }
    }

    /** Opened again from the widget: show the full data list, not an old detail page. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.select(null)
    }
}
