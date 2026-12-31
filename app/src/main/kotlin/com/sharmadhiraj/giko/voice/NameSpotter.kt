package com.sharmadhiraj.giko.voice

import android.content.Context
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig

/** What the person says to call the agent. Its sounds are in assets/name/keywords.txt. */
const val CALL = "Hey Giko"

/** Finds the call in a stream of sound, on the phone itself. */
class NameSpotter(context: Context) : AutoCloseable {
    private val spotter = KeywordSpotter(
        context.assets,
        KeywordSpotterConfig(
            featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
            modelConfig = OnlineModelConfig(
                transducer = OnlineTransducerModelConfig("name/encoder.onnx", "name/decoder.onnx", "name/joiner.onnx"),
                tokens = "name/tokens.txt", numThreads = 1, modelType = "zipformer2",
            ),
            keywordsFile = "name/keywords.txt", keywordsScore = 2f, keywordsThreshold = 0.1f, maxActivePaths = 30,
        ),
    )
    private val stream = spotter.createStream()
    private val gate = SoundGate()

    fun hears(sound: FloatArray): Boolean {
        val voice = gate.pass(sound)
        if (voice.isEmpty()) return false
        voice.forEach { stream.acceptWaveform(it, SAMPLE_RATE) }
        var isCalled = false
        while (spotter.isReady(stream)) {
            spotter.decode(stream)
            if (spotter.getResult(stream).keyword.isNotEmpty()) {
                spotter.reset(stream)
                isCalled = true
            }
        }
        return isCalled
    }

    override fun close() {
        stream.release()
        spotter.release()
    }

    companion object {
        const val SAMPLE_RATE = 16_000
    }
}
