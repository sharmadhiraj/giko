package com.sharmadhiraj.giko.setup

import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket

/** The helper understood the request but could not do it. The message is written for the AI. */
class HelperRefused(message: String) : Exception(message)

/** Talks to the helper process. One short connection for each request. */
class HelperClient(private val port: Int, private val token: String) {
    fun text(command: String, vararg fields: Pair<String, Any>, timeoutMillis: Int = TIMEOUT_MILLIS): String =
        request(command, fields, timeoutMillis).first

    fun picture(height: Int): ByteArray = request("picture", arrayOf("height" to height), TIMEOUT_MILLIS).second

    private fun request(command: String, fields: Array<out Pair<String, Any>>, timeoutMillis: Int): Pair<String, ByteArray> =
        Socket().use { socket ->
            socket.connect(InetSocketAddress("127.0.0.1", port), CONNECT_TIMEOUT_MILLIS)
            socket.soTimeout = timeoutMillis
            val body = JSONObject().put("cmd", command).put("token", token).apply { fields.forEach { put(it.first, it.second) } }
            DataOutputStream(socket.getOutputStream()).writeBlock(body.toString().toByteArray())
            val input = DataInputStream(socket.getInputStream())
            val reply = JSONObject(input.readBlock().decodeToString())
            val data = input.readBlock()
            if (!reply.getBoolean("ok")) throw HelperRefused(reply.optString("text"))
            reply.optString("text") to data
        }

    private fun DataOutputStream.writeBlock(bytes: ByteArray) {
        writeInt(bytes.size)
        write(bytes)
        flush()
    }

    private fun DataInputStream.readBlock() = ByteArray(readInt()).also(::readFully)

    private companion object {
        const val CONNECT_TIMEOUT_MILLIS = 1_000
        const val TIMEOUT_MILLIS = 40_000
    }
}
