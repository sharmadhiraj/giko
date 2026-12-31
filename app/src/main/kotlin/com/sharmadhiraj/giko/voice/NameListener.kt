package com.sharmadhiraj.giko.voice

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import com.sharmadhiraj.giko.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Waits for the call. Never on a locked phone, so nobody else can give it tasks. */
class NameListener(private val context: Context, private val onCalled: () -> Unit) {
    private val keyguard = context.getSystemService(KeyguardManager::class.java)

    suspend fun run() = withContext(Dispatchers.Default) {
        NameSpotter(context).use { spotter ->
            combine(Microphone.isFree, isUnlocked()) { isFree, isUnlocked -> isFree && isUnlocked }.distinctUntilChanged().collectLatest { mayListen ->
                while (mayListen) {
                    listen(spotter)
                    delay(RETRY_MILLIS)
                }
            }
        }
    }

    /** On its own thread: reading blocks, and would keep the signal to stop from coming through. */
    @SuppressLint("MissingPermission")
    private suspend fun listen(spotter: NameSpotter) = withContext(Dispatchers.IO) {
        val microphone = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, NameSpotter.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
            NameSpotter.SAMPLE_RATE * Short.SIZE_BYTES,
        )
        try {
            if (microphone.state != AudioRecord.STATE_INITIALIZED) return@withContext
            microphone.startRecording()
            if (BuildConfig.DEBUG) Log.d("GikoTest", "EAR waits for the name")
            val sound = ShortArray(NameSpotter.SAMPLE_RATE / 10)
            while (isActive) {
                val count = microphone.read(sound, 0, sound.size)
                if (count <= 0) return@withContext
                if (spotter.hears(FloatArray(count) { sound[it] / 32768f }) && !keyguard.isDeviceLocked) withContext(Dispatchers.Main) { onCalled() }
            }
        } finally {
            microphone.release()
        }
    }

    /** The phone locks some time after the screen went off and tells nobody, so this also looks now and then. */
    private fun isUnlocked(): Flow<Boolean> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(!keyguard.isDeviceLocked)
            }
        }
        val changes = IntentFilter(Intent.ACTION_USER_PRESENT).apply { addAction(Intent.ACTION_SCREEN_OFF) }
        context.registerReceiver(receiver, changes, Context.RECEIVER_NOT_EXPORTED)
        launch {
            while (true) {
                send(!keyguard.isDeviceLocked)
                delay(LOOK_AGAIN_MILLIS)
            }
        }
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    private companion object {
        const val RETRY_MILLIS = 2_000L
        const val LOOK_AGAIN_MILLIS = 20_000L
    }
}
