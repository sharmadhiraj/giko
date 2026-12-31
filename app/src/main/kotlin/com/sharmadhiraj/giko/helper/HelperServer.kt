package com.sharmadhiraj.giko.helper

import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/** One request per connection, on loopback only. Every request must carry the token the app passed at start. */
class HelperServer(port: Int, private val token: String, private val build: String, private val phone: PhoneControl) {
    private val socket = ServerSocket(port, 8, InetAddress.getByName("127.0.0.1"))

    fun serve() {
        while (true) {
            val client = socket.accept()
            thread { runCatching { client.use(::answer) } }
        }
    }

    private fun answer(client: Socket) {
        client.soTimeout = READ_TIMEOUT_MILLIS
        val input = DataInputStream(client.getInputStream())
        val size = input.readInt()
        if (size !in 1..MAX_REQUEST_BYTES) return
        val request = JSONObject(String(ByteArray(size).also(input::readFully)))
        if (!isAllowed(request.optString("token"))) return
        var bytes = ByteArray(0)
        val reply = try {
            when (val result = run(request)) {
                is ByteArray -> JSONObject().put("ok", true).also { bytes = result }
                else -> JSONObject().put("ok", true).put("text", result?.toString().orEmpty())
            }
        } catch (error: Throwable) {
            val cause = error.cause ?: error
            JSONObject().put("ok", false).put("text", cause.message ?: cause.javaClass.simpleName)
        }
        val head = reply.toString().toByteArray()
        DataOutputStream(client.getOutputStream().buffered()).run {
            writeInt(head.size)
            write(head)
            writeInt(bytes.size)
            write(bytes)
            flush()
        }
        if (request.optString("cmd") == "quit") exitProcess(0)
    }

    private fun isAllowed(given: String) = MessageDigest.isEqual(given.toByteArray(), token.toByteArray())

    private fun run(request: JSONObject): Any? = when (val command = request.getString("cmd")) {
        "ping" -> build
        "open" -> phone.open(request.optInt("bridge").takeIf { it > 0 }?.let { Bridge(it, token) }, request.optBoolean("onScreen"))
        "close" -> phone.close()
        "rest" -> phone.rest()
        "launch" -> phone.launch(request.getString("component"))
        "link" -> phone.openLink(request.getString("uri"))
        "read" -> phone.read()
        "page" -> phone.readPage(request.optString("find"))
        "element" -> phone.describe(request.getInt("id"), request.optString("label"))
        "tap" -> phone.tap(request.getInt("id"), request.optBoolean("long"), request.optBoolean("quick"))
        "spot" -> phone.describeSpot(request.getInt("x"), request.getInt("y"))
        "tapAt" -> phone.tapAt(request.getInt("x"), request.getInt("y"))
        "type" -> phone.type(request.getInt("id"), request.getString("text"))
        "scroll" -> phone.scroll(request.getString("direction"), request.optInt("id", 0))
        "press" -> phone.press(request.getString("key"))
        "picture" -> phone.picture(request.optInt("height", 1200))
        "show" -> phone.showToPerson()
        "hide" -> phone.hideAgain()
        "allow" -> phone.allowSettingsAccess(request.getString("package"))
        "mayTouch" -> phone.mayTouch().toString()
        "quit" -> phone.close()
        else -> throw IllegalArgumentException("Unknown command $command")
    }

    private companion object {
        const val READ_TIMEOUT_MILLIS = 5_000
        const val MAX_REQUEST_BYTES = 1_000_000
    }
}
