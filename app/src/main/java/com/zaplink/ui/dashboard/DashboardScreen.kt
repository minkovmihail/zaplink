package com.zaplink.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zaplink.core.ServerStatus
import com.zaplink.ui.theme.ZapLinkTheme

/**
 * Main dashboard. Presentational: the caller supplies the
 * reactive state (from [DashboardViewModel]) and start/stop
 * actions. While the server is [ServerStatus.Running] the
 * button stops it and the LAN address / URL are shown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    serverStatus: ServerStatus = ServerStatus.Stopped,
    localAddress: String? = null,
    serverUrl: String? = null,
    lastError: String? = null,
    mediaAccessGranted: Boolean = false,
    onStartSharing: () -> Unit = {},
    onStopSharing: () -> Unit = {},
    onRequestMediaAccess: () -> Unit = {},
    onAddFiles: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text(text = "ZapLink") })
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "ZapLink",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Fast. Local. Private.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            ServerStatusCard(serverStatus = serverStatus)

            if (serverStatus == ServerStatus.Running && serverUrl != null) {
                ConnectionCard(localAddress = localAddress, serverUrl = serverUrl)
            }

            if (serverStatus == ServerStatus.Running && !mediaAccessGranted) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Media access is not granted, so no MediaStore files can be listed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onRequestMediaAccess,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = "Grant Media Access")
                    }
                }
            }

            if (serverStatus == ServerStatus.Running) {
                Button(
                    onClick = onAddFiles,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "Add Files to Share")
                }
            }

            if (serverStatus == ServerStatus.Error && lastError != null) {
                Text(
                    text = lastError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            when (serverStatus) {
                ServerStatus.Running -> Button(
                    onClick = onStopSharing,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "Stop Sharing")
                }

                ServerStatus.Starting -> Button(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "Starting...")
                }

                ServerStatus.Stopped, ServerStatus.Error -> Button(
                    onClick = onStartSharing,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "Start Sharing")
                }
            }

            RecentTransfersSection()
        }
    }
}

@Composable
private fun ServerStatusCard(serverStatus: ServerStatus) {
    val indicatorColor = when (serverStatus) {
        ServerStatus.Running -> Color(0xFF2E7D32)
        ServerStatus.Starting -> Color(0xFFF9A825)
        ServerStatus.Error -> MaterialTheme.colorScheme.error
        ServerStatus.Stopped -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(indicatorColor),
            )
            Column {
                Text(
                    text = "Server status",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = serverStatus.label,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun ConnectionCard(localAddress: String?, serverUrl: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Share this address",
                style = MaterialTheme.typography.titleMedium,
            )
            if (localAddress != null) {
                Text(
                    text = localAddress,
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Text(
                text = serverUrl,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = "Open this address in a browser on another device " +
                    "on the same Wi-Fi network.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun RecentTransfersSection() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Recent Transfers",
            style = MaterialTheme.typography.titleMedium,
        )
        HorizontalDivider()
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "No transfers yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true)
@Composable
private fun DashboardScreenStoppedPreview() {
    ZapLinkTheme {
        DashboardScreen()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true)
@Composable
private fun DashboardScreenRunningPreview() {
    ZapLinkTheme {
        DashboardScreen(
            serverStatus = ServerStatus.Running,
            localAddress = "192.168.1.42",
            serverUrl = "http://192.168.1.42:8080",
        )
    }
}
