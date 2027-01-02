package com.zaplink

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zaplink.ui.dashboard.DashboardScreen
import com.zaplink.ui.dashboard.DashboardViewModel
import com.zaplink.ui.theme.ZapLinkTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val server = (application as ZapLinkApp).embeddedServer
        setContent {
            ZapLinkTheme {
                val dashboardViewModel: DashboardViewModel =
                    viewModel(factory = DashboardViewModel.factory(server))
                val state by dashboardViewModel.uiState.collectAsStateWithLifecycle()
                DashboardScreen(
                    serverStatus = state.serverStatus,
                    localAddress = state.localAddress,
                    serverUrl = state.serverUrl,
                    lastError = state.lastError,
                    onStartSharing = dashboardViewModel::startSharing,
                    onStopSharing = dashboardViewModel::stopSharing,
                )
            }
        }
    }
}
