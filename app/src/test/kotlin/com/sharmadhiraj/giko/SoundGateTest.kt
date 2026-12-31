package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.voice.SoundGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundGateTest {
    private val gate = SoundGate()
    private fun play(level: Float, times: Int) = (1..times).sumOf { gate.pass(FloatArray(1_600) { if (it % 2 == 0) level else -level }).size }

    @Test
    fun `a quiet room passes nothing`() = assertEquals(0, play(0.001f, 100))

    @Test
    fun `a voice passes with the moment before it and the silence after it`() {
        play(0.001f, 50)
        assertEquals(6 + 8, play(0.05f, 8))
        assertEquals(15, play(0.001f, 100))
    }

    @Test
    fun `one click passes nothing`() {
        play(0.001f, 50)
        assertEquals(0, play(0.05f, 1) + play(0.001f, 50))
    }

    @Test
    fun `a steady hum is ignored after a while`() {
        play(0.001f, 50)
        assertTrue(play(0.02f, 200) > 0)
        assertEquals(0, play(0.02f, 100))
    }
}
