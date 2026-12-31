package com.sharmadhiraj.giko.ai

import org.json.JSONArray
import org.json.JSONObject

class ClaudeChat(settings: AiSettings, private val instructions: String, tools: List<Tool>, http: AiHttp) : Chat(settings, http) {
    private val toolList = JSONArray(
        tools.map { JSONObject().put("name", it.name).put("description", it.description).put("input_schema", it.input) },
    )

    override fun addRequest(text: String) = addUserMessage(JSONArray().put(textBlock(text)))

    override fun addResults(results: List<ToolResult>) = addUserMessage(JSONArray(results.map(::resultBlock)))

    override fun send(): Reply {
        val request = JSONObject().put("model", settings.model).put("max_tokens", MAX_TOKENS).put("system", instructions)
            .put("tools", toolList).put("messages", messages).put("cache_control", JSONObject().put("type", "ephemeral"))
        val answer = http.post("/messages", request)
        when (answer.optString("stop_reason")) {
            "refusal" -> throw AiException("Claude declined to continue with this task.")
            "max_tokens", "model_context_window_exceeded" -> throw AiException("The task got too long for this model.")
        }
        val content = answer.getJSONArray("content")
        if (content.length() > 0) messages.put(JSONObject().put("role", "assistant").put("content", content))
        val blocks = (0 until content.length()).map(content::getJSONObject)
        return Reply(
            text = blocks.filter { it.getString("type") == "text" }.joinToString("\n") { it.getString("text") }.trim(),
            calls = blocks.filter { it.getString("type") == "tool_use" }
                .map { ToolCall(it.getString("id"), it.getString("name"), it.optJSONObject("input")) },
        )
    }

    private fun addUserMessage(content: JSONArray) {
        messages.put(JSONObject().put("role", "user").put("content", content))
    }

    private fun resultBlock(result: ToolResult): JSONObject {
        val content = JSONArray().put(textBlock(result.text))
        result.picture?.let {
            val source = JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", it.base64())
            content.put(JSONObject().put("type", "image").put("source", source))
        }
        return JSONObject().put("type", "tool_result").put("tool_use_id", result.callId).put("content", content).put("is_error", result.failed)
    }

    private fun textBlock(text: String) = JSONObject().put("type", "text").put("text", text)

    private companion object {
        const val MAX_TOKENS = 16_000
    }
}
