package com.zaplink.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaplink.server.ServerStatus
import com.zaplink.ui.theme.ZapLinkTheme

/**
 * M1 dashboard.
 *
 * Shows the app identity, the reactive server status, the LAN address,
 * and Start/Stop sharing controls. All state is observed reactively
 * from [ServerViewModel]; nothing here owns server logic.
 */
@Composable
fun DashboardScreen(
    viewModel: ServerViewModel,
    onAddFiles: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DashboardScreen(
        uiState = uiState,
        onStartSharing = viewModel::startSharing,
        onStopSharing = viewModel::stopSharing,
        onAddFiles = onAddFiles,
    )
}

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onStartSharing: () -> Unit,
    onStopSharing: () -> Unit,
    onAddFiles: () -> Unit = {},
) {
    val status = uiState.status
    val localAddress = uiState.localAddress ?: status.localAddress
    val isRunning = status.isRunning

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Top,
        ) {
            Spacer(Modifier.height(32.dp))

            // App identity.
            Text(
                text = "ZapLink",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Fast. Local. Private.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(32.dp))

            // Server status card.
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Server status",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isRunning) "Running" else "Stopped",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.semantics {
                                    contentDescription = "Server status: ${if (isRunning) "Running" else "Stopped"}"
                                },
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        if (isRunning) {
                            Button(onClick = onStopSharing) {
                                Text("Stop Sharing")
                            }
                        } else {
                            Button(onClick = onStartSharing) {
                                Text("Start Sharing")
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))

                    // LAN address / share URL.
                    if (isRunning && status.shareUrl != null) {
                        Text(
                            text = "Reachable at ${status.shareUrl}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.semantics {
                                contentDescription = "Share URL: ${status.shareUrl}"
                            },
                        )
                    } else if (localAddress != null) {
                        Text(
                            text = "Local address: $localAddress:${ServerStatus.Stopped.port}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics {
                                contentDescription = "Local address: $localAddress"
                            },
                        )
                    } else {
                        Text(
                            text = "No local network address found. Connect to Wi-Fi to share.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Startup failure, if any.
                    status.errorMessage?.let { error ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics {
                                contentDescription = "Server error: $error"
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // User-selected files (SAF): files MediaStore does not
            // index, e.g. APKs or documents in Downloads.
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onAddFiles) {
                    Text("Add files")
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Pick files to share with devices on your network.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(24.dp))

            // Recent transfers.
            Text(
                text = "Recent Transfers",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            Text(
                text = "No transfers yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Preview(showBackground = true)
@Preview(
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun DashboardScreenPreview() {
    ZapLinkTheme {
        DashboardScreen(
            uiState = DashboardUiState(
                status = ServerStatus(
                    state = ServerStatus.State.RUNNING,
                    localAddress = "192.168.1.42",
                    port = 8080,
                ),
                localAddress = "192.168.1.42",
            ),
            onStartSharing = {},
            onStopSharing = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DashboardScreenStoppedPreview() {
    ZapLinkTheme {
        DashboardScreen(
            uiState = DashboardUiState(
                status = ServerStatus(
                    state = ServerStatus.State.STOPPED,
                    localAddress = "192.168.1.42",
                    port = 8080,
                ),
                localAddress = "192.168.1.42",
            ),
            onStartSharing = {},
            onStopSharing = {},
        )
    }
}