package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.setup.SetupStep
import com.sharmadhiraj.giko.setup.nextStep
import com.sharmadhiraj.giko.setup.pairingCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetupStepTest {
    @Test
    fun `asks for the first thing that is missing`() {
        assertEquals(SetupStep.WIFI, nextStep(hasWifi = false, hasDeveloperOptions = false, isWirelessDebuggingOn = false))
        assertEquals(SetupStep.WIFI, nextStep(hasWifi = false, hasDeveloperOptions = true, isWirelessDebuggingOn = true))
        assertEquals(SetupStep.DEVELOPER_OPTIONS, nextStep(hasWifi = true, hasDeveloperOptions = false, isWirelessDebuggingOn = true))
        assertEquals(SetupStep.WIRELESS_DEBUGGING, nextStep(hasWifi = true, hasDeveloperOptions = true, isWirelessDebuggingOn = false))
        assertEquals(SetupStep.PAIRING, nextStep(hasWifi = true, hasDeveloperOptions = true, isWirelessDebuggingOn = true))
    }

    @Test
    fun `takes a code however it is typed`() =
        listOf("123456", "123 456", " 123-456 ", "१२३४५६", "١٢٣٤٥٦").forEach { assertEquals(it, "123456", pairingCode(it)) }

    @Test
    fun `refuses what cannot be a code`() = listOf("", "12345", "1234567", "abc").forEach { assertNull(it, pairingCode(it)) }
}
