package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.agent.Agent
import com.sharmadhiraj.giko.agent.yesOrNo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YesOrNoTest {
    @Test
    fun `a no in any guess wins, a yes must be a likely guess`() {
        assertEquals(Agent.NO, yesOrNo(listOf("yes", "yeah", "guess", "less", "no")))
        assertEquals(Agent.YES, yesOrNo(listOf("Jaan", "done")))
        assertEquals(null, yesOrNo(listOf("s", "chess", "guess", "yes")))
        assertEquals(null, yesOrNo(emptyList()))
    }

    @Test
    fun `understands a clear yes`() =
        listOf("Yes", "yes, send it", "OK.", "Go ahead", "हजुर", "हुन्छ", "हाँ").forEach { assertEquals(it, Agent.YES, yesOrNo(it)) }

    @Test
    fun `a no anywhere wins`() =
        listOf("No", "no, yes was wrong", "don't do it", "Do not send, okay?", "Stop", "होइन", "नहीं").forEach { assertEquals(it, Agent.NO, yesOrNo(it)) }

    @Test
    fun `does not guess`() = listOf("", "maybe", "yesterday", "what is this", "know").forEach { assertNull(it, yesOrNo(it)) }
}
