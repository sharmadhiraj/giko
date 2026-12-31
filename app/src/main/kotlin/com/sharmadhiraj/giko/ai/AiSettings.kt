package com.sharmadhiraj.giko.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** [cost] is checked against the provider's own pages. No amounts of requests in it, because those change often. */
enum class Provider(val title: String, val baseUrl: String, val keyPage: String, val cost: String) {
    GEMINI(
        "Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "https://aistudio.google.com/apikey",
        "Free to start, no card needed. Free use has limits per minute and per day, and Google may use what is sent to improve its products. " +
            "For private things, turn on billing there.",
    ),
    OPENROUTER(
        "OpenRouter", "https://openrouter.ai/api/v1", "https://openrouter.ai/keys",
        "One key for many AIs. Models ending in \":free\" cost nothing, up to a daily limit. The others are paid by use.",
    ),
    OPENAI(
        "OpenAI", "https://api.openai.com/v1", "https://platform.openai.com/api-keys",
        "Paid by use, with credit you buy first. A ChatGPT plan is separate, but some include API credit to claim.",
    ),
    CLAUDE(
        "Claude", "https://api.anthropic.com/v1", "https://platform.claude.com/settings/keys",
        "Paid by use, with credit you buy first. The Max, Ultra and Team plans include monthly API credit to claim.",
    ),
    OTHER("Other", "", "", "Free with a server of your own, such as Ollama on a computer at home. It often needs no key."),
}

data class AiSettings(val provider: Provider, val baseUrl: String = "", val key: String = "", val model: String = "") {
    /** For the middle of a sentence. */
    val name: String get() = if (provider == Provider.OTHER) "the AI" else provider.title
    val url: String get() = baseUrl.trim().trimEnd('/').ifEmpty { provider.baseUrl }
    val isComplete: Boolean get() = url.isNotEmpty() && model.isNotEmpty() && (key.isNotEmpty() || provider == Provider.OTHER)

    /** A key must never travel unencrypted, except to a computer at home. */
    val isSafeUrl: Boolean
        get() = url.startsWith("https://") || HOME_ADDRESS.matches(url)
}

private val HOME_ADDRESS = Regex(
    "http://(localhost|[\\w-]+\\.local|127(\\.\\d+){3}|10(\\.\\d+){3}|192\\.168(\\.\\d+){2}|172\\.(1[6-9]|2\\d|3[01])(\\.\\d+){2})(:\\d+)?(/.*)?",
)

/** Keeps the settings on the phone, with the key encrypted by the phone's own key store. */
class AiSettingsStore(context: Context) {
    private val store = context.getSharedPreferences("ai", Context.MODE_PRIVATE)

    /** The person's own choice, or the default until they make one. */
    fun load(): AiSettings = Provider.entries.find { it.name == store.getString("provider", "") }?.let(::load) ?: DEFAULT_AI

    /** Each provider keeps its own key and model, so switching back needs no typing. */
    fun load(provider: Provider): AiSettings {
        val key = store.getString("key_${provider.name}", null)
            ?: return if (provider == DEFAULT_AI.provider) DEFAULT_AI else AiSettings(provider)
        return AiSettings(
            provider = provider,
            baseUrl = store.getString("url_${provider.name}", "").orEmpty(),
            key = runCatching { decrypt(key) }.getOrDefault(""),
            model = store.getString("model_${provider.name}", "").orEmpty(),
        )
    }

    fun save(settings: AiSettings) = store.edit {
        putString("provider", settings.provider.name)
        putString("url_${settings.provider.name}", settings.baseUrl.trim())
        putString("key_${settings.provider.name}", encrypt(settings.key.trim()))
        putString("model_${settings.provider.name}", settings.model)
    }

    private fun encrypt(text: String): String {
        val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.ENCRYPT_MODE, secret()) }
        return Base64.encodeToString(cipher.iv + cipher.doFinal(text.toByteArray()), Base64.NO_WRAP)
    }

    private fun decrypt(text: String): String {
        val bytes = Base64.decode(text, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
        return cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
    }

    private fun secret(): SecretKey {
        val keys = KeyStore.getInstance(KEY_STORE).apply { load(null) }
        (keys.getKey(KEY_NAME, null) as? SecretKey)?.let { return it }
        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        val spec = KeyGenParameterSpec.Builder(KEY_NAME, purposes).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEY_STORE).apply { init(spec) }.generateKey()
    }

    private companion object {
        const val KEY_STORE = "AndroidKeyStore"
        const val KEY_NAME = "ai_key"
        const val CIPHER = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
