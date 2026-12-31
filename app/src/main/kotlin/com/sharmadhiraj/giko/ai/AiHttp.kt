package com.sharmadhiraj.giko.ai

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The message is written for the person. */
class AiException(message: String, val status: Int = 0, val canRetry: Boolean = false, val retryAfterMillis: Long = 0) : Exception(message)

open class AiHttp(private val settings: AiSettings, private val retryWaitMillis: Long = 2_000) {
    /** Called with a short text when an answer takes a second try. */
    var onTrouble: (String) -> Unit = {}
    private val name = settings.name.replaceFirstChar(Char::uppercase)

    @Volatile
    private var active: HttpURLConnection? = null

    @Volatile
    private var isCancelled = false

    open fun get(path: String) = send(path, null)

    open fun post(path: String, body: JSONObject) = send(path, body)

    fun cancel() {
        isCancelled = true
        active?.disconnect()
    }

    private fun send(path: String, body: JSONObject?): JSONObject {
        if (!settings.isSafeUrl) throw AiException("The address must start with https://. Plain http is only for a computer on your own network.")
        var waitMillis = retryWaitMillis
        for (attempt in 1..TRIES) {
            try {
                return once(path, body)
            } catch (error: AiException) {
                if (!error.canRetry || attempt == TRIES || error.retryAfterMillis > MAX_WAIT_MILLIS) throw error
                waitMillis = maxOf(error.retryAfterMillis, retryWaitMillis * attempt)
                onTrouble("$name is busy, trying again")
            } catch (error: IOException) {
                if (isCancelled) break
                if (attempt == TRIES) throw AiException("$name does not answer. Check the internet connection, or choose another model.")
                onTrouble("$name is slow, trying again")
            }
            Thread.sleep(waitMillis)
            if (isCancelled) break
        }
        throw AiException("Stopped.")
    }

    private fun once(path: String, body: JSONObject?): JSONObject {
        val connection = URL(settings.url + path).openConnection() as HttpURLConnection
        active = connection
        if (isCancelled) throw AiException("Stopped.")
        try {
            connection.connectTimeout = CONNECT_MILLIS
            connection.readTimeout = READ_MILLIS
            connection.instanceFollowRedirects = false
            headers().forEach(connection::setRequestProperty)
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val status = connection.responseCode
            val text = (if (status < 400) connection.inputStream else connection.errorStream)?.use { it.readBytes().decodeToString() }.orEmpty()
            if (status !in 200..299) throw failure(status, text, connection.getHeaderField("Retry-After")?.toDoubleOrNull())
            return runCatching { JSONObject(text) }.getOrNull() ?: throw AiException("$name sent an answer that is not JSON. Check the address.", 400)
        } finally {
            // Not disconnected, so the next request needs no new secure connection.
            active = null
        }
    }

    private fun headers() = buildMap {
        put("Content-Type", "application/json")
        if (settings.provider == Provider.CLAUDE) {
            put("x-api-key", settings.key)
            put("anthropic-version", "2023-06-01")
        } else if (settings.key.isNotEmpty()) {
            put("Authorization", "Bearer ${settings.key}")
        }
    }

    /** Google wraps its errors in a list, the others do not. */
    private fun failure(status: Int, text: String, retryAfterSeconds: Double?): AiException {
        val json = runCatching { JSONObject(text) }.getOrElse { runCatching { JSONArray(text).getJSONObject(0) }.getOrNull() }
        val detail = json?.optJSONObject("error")?.optString("message").orEmpty().lineSequence().firstOrNull().orEmpty().take(200)
        val isUsedUp = DAILY_LIMIT.containsMatchIn(text)
        val reason = when {
            status == 401 || status == 403 -> "The key was not accepted. $detail"
            status == 402 -> "The account has no credit left."
            status == 404 -> "The model or address was not found. $detail"
            isUsedUp -> "The limit of your plan for ${settings.model} is used up for now. Choose another model, or try again later."
            status == 429 -> "$name gets too many requests right now. Try again in a minute."
            status >= 500 -> "$name is overloaded right now. Try again later, or choose another model."
            else -> "$name answered with error $status. $detail"
        }
        val waitMillis = ((RETRY_AFTER.find(text)?.groupValues?.get(1)?.toDouble() ?: retryAfterSeconds ?: 0.0) * 1_000).toLong()
        return AiException(reason.trim(), status, canRetry = status >= 500 || status == 429 && !isUsedUp, retryAfterMillis = waitMillis)
    }

    private companion object {
        const val TRIES = 3
        const val CONNECT_MILLIS = 15_000
        const val READ_MILLIS = 60_000
        const val MAX_WAIT_MILLIS = 40_000L
        val DAILY_LIMIT = Regex("PerDay|insufficient_quota|\\blimit: 0\\b")
        val RETRY_AFTER = Regex("\"retryDelay\":\\s*\"([\\d.]+)s\"")
    }
}

private val NOT_FOR_CHAT = Regex(
    "embed|tts|audio|image|imagen|banana|live|transcri|whisper|realtime|moderation|dall-e|sora|veo|lyria|genie|robotics|translate|deep-research|aqa|rerank",
    RegexOption.IGNORE_CASE,
)

/** The models this key can use, newest names first, without those that only do speech, pictures and the like. */
fun listModels(settings: AiSettings): List<String> {
    val path = if (settings.provider == Provider.CLAUDE) "/models?limit=100" else "/models"
    val models = AiHttp(settings).get(path).optJSONArray("data") ?: throw AiException("This address does not list its models")
    val names = (0 until models.length()).map { models.getJSONObject(it).getString("id").removePrefix("models/") }
        .filterNot(NOT_FOR_CHAT::containsMatchIn)
    return if (settings.provider == Provider.CLAUDE) names else names.sortedDescending()
}
