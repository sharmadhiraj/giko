package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.agent.ScreenText
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenTextTest {
    private val first = "App: shop\n[1] heading \"Cart\"\n[2] field \"Name\" (empty)\n[3] button \"Next\"\n[4] text \"One item\""

    @Test
    fun `sends the whole screen first, then only what changed`() {
        val screen = ScreenText()
        assertEquals(first, screen.next(first))
        assertEquals("The screen did not change.", screen.next(first))
        val second = first.replace("(empty)", "= \"Asha\"").replace("\n[4] text \"One item\"", "\n[5] text \"Saved\"")
        assertEquals("Same screen as before, with these changes:\n[2] field \"Name\" = \"Asha\"\n[5] text \"Saved\"\nGone: [4]", screen.next(second))
    }

    @Test
    fun `sends the whole screen when another app or page opens`() {
        val screen = ScreenText()
        screen.next(first)
        val otherApp = first.replace("App: shop", "App: mail")
        assertEquals(otherApp, screen.next(otherApp))
        val otherPage = "App: mail\n[7] heading \"Inbox\"\n[8] item \"Ravi\"\n[9] item \"Asha\""
        assertEquals(otherPage, screen.next(otherPage))
    }
}
