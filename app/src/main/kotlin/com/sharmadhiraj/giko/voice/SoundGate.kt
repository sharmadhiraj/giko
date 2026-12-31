package com.sharmadhiraj.giko.voice

import kotlin.math.sqrt

/** Lets sound through only while somebody may be talking, so a quiet room costs almost no battery. */
class SoundGate {
    private val before = ArrayDeque<FloatArray>()
    private var background = START_LEVEL
    private var openFor = 0

    /** One loud moment is a click or a knock, a voice is loud for longer. */
    private var wasLoud = emptyList<Boolean>()

    /** What to listen to now, with the moment before it got loud, or nothing. One [sound] is a tenth of a second. */
    fun pass(sound: FloatArray): List<FloatArray> {
        val level = sqrt(sound.fold(0f) { sum, value -> sum + value * value } / sound.size)
        val isLoud = level > maxOf(background * CLEARLY_LOUDER, QUIETEST_VOICE)
        wasLoud = (wasLoud + isLoud).takeLast(3)
        if (isLoud && openFor > 0 || wasLoud.count { it } >= 2) openFor = HOLD
        background = minOf(level, background * RISE).coerceAtLeast(SILENCE)
        if (openFor == 0) {
            before.addLast(sound)
            if (before.size > KEEP_BEFORE) before.removeFirst()
            return emptyList()
        }
        openFor--
        return (before + listOf(sound)).also { before.clear() }
    }

    private companion object {
        const val START_LEVEL = 0.01f
        const val SILENCE = 0.0005f
        const val QUIETEST_VOICE = 0.002f
        const val CLEARLY_LOUDER = 2.5f

        /** A steady noise, such as a fan, becomes the background within seconds. */
        const val RISE = 1.03f
        const val HOLD = 15
        const val KEEP_BEFORE = 7
    }
}
