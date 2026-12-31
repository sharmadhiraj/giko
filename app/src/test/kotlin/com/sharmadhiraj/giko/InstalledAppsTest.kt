package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.agent.InstalledApp
import com.sharmadhiraj.giko.agent.named
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class InstalledAppsTest {
    private val apps = listOf(
        "Chrome" to "chrome", "Google Maps" to "maps", "Maps Go" to "maps.go", "WhatsApp" to "wa", "WhatsApp Business" to "wa.b", "X" to "x",
        "ACME" to "com.acme", "ACME (Test)" to "com.acme.test", "Quick Copy" to "a.copy", "Quick Copy" to "b.copy", "YouTube" to "yt", "घडी" to "clock",
    ).map { (name, id) -> InstalledApp(name, "$id/Main") }

    private fun opened(name: String) = apps.named(name).packageName
    private fun refusal(name: String) = assertThrows(IllegalArgumentException::class.java) { apps.named(name) }.message!!

    @Test
    fun `finds apps by the names people use`() {
        assertEquals("wa", opened("whatsapp"))
        assertEquals("maps", opened("Google Maps app"))
        assertEquals("chrome", opened("Chrome browser"))
        assertEquals("x", opened("x"))
        assertEquals("yt", opened("You Tube"))
        assertEquals("clock", opened("घडी"))
        assertEquals("b.copy", opened("b.copy"))
    }

    @Test
    fun `never opens a similar app instead`() {
        assertEquals("com.acme.test", opened("Acme test"))
        assertEquals("com.acme.test", opened("acme (test) app"))
        assertEquals("com.acme", opened("Acme"))
        assertTrue("com.acme.test" in refusal("Acme staging"))
        assertTrue("Chrome (chrome)" in refusal("Chrome Beta"))
    }

    @Test
    fun `asks which one when names are the same`() {
        assertTrue(refusal("Quick Copy").let { "a.copy" in it && "b.copy" in it })
        assertTrue("Installed: Chrome" in refusal("Spotify"))
        assertTrue("Installed: Chrome" in refusal(" "))
    }
}
