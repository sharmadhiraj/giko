package com.sharmadhiraj.giko.ai

import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

class Tool(val name: String, val description: String, val input: JSONObject)

/** [input] is null when the AI sent something that is not valid JSON. */
class ToolCall(val id: String, val name: String, val input: JSONObject?)

class ToolResult(val callId: String, val text: String, val picture: ByteArray? = null, val failed: Boolean = false)

class Reply(val text: String, val calls: List<ToolCall>)

/** One conversation. History is only ever added to: that keeps it cheap (cached) and valid for models that check it. */
abstract class Chat(protected val settings: AiSettings, protected val http: AiHttp) {
    protected val messages = JSONArray()

    abstract fun addRequest(text: String)

    abstract fun addResults(results: List<ToolResult>)

    abstract fun send(): Reply

    fun cancel() = http.cancel()

    fun onTrouble(tell: (String) -> Unit) {
        http.onTrouble = tell
    }

    protected fun ByteArray.base64(): String = Base64.getEncoder().encodeToString(this)

    companion object {
        fun start(settings: AiSettings, instructions: String, tools: List<Tool>, http: AiHttp = AiHttp(settings)): Chat =
            if (settings.provider == Provider.CLAUDE) ClaudeChat(settings, instructions, tools, http)
            else OpenAiChat(settings, instructions, tools, http)
    }
}
