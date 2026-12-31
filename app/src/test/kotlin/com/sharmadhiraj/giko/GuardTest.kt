package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.agent.Guard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardTest {
    private fun tap(role: String, label: String, isFinal: Boolean = false) = Guard.needsYes("[3] $role \"$label\"", label, isFinal)

    @Test
    fun `asks before buttons that cannot be undone, even when the AI does not say so`() {
        for (label in listOf("Send", "Pay ₹499", "PLACE ORDER", "Delete chat", "Confirm", "भेजें", "Löschen")) assertTrue(label, tap("button", label))
        assertTrue(tap("icon button", "Send"))
        assertTrue("a page can draw a button as plain text", tap("text", "Send"))
    }

    @Test
    fun `asks when the AI marks the step as final`() = assertTrue(tap("button", "Go", isFinal = true))

    @Test
    fun `does not ask for harmless steps`() {
        for (label in listOf("Next", "Search", "Order history", "Sender name", "Postcode", "Bookmarks", "")) assertFalse(label, tap("button", label))
        assertFalse(tap("field", "Send a message"))
        assertFalse("a long text is content", tap("item", "Ravi: please send me the papers when you are back home, we need them"))
    }

    @Test
    fun `enter only searches in a search field`() {
        assertFalse(Guard.enterNeedsYes("[1] field \"Search Google or type URL\"", "Search Google or type URL", false))
        assertFalse(Guard.enterNeedsYes("[1] search field (empty)", "", false))
        assertTrue(Guard.enterNeedsYes("[1] field \"Message\" = \"search\"", "Message", false))
        assertTrue(Guard.enterNeedsYes("[1] field (empty)", "", false))
        assertTrue(Guard.enterNeedsYes("[1] search field \"Search\"", "Search", true))
    }
}
