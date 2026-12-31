package app.gamenative.ai

import android.os.Build
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

object CustomAiClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun defaultSystemPrompt(): String =
        "You are a concise, practical assistant helping troubleshoot Windows PC games running on Android " +
            "via GameNative (Wine/Proton, DXVK, VKD3D, Box64/FEX, Turnip/Vulkan drivers). " +
            "Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT}). " +
            "Reply in the same language as the user."

    suspend fun sendPrompt(
        provider: CustomAiProvider,
        apiKey: String,
        model: String,
        userPrompt: String,
        systemPrompt: String = defaultSystemPrompt(),
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        val trimmedModel = model.trim().ifEmpty { provider.defaultModel }
        val trimmedPrompt = userPrompt.trim()

        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("API key is empty"))
        }
        if (trimmedPrompt.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Prompt is empty"))
        }

        try {
            val request = when (provider) {
                CustomAiProvider.GEMINI -> buildGeminiRequest(provider, trimmedKey, trimmedModel, trimmedPrompt, systemPrompt)
                CustomAiProvider.OPENAI,
                CustomAiProvider.DEEPSEEK,
                -> buildOpenAiCompatibleRequest(provider, trimmedKey, trimmedModel, trimmedPrompt, systemPrompt)
                CustomAiProvider.ANTHROPIC -> buildAnthropicRequest(provider, trimmedKey, trimmedModel, trimmedPrompt, systemPrompt)
            }

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorMsg = extractErrorMessage(body) ?: "HTTP ${response.code} ${response.message}"
                    return@withContext Result.failure(IOException(errorMsg))
                }
                val text = when (provider) {
                    CustomAiProvider.GEMINI -> parseGeminiResponse(body)
                    CustomAiProvider.OPENAI,
                    CustomAiProvider.DEEPSEEK,
                    -> parseOpenAiCompatibleResponse(body)
                    CustomAiProvider.ANTHROPIC -> parseAnthropicResponse(body)
                }
                if (text.isNullOrBlank()) {
                    Result.failure(IOException("Empty response from ${provider.displayName}"))
                } else {
                    Result.success(text.trim())
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildGeminiRequest(
        provider: CustomAiProvider,
        apiKey: String,
        model: String,
        userPrompt: String,
        systemPrompt: String,
    ): Request {
        val url = "${provider.baseUrl}/v1beta/models/$model:generateContent?key=$apiKey"
        val payload = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))),
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", userPrompt))),
                ),
            )
        }
        return Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
    }

    private fun buildOpenAiCompatibleRequest(
        provider: CustomAiProvider,
        apiKey: String,
        model: String,
        userPrompt: String,
        systemPrompt: String,
    ): Request {
        val url = "${provider.baseUrl}/chat/completions"
        val payload = JSONObject().apply {
            put("model", model)
            put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                    .put(JSONObject().put("role", "user").put("content", userPrompt)),
            )
        }
        return Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
    }

    private fun buildAnthropicRequest(
        provider: CustomAiProvider,
        apiKey: String,
        model: String,
        userPrompt: String,
        systemPrompt: String,
    ): Request {
        val url = "${provider.baseUrl}/messages"
        val payload = JSONObject().apply {
            put("model", model)
            put("max_tokens", 1024)
            put("system", systemPrompt)
            put(
                "messages",
                JSONArray().put(
                    JSONObject().put("role", "user").put("content", userPrompt),
                ),
            )
        }
        return Request.Builder()
            .url(url)
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
    }

    internal fun parseGeminiResponse(body: String): String? = runCatching {
        val root = JSONObject(body)
        val candidates = root.optJSONArray("candidates") ?: return@runCatching null
        val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return@runCatching null
        buildString {
            for (i in 0 until parts.length()) {
                val text = parts.optJSONObject(i)?.optString("text").orEmpty()
                if (text.isNotEmpty()) {
                    if (isNotEmpty()) append('\n')
                    append(text)
                }
            }
        }.ifBlank { null }
    }.getOrNull()

    internal fun parseOpenAiCompatibleResponse(body: String): String? = runCatching {
        val root = JSONObject(body)
        val choices = root.optJSONArray("choices") ?: return@runCatching null
        choices.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.ifBlank { null }
    }.getOrNull()

    internal fun parseAnthropicResponse(body: String): String? = runCatching {
        val root = JSONObject(body)
        val content = root.optJSONArray("content") ?: return@runCatching null
        buildString {
            for (i in 0 until content.length()) {
                val block = content.optJSONObject(i) ?: continue
                if (block.optString("type") == "text") {
                    val text = block.optString("text")
                    if (text.isNotEmpty()) {
                        if (isNotEmpty()) append('\n')
                        append(text)
                    }
                }
            }
        }.ifBlank { null }
    }.getOrNull()

    internal fun extractErrorMessage(body: String): String? = runCatching {
        val root = JSONObject(body)
        when (val err = root.opt("error")) {
            is JSONObject -> err.optString("message").ifBlank { null }
            is String -> err.ifBlank { null }
            else -> root.optString("message").ifBlank { null }
        }
    }.getOrNull()
}
