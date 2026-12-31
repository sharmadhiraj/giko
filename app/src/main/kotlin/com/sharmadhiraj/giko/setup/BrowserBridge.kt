package com.sharmadhiraj.giko.setup

import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/** Lets the helper, and nobody else, reach a browser's debugging channel through the app's adb connection. */
class BrowserBridge(private val adb: AdbLink, val token: String) : Closeable {
    private val server = ServerSocket(0, 20, InetAddress.getByName("127.0.0.1"))
    val port: Int get() = server.localPort

    init {
        thread(isDaemon = true, name = "browser-bridge") {
            while (!server.isClosed) {
                val caller = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { runCatching { serve(caller) }.onFailure { caller.close() } }
            }
        }
    }

    override fun close() = server.close()

    private fun serve(caller: Socket) {
        caller.soTimeout = HELLO_TIMEOUT_MILLIS
        val (askedToken, browser) = caller.getInputStream().readLine().split(' ', limit = 2)
        require(askedToken == token && browser.matches(BROWSER_CHANNEL)) { "Unknown caller" }
        caller.soTimeout = 0
        val channel = adb.openStream("localabstract:$browser")
        thread(isDaemon = true) {
            runCatching { copy(channel.openInputStream(), caller.getOutputStream()) }
            caller.close()
        }
        runCatching { copy(caller.getInputStream(), channel.openOutputStream()) }
        channel.close()
    }

    private fun copy(from: InputStream, to: OutputStream) {
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            val size = from.read(buffer)
            if (size < 0) return
            to.write(buffer, 0, size)
            to.flush()
        }
    }

    private fun InputStream.readLine(): String {
        val line = StringBuilder()
        while (line.length < MAX_HELLO) {
            val next = read()
            if (next < 0 || next == '\n'.code) break
            line.append(next.toChar())
        }
        return line.toString()
    }

    private companion object {
        const val HELLO_TIMEOUT_MILLIS = 3_000
        const val MAX_HELLO = 200
        const val BUFFER_BYTES = 32_768
        val BROWSER_CHANNEL = Regex("[A-Za-z_]+_devtools_remote")
    }
}
