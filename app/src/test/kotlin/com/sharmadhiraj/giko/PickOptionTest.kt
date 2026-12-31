package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.agent.Question
import com.sharmadhiraj.giko.agent.QuestionKind
import com.sharmadhiraj.giko.agent.pickOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PickOptionTest {
    private val options = listOf("Mail", "Work mail", "Messages (SIM 2)")

    @Test
    fun `finds the option that was said`() {
        assertEquals("Mail", pickOption(listOf("mail"), options))
        assertEquals("Messages (SIM 2)", pickOption(listOf("massages", "the messages sim 2 please"), options))
    }

    @Test
    fun `leaves other answers to the AI`() {
        assertNull(pickOption(listOf("none of them"), options))
        assertNull("both fit", pickOption(listOf("my work mail please"), options))
        assertNull(pickOption(emptyList(), options))
    }

    @Test
    fun `reads the options aloud`() {
        assertEquals("Which one? Mail, Work mail or Messages (SIM 2)?", Question(QuestionKind.TEXT, "Which one?", options).spoken)
        assertEquals("Which city?", Question(QuestionKind.TEXT, "Which city?").spoken)
    }
}
