package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.agent.Agent
import com.sharmadhiraj.giko.agent.yesOrNo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YesOrNoTest {
    @Test
    fun `understands a clear yes`() =
        listOf("Yes", "yes, send it", "OK.", "Go ahead", "हजुर", "हुन्छ", "हाँ").forEach { assertEquals(it, Agent.YES, yesOrNo(it)) }

    @Test
    fun `a no anywhere wins`() =
        listOf("No", "no, yes was wrong", "don't do it", "Do not send, okay?", "Stop", "होइन", "नहीं").forEach { assertEquals(it, Agent.NO, yesOrNo(it)) }

    @Test
    fun `does not guess`() = listOf("", "maybe", "yesterday", "what is this", "know").forEach { assertNull(it, yesOrNo(it)) }
}
