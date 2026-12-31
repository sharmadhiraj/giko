package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.agent.Lessons
import com.sharmadhiraj.giko.agent.asLesson
import com.sharmadhiraj.giko.ai.ToolCall
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LessonsTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val lessons by lazy { Lessons(folder.root.resolve("lessons.json")) }

    @Test
    fun `helps with a similar task and stays out of others`() {
        lessons.learn("Work out 15 x 17 in the calculator", listOf("open", "press 15×17="), emptyList(), 1)
        assertTrue("press 15×17=" in lessons.hintFor("work out 23.5 x 9 in the Calculator"))
        assertEquals("", lessons.hintFor("Play some music"))
        assertTrue("open" in Lessons(folder.root.resolve("lessons.json")).hintFor("Work out 1 x 2 in the calculator"))
    }

    @Test
    fun `heals a way that stopped working and keeps the shorter one`() {
        lessons.learn("Turn on dark mode", listOf("a", "b"), emptyList(), 1)
        lessons.learn("Turn on dark mode", listOf("a", "b", "c"), emptyList(), 2)
        assertFalse("\nc" in lessons.hintFor("Turn on dark mode"))
        lessons.learn("Turn on dark mode", listOf("a", "x", "c"), listOf("b: gone"), 3)
        val hint = lessons.hintFor("Turn on dark mode")
        assertTrue("\nx" in hint && "Did not work: b: gone" in hint && "\nb" !in hint)
        assertEquals(1, lessons.size)
    }

    @Test
    fun `knows the favourites and forgets everything`() {
        lessons.learn("Weather tomorrow", listOf("a"), emptyList(), 1)
        repeat(2) { lessons.learn("Turn on dark mode", listOf("a"), emptyList(), 2) }
        assertEquals(listOf("Turn on dark mode", "Weather tomorrow"), lessons.favourites(5))
        lessons.forget()
        assertEquals(0, lessons.size)
        assertEquals("", lessons.hintFor("Turn on dark mode"))
    }

    @Test
    fun `keeps labels but no numbers of elements`() {
        val tap = ToolCall("1", "tap", JSONObject("""{"elements":[{"id":12,"label":"Send"}]}"""))
        assertEquals(0, JSONObject(tap.asLesson()!!.removePrefix("tap ")).getJSONArray("elements").getJSONObject(0).getInt("id"))
        assertTrue("Send" in tap.asLesson()!!)
        assertNull(ToolCall("2", "look", JSONObject()).asLesson())
    }
}
