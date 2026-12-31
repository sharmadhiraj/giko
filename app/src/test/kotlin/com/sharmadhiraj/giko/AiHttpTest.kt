package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.ai.AiException
import com.sharmadhiraj.giko.ai.AiHttp
import com.sharmadhiraj.giko.ai.AiSettings
import com.sharmadhiraj.giko.ai.Provider
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AiHttpTest {
    /** Gives one answer for each connection, in order. */
    private fun http(vararg answers: String): AiHttp {
        val server = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            for (answer in answers) server.accept().use { client ->
                val request = client.getInputStream().bufferedReader()
                while (!request.readLine().isNullOrEmpty()) Unit
                client.getOutputStream().write(answer.toByteArray())
            }
        }
        return AiHttp(AiSettings(Provider.OTHER, baseUrl = "http://127.0.0.1:${server.localPort}", model = "m"), retryWaitMillis = 1)
    }

    private fun answer(status: String, body: String, header: String = "") =
        "HTTP/1.1 $status\r\nContent-Length: ${body.length}\r\nConnection: close\r\n$header\r\n$body"

    @Test
    fun `waits as long as the server asks and tries again`() {
        val http = http(answer("429 Too Many", "{}", "Retry-After: 0.3\r\n"), answer("200 OK", """{"fine":true}"""))
        val start = System.nanoTime()
        assertTrue(http.get("/models").getBoolean("fine"))
        assertTrue(System.nanoTime() - start >= 300_000_000)
    }

    @Test
    fun `does not try again when a model is not part of the plan`() {
        val used = """[{"error":{"message":"Quota exceeded for free_tier_requests, limit: 0, model: big"}}]"""
        val error = assertThrows(AiException::class.java) { http(answer("429 Too Many", used)).get("/models") }
        assertTrue(error.message, "Choose another model" in error.message.orEmpty())
    }

    @Test
    fun `says what is wrong with the key`() {
        val error = assertThrows(AiException::class.java) { http(answer("401 No", """{"error":{"message":"bad key"}}""")).get("/models") }
        assertEquals("The key was not accepted. bad key", error.message)
    }
}
