package com.sharmadhiraj.giko.setup

import android.content.Context
import android.os.Build
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.cert.Certificate
import java.security.interfaces.RSAPrivateCrtKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.RSAPublicKeySpec

/** The app's connection to the phone's own Wireless debugging. */
class AdbLink(context: Context) : AbsAdbConnectionManager() {
    private val keys = loadKeys(File(context.noBackupFilesDir, "adb_key"))
    private val certificate = selfSignedCertificate(keys, NAME)

    init {
        api = Build.VERSION.SDK_INT
        isThrowOnUnauthorised = true
    }

    override fun getPrivateKey(): PrivateKey = keys.private

    override fun getCertificate(): Certificate = certificate

    override fun getDeviceName() = NAME

    /** The library can miss the phone's answer to a new stream. It then waits forever and blocks every other call. */
    @Synchronized
    override fun openStream(destination: String): AdbStream = retryWhenStuck(OPEN_TRIES, OPEN_MILLIS) { super.openStream(destination) }

    /** Runs a command with shell rights. Android logs the command, so anything secret goes into [input]. */
    fun run(command: String, input: String = ""): String = openStream("exec:$command").use { stream ->
        if (input.isNotEmpty()) {
            stream.write(input.toByteArray(), 0, input.length)
            stream.flush()
        }
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4_096)
        while (true) {
            val size = readOrEnd(stream, buffer)
            if (size < 0) break
            output.write(buffer, 0, size)
        }
        output.toByteArray().decodeToString().trim()
    }

    /** The library reports the normal end of a stream as an error. */
    private fun readOrEnd(stream: AdbStream, buffer: ByteArray): Int = try {
        stream.read(buffer, 0, buffer.size)
    } catch (_: IOException) {
        -1
    }

    private fun loadKeys(file: File): KeyPair {
        if (!file.exists()) {
            val fresh = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
            file.writeBytes(fresh.private.encoded)
        }
        val factory = KeyFactory.getInstance("RSA")
        val private = factory.generatePrivate(PKCS8EncodedKeySpec(file.readBytes())) as RSAPrivateCrtKey
        return KeyPair(factory.generatePublic(RSAPublicKeySpec(private.modulus, private.publicExponent)), private)
    }

    private companion object {
        const val NAME = "Giko"
        const val OPEN_TRIES = 4
        const val OPEN_MILLIS = 400L
    }
}
