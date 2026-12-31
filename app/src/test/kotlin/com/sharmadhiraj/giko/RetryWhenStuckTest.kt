package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.setup.retryWhenStuck
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RetryWhenStuckTest {
    private val calls = AtomicInteger()

    @Test
    fun `asks again when the first answer never comes`() {
        val answer = retryWhenStuck(tries = 3, firstMillis = 50) {
            if (calls.incrementAndGet() == 1) Thread.sleep(60_000)
            "answer"
        }
        assertEquals("answer", answer)
        assertEquals(2, calls.get())
    }

    @Test
    fun `passes an error on without asking again`() {
        assertThrows(IllegalStateException::class.java) {
            retryWhenStuck<String>(tries = 3, firstMillis = 1_000) {
                calls.incrementAndGet()
                error("refused")
            }
        }
        assertEquals(1, calls.get())
    }

    @Test
    fun `gives up when no answer ever comes`() {
        assertThrows(IOException::class.java) { retryWhenStuck(tries = 2, firstMillis = 20) { Thread.sleep(60_000) } }
    }
}
