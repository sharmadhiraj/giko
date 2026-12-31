package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.agent.asSentence
import org.junit.Assert.assertEquals
import org.junit.Test

class SentenceTest {
    @Test
    fun `starts plain words with a capital`() {
        assertEquals("Ok", "ok".asSentence())
        assertEquals("Hello, it is done.", " hello, it is done.".asSentence())
        assertEquals("Done.", "done.".asSentence())
        assertEquals("Émile is here", "émile is here".asSentence())
    }

    @Test
    fun `shows no stars or hashes of an AI that decorates its answers`() =
        assertEquals("Total: 540 for 2 * 3 people", "## Total: **540** for `2 * 3` people".asSentence())

    @Test
    fun `leaves names, addresses and other scripts alone`() =
        listOf("iPhone 17 is cheaper", "google.com is open", "me@site.org", "255", "काम भयो", "").forEach { assertEquals(it, it.asSentence()) }
}
