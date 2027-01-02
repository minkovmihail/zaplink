package com.zaplink

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaplink.platform.MediaPermissionChecker
import com.zaplink.platform.PickedFilesStore
import com.zaplink.server.EmbeddedServer
import com.zaplink.ui.dashboard.DashboardScreen
import com.zaplink.ui.dashboard.DashboardViewModel
import com.zaplink.ui.theme.ZapLinkTheme

class MainActivity : ComponentActivity() {

    private lateinit var dashboardViewModel: DashboardViewModel
    private lateinit var permissionChecker: MediaPermissionChecker
    private lateinit var permissionLauncher: ActivityResultLauncher<Array<String>>
    private lateinit var filePickerLauncher: ActivityResultLauncher<Array<String>>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val server: EmbeddedServer = (application as ZapLinkApp).embeddedServer
        permissionChecker = MediaPermissionChecker(this)
        dashboardViewModel = ViewModelProvider(
            this,
            DashboardViewModel.factory(server) { permissionChecker.isAllGranted() },
        )[DashboardViewModel::class.java]

        permissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) {
            dashboardViewModel.refreshMediaAccess()
        }

        filePickerLauncher = registerForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments(),
        ) { uris ->
            val store = PickedFilesStore(this)
            for (uri in uris) {
                // Persist a read grant so the catalog can open the
                // file later (e.g. after the app restarts) without
                // re-picking or requesting broad storage access.
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                store.add(uri)
            }
        }

        if (!permissionChecker.isAllGranted()) {
            permissionLauncher.launch(permissionChecker.requiredPermissions().toTypedArray())
        }

        setContent {
            ZapLinkTheme {
                val state by dashboardViewModel.uiState.collectAsStateWithLifecycle()
                DashboardScreen(
                    serverStatus = state.serverStatus,
                    localAddress = state.localAddress,
                    serverUrl = state.serverUrl,
                    lastError = state.lastError,
                    mediaAccessGranted = state.mediaAccessGranted,
                    onStartSharing = dashboardViewModel::startSharing,
                    onStopSharing = dashboardViewModel::stopSharing,
                    onRequestMediaAccess = {
                        permissionLauncher.launch(permissionChecker.requiredPermissions().toTypedArray())
                    },
                    onAddFiles = { filePickerLauncher.launch(arrayOf("*/*")) },
                )
            }
        }
    }
}
