package com.zaplink

import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.zaplink.platform.requiredMediaPermissions
import com.zaplink.ui.dashboard.DashboardScreen
import com.zaplink.ui.dashboard.ServerViewModel
import com.zaplink.ui.theme.ZapLinkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val app: ZapLinkApp get() = application as ZapLinkApp

    private val serverViewModel: ServerViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ServerViewModel(app.server) as T
            }
        }
    }

    /**
     * Media browsing degrades gracefully when access is denied: the
     * server simply lists fewer files. The result is therefore
     * intentionally not acted upon.
     */
    private val mediaPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    /** Persists user-picked files (SAF) so the server can share them. */
    private val openDocumentsLauncher =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty()) {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        runCatching { app.userSelectedFiles.addUris(uris) }
                            .onFailure { Log.w(TAG, "Could not persist picked files", it) }
                    }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        requestMediaPermissionsIfNeeded()
        setContent {
            ZapLinkTheme {
                DashboardScreen(
                    viewModel = serverViewModel,
                    onAddFiles = {
                        openDocumentsLauncher.launch(arrayOf("*/*"))
                    },
                )
            }
        }
    }

    private fun requestMediaPermissionsIfNeeded() {
        val missing = requiredMediaPermissions().filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            mediaPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    private companion object {
        const val TAG = "ZapLink"
    }
}
