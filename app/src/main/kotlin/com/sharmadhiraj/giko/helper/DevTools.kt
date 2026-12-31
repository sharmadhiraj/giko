package com.sharmadhiraj.giko.helper

import android.util.Base64
import java.io.BufferedInputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.concurrent.thread
import org.json.JSONArray
import org.json.JSONObject

/**
 * A browser's own debugging channel. Android lets only the adb service reach it, so the app passes it on through a local port
 * (see BrowserBridge). The first line sent says who asks and which browser is wanted.
 */
class DevTools(private val bridgePort: Int, private val token: String, private val browser: String) {
    fun pages(): List<JSONObject> = connect(LIST_TIMEOUT_MILLIS).use { socket ->
        socket.getOutputStream().write("GET /json/list HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n".toByteArray())
        val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
        val size = readHeaders(input).firstNotNullOf { it.lowercase().substringAfter("content-length:", "").trim().toIntOrNull() }
        val pages = JSONArray(String(ByteArray(size).also(input::readFully)))
        (0 until pages.length()).map(pages::getJSONObject).filter { it.optString("type") == "page" }
    }

    /** Sleeping tabs do not answer for a long time, so the next one is asked before the last one has answered. */
    fun visibleTab(): DevToolsTab? {
        val visible = CompletableFuture<DevToolsTab>()
        val paths = pages().map { it.optString("webSocketDebuggerUrl").substringAfter("localhost", "") }.filter { it.isNotEmpty() }
        for (path in paths.take(MAX_TABS)) {
            thread(isDaemon = true) {
                val tab = runCatching { DevToolsTab(this, path) }.getOrNull() ?: return@thread
                val isWanted = runCatching { tab.isVisible() }.getOrDefault(false) && visible.complete(tab)
                if (!isWanted) tab.close()
            }
            visible.within(HEAD_START_MILLIS)?.let { return it }
        }
        return visible.within(ANSWER_MILLIS) ?: if (visible.cancel(false)) null else visible.get()
    }

    private fun <T> CompletableFuture<T>.within(millis: Long): T? = try {
        get(millis, TimeUnit.MILLISECONDS)
    } catch (_: TimeoutException) {
        null
    }

    fun connect(timeoutMillis: Int) = Socket().apply {
        connect(InetSocketAddress("127.0.0.1", bridgePort), timeoutMillis)
        soTimeout = timeoutMillis
        getOutputStream().write("$token $browser\n".toByteArray())
    }

    companion object {
        private const val LIST_TIMEOUT_MILLIS = 1_500
        private const val HEAD_START_MILLIS = 150L
        private const val ANSWER_MILLIS = 2_000L
        private const val MAX_TABS = 12

        fun readHeaders(input: DataInputStream): List<String> {
            val lines = mutableListOf<String>()
            while (true) {
                val line = StringBuilder()
                while (true) {
                    val next = input.read()
                    if (next < 0) throw IOException("The browser closed the connection")
                    if (next == '\n'.code) break
                    if (next != '\r'.code) line.append(next.toChar())
                }
                if (line.isEmpty()) return lines
                lines += line.toString()
            }
        }
    }
}

/** One WebSocket to one browser tab. */
class DevToolsTab(devTools: DevTools, path: String) : Closeable {
    private val socket = devTools.connect(TIMEOUT_MILLIS)
    private val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
    private val random = SecureRandom()
    private var lastId = 0
    private var world = 0

    init {
        val key = Base64.encodeToString(ByteArray(16).also(random::nextBytes), Base64.NO_WRAP)
        socket.getOutputStream().write(
            ("GET $path HTTP/1.1\r\nHost: localhost\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
                "Sec-WebSocket-Key: $key\r\nSec-WebSocket-Version: 13\r\n\r\n").toByteArray(),
        )
        val status = DevTools.readHeaders(input).first()
        if (" 101 " !in "$status ") throw IOException("The browser refused: $status")
    }

    fun call(method: String, params: JSONObject = JSONObject()): JSONObject {
        val id = ++lastId
        sendFrame(TEXT, JSONObject().put("id", id).put("method", method).put("params", params).toString().toByteArray())
        while (true) {
            val message = JSONObject(readMessage())
            if (message.optInt("id") != id) continue
            message.optJSONObject("error")?.let { throw IOException(it.optString("message")) }
            return message.getJSONObject("result")
        }
    }

    /** Runs in a world of its own, where the page cannot see or change it. */
    fun evaluate(script: String): JSONObject {
        if (world == 0) world = createWorld()
        val params = JSONObject().put("expression", script).put("returnByValue", true)
        val reply = runCatching { call("Runtime.evaluate", params.put("contextId", world)) }.getOrElse {
            world = createWorld()
            call("Runtime.evaluate", params.put("contextId", world))
        }
        reply.optJSONObject("exceptionDetails")?.let { error("Page script failed: ${it.optJSONObject("exception")?.optString("description")}") }
        return reply.getJSONObject("result").getJSONObject("value")
    }

    fun isVisible() = evaluate("({ visible: document.visibilityState === 'visible' })").getBoolean("visible")

    private fun createWorld(): Int {
        val frame = call("Page.getFrameTree").getJSONObject("frameTree").getJSONObject("frame").getString("id")
        return call("Page.createIsolatedWorld", JSONObject().put("frameId", frame).put("worldName", "giko"))
            .getInt("executionContextId")
    }

    override fun close() = socket.close()

    private fun sendFrame(type: Int, body: ByteArray) {
        val mask = ByteArray(4).also(random::nextBytes)
        val head = java.io.ByteArrayOutputStream()
        head.write(0x80 or type)
        when {
            body.size < 126 -> head.write(0x80 or body.size)
            body.size < 65_536 -> head.write(byteArrayOf((0x80 or 126).toByte(), (body.size shr 8).toByte(), body.size.toByte()))
            else -> {
                head.write(0x80 or 127)
                head.write(ByteArray(8) { (body.size.toLong() shr (56 - 8 * it)).toByte() })
            }
        }
        head.write(mask)
        head.write(ByteArray(body.size) { (body[it].toInt() xor mask[it % 4].toInt()).toByte() })
        socket.getOutputStream().write(head.toByteArray())
    }

    private fun readMessage(): String {
        val message = java.io.ByteArrayOutputStream()
        while (true) {
            val first = input.readUnsignedByte()
            var size = (input.readUnsignedByte() and 0x7f).toLong()
            if (size == 126L) size = input.readUnsignedShort().toLong() else if (size == 127L) size = input.readLong()
            if (size > MAX_MESSAGE_BYTES) throw IOException("The page is too large to read")
            val body = ByteArray(size.toInt()).also(input::readFully)
            when (first and 0x0f) {
                CLOSE -> throw IOException("The tab was closed")
                PING -> sendFrame(PONG, body)
                PONG -> Unit
                else -> {
                    message.write(body)
                    if (first and 0x80 != 0) return message.toString("UTF-8")
                }
            }
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 4_000
        const val MAX_MESSAGE_BYTES = 8_000_000L
        const val TEXT = 1
        const val CLOSE = 8
        const val PING = 9
        const val PONG = 10
    }
}
