package com.sharmadhiraj.giko.ai

import org.json.JSONArray
import org.json.JSONObject

/** The chat completions format, which nearly every other provider and local server understands too. */
class OpenAiChat(settings: AiSettings, instructions: String, tools: List<Tool>, http: AiHttp) : Chat(settings, http) {
    private var canSeePictures = true
    private val toolList = JSONArray(
        tools.map {
            val function = JSONObject().put("name", it.name).put("description", it.description).put("parameters", it.input)
            JSONObject().put("type", "function").put("function", function)
        },
    )

    init {
        addMessage("system", instructions)
    }

    override fun addRequest(text: String) = addMessage("user", text)

    override fun addResults(results: List<ToolResult>) {
        for (result in results) {
            val text = if (result.failed) "Failed: ${result.text}" else result.text
            messages.put(JSONObject().put("role", "tool").put("tool_call_id", result.callId).put("content", text))
        }
        results.mapNotNull { it.picture }.forEach(::addPicture)
    }

    override fun send(): Reply {
        val answer = try {
            request()
        } catch (error: AiException) {
            if (error.status !in PICTURE_ERRORS || !removePictures()) throw error
            request()
        }
        val choice = answer.optJSONArray("choices")?.optJSONObject(0) ?: throw AiException("The AI sent an empty answer")
        val message = choice.getJSONObject("message")
        if (choice.optString("finish_reason") == "length") throw AiException("The task got too long for this model.")
        val calls = message.optJSONArray("tool_calls") ?: JSONArray()
        val text = if (message.isNull("content")) "" else message.optString("content").trim()
        if (text.isNotEmpty() || calls.length() > 0) messages.put(message)
        return Reply(
            text = text,
            calls = (0 until calls.length()).map { calls.getJSONObject(it).toCall() },
        )
    }

    private fun request() =
        http.post("/chat/completions", JSONObject().put("model", settings.model).put("messages", messages).put("tools", toolList))

    private fun JSONObject.toCall(): ToolCall {
        val function = getJSONObject("function")
        val input = function.opt("arguments").let { raw ->
            raw as? JSONObject ?: runCatching { JSONObject(raw?.toString().orEmpty().ifBlank { "{}" }) }.getOrNull()
        }
        return ToolCall(getString("id"), function.getString("name"), input)
    }

    private fun addMessage(role: String, content: Any) {
        messages.put(JSONObject().put("role", role).put("content", content))
    }

    private fun addPicture(picture: ByteArray) {
        if (!canSeePictures) return addMessage("user", NO_PICTURES)
        val url = JSONObject().put("url", "data:image/jpeg;base64,${picture.base64()}")
        addMessage(
            "user",
            JSONArray().put(JSONObject().put("type", "text").put("text", "The picture you asked for:"))
                .put(JSONObject().put("type", "image_url").put("image_url", url)),
        )
    }

    /** Some models only read text and refuse a conversation that has a picture in it. */
    private fun removePictures(): Boolean {
        canSeePictures = false
        val withPictures = (0 until messages.length()).map(messages::getJSONObject)
            .filter { it.getString("role") == "user" && it.opt("content") is JSONArray }
        withPictures.forEach { it.put("content", NO_PICTURES) }
        return withPictures.isNotEmpty()
    }

    private companion object {
        const val NO_PICTURES = "This model cannot see pictures. Go on with the text of the screen."
        val PICTURE_ERRORS = setOf(400, 404, 415, 422)
    }
}
