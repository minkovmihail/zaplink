package com.zaplink.ui.dashboard

import com.zaplink.core.ServerStatus
import com.zaplink.server.EmbeddedServer
import com.zaplink.server.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun awaitStatus(
        viewModel: DashboardViewModel,
        expected: ServerStatus,
        timeoutMs: Long = 10_000,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (viewModel.uiState.value.serverStatus != expected &&
            System.currentTimeMillis() < deadline
        ) {
            delay(25)
        }
        assertEquals(expected, viewModel.uiState.value.serverStatus)
    }

    @Test
    fun startAndStopSharingReflectsServerStatusReactively() = runBlocking {
        val server = EmbeddedServer(ServerConfig(port = 0))
        val viewModel = DashboardViewModel(server)
        try {
            assertEquals(ServerStatus.Stopped, viewModel.uiState.value.serverStatus)

            viewModel.startSharing()
            awaitStatus(viewModel, ServerStatus.Running)
            assertNotNull(viewModel.uiState.value.boundPort)

            viewModel.stopSharing()
            awaitStatus(viewModel, ServerStatus.Stopped)
        } finally {
            server.stop()
        }
    }

    @Test
    fun initialStateIsStopped() {
        val viewModel = DashboardViewModel(EmbeddedServer(ServerConfig(port = 0)))
        assertEquals(
            ServerStatus.Stopped,
            viewModel.uiState.value.serverStatus,
        )
    }
}
