package com.zaplink

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.zaplink.ui.dashboard.DashboardScreen
import com.zaplink.ui.dashboard.ServerViewModel
import com.zaplink.ui.theme.ZapLinkTheme

class MainActivity : ComponentActivity() {

    private val serverViewModel: ServerViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val app = application as ZapLinkApp
                return ServerViewModel(app.server) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            ZapLinkTheme {
                DashboardScreen(
                    viewModel = serverViewModel,
                )
            }
        }
    }
}