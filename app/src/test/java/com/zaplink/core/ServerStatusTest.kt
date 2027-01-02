package com.zaplink.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ServerStatusTest {

    @Test
    fun stoppedHasExpectedLabel() {
        assertEquals("Stopped", ServerStatus.Stopped.label)
    }

    @Test
    fun runningHasExpectedLabel() {
        assertEquals("Running", ServerStatus.Running.label)
    }

    @Test
    fun startingAndErrorHaveExpectedLabels() {
        assertEquals("Starting", ServerStatus.Starting.label)
        assertEquals("Error", ServerStatus.Error.label)
    }
}
