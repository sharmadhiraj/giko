package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.agent.instructions
import com.sharmadhiraj.giko.agent.TOOLS
import com.sharmadhiraj.giko.ai.AiException
import com.sharmadhiraj.giko.ai.AiHttp
import com.sharmadhiraj.giko.ai.AiSettings
import com.sharmadhiraj.giko.ai.Chat
import com.sharmadhiraj.giko.ai.Provider
import com.sharmadhiraj.giko.ai.ToolResult
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatTest {
    private class FakeHttp(settings: AiSettings, private val answers: ArrayDeque<() -> String>) : AiHttp(settings) {
        val sent = mutableListOf<JSONObject>()

        override fun post(path: String, body: JSONObject): JSONObject {
            sent += JSONObject(body.toString()).put("path", path)
            return JSONObject(answers.removeFirst()())
        }
    }

    private fun chat(provider: Provider, vararg answers: () -> String): Pair<Chat, FakeHttp> {
        val settings = AiSettings(provider, key = "k", model = "m")
        val http = FakeHttp(settings, ArrayDeque(answers.toList()))
        return Chat.start(settings, instructions(isOnScreen = false, isSpoken = false), TOOLS, http) to http
    }

    private val picture = byteArrayOf(1, 2, 3)

    @Test
    fun `claude format`() {
        val thinkingAndTap = """{"stop_reason":"tool_use","content":[{"type":"thinking","thinking":"","signature":"s1"},{"type":"text","text":"Ok"},
            {"type":"tool_use","id":"a","name":"tap","input":{"id":4}},{"type":"tool_use","id":"b","name":"look","input":{}}]}"""
        val (chat, http) = chat(Provider.CLAUDE, { thinkingAndTap }, { """{"stop_reason":"end_turn","content":[{"type":"text","text":"Done"}]}""" })
        chat.addRequest("Do it")
        val reply = chat.send()
        assertEquals(listOf("tap", "look"), reply.calls.map { it.name })
        assertEquals(4, reply.calls[0].input!!.getInt("id"))
        chat.addResults(listOf(ToolResult("a", "gone", failed = true), ToolResult("b", "picture", picture)))
        assertEquals("Done", chat.send().text)

        val request = http.sent[1]
        assertEquals("/messages", request.getString("path"))
        assertEquals("m", request.getString("model"))
        assertEquals(TOOLS.size, request.getJSONArray("tools").length())
        val messages = request.getJSONArray("messages")
        assertEquals("s1", messages.getJSONObject(1).getJSONArray("content").getJSONObject(0).getString("signature"))
        val results = messages.getJSONObject(2).getJSONArray("content")
        assertTrue(results.getJSONObject(0).getBoolean("is_error"))
        assertEquals("AQID", results.getJSONObject(1).getJSONArray("content").getJSONObject(1).getJSONObject("source").getString("data"))
        assertEquals("history only grows", http.sent[0].getJSONArray("messages").getJSONObject(0).toString(), messages.getJSONObject(0).toString())
    }

    @Test
    fun `claude refusal and cut answers end the task`() {
        for (reason in listOf("refusal", "max_tokens")) {
            val (chat, _) = chat(Provider.CLAUDE, { """{"stop_reason":"$reason","content":[]}""" })
            chat.addRequest("Do it")
            assertThrows(AiException::class.java) { chat.send() }
        }
    }

    private fun openAiCall(id: String, name: String, input: String) =
        """{"choices":[{"finish_reason":"tool_calls","message":{"role":"assistant","content":null,"extra":"keep",
            "tool_calls":[{"id":"$id","type":"function","function":{"name":"$name","arguments":${JSONObject.quote(input)}}}]}}]}"""

    @Test
    fun `openai format`() {
        val (chat, http) = chat(Provider.GEMINI, { openAiCall("a", "tap", """{"id":4}""") }, { openAiCall("b", "tap", "{broken") })
        chat.addRequest("Do it")
        val reply = chat.send()
        assertEquals("", reply.text)
        assertEquals(4, reply.calls.single().input!!.getInt("id"))
        chat.addResults(listOf(ToolResult("a", "ok")))
        assertNull("broken input is reported, not run", chat.send().calls.single().input)

        val messages = http.sent[1].getJSONArray("messages")
        assertEquals("/chat/completions", http.sent[1].getString("path"))
        assertEquals("system", messages.getJSONObject(0).getString("role"))
        assertEquals("fields we do not know are sent back", "keep", messages.getJSONObject(2).getString("extra"))
        assertEquals("a", messages.getJSONObject(3).getString("tool_call_id"))
    }

    @Test
    fun `goes on without pictures when the model cannot see`() {
        val (chat, http) = chat(
            Provider.OTHER, { openAiCall("a", "look", "{}") }, { throw AiException("no image support", 400) }, { openAiCall("b", "look", "{}") },
        )
        chat.addRequest("Do it")
        chat.send()
        chat.addResults(listOf(ToolResult("a", "picture", picture)))
        assertEquals("b", chat.send().calls.single().id)
        assertTrue("image_url" in http.sent[1].toString())
        assertFalse("image_url" in http.sent[2].toString())
    }

    @Test
    fun `an empty answer leaves no empty message behind`() {
        val nothing = """{"choices":[{"message":{"role":"assistant","content":null},"finish_reason":"stop"}]}"""
        val (chat, http) = chat(Provider.OTHER, { nothing }, { openAiCall("a", "look", "{}") })
        chat.addRequest("Do it")
        assertEquals("", chat.send().text)
        chat.addRequest("Go on")
        chat.send()
        assertFalse("assistant" in http.sent[1].getJSONArray("messages").toString())
    }

    @Test
    fun `plain http is only allowed at home`() {
        fun isSafe(url: String) = AiSettings(Provider.OTHER, baseUrl = url).isSafeUrl
        for (url in listOf("https://api.example.com/v1", "http://192.168.1.10:11434/v1", "http://localhost:8099", "http://10.0.0.2/v1", "http://172.20.0.1", "http://my-mac.local:11434/v1")) {
            assertTrue(url, isSafe(url))
        }
        for (url in listOf("http://api.example.com/v1", "http://10.evil.com@evil.com/", "http://10.evil.com/v1", "http://localhost.evil.com", "http://172.40.0.1/v1", "ftp://192.168.1.10")) assertFalse(url, isSafe(url))
    }
}
