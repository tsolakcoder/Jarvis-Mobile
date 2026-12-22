package com.jarvis.mobile.core.ai

import com.jarvis.mobile.core.model.ChatSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class ToolCallSpec(
    val name: String,
    val args: Map<String, String> = emptyMap()
)

data class GeminiResponse(
    val text: String,
    val sources: List<ChatSource> = emptyList(),
    val suggestedToolName: String? = null,
    val suggestedToolInput: Map<String, String> = emptyMap(),
    val toolCalls: List<ToolCallSpec> = emptyList()
) {
    val allToolCalls: List<ToolCallSpec>
        get() = if (toolCalls.isNotEmpty()) toolCalls
        else if (suggestedToolName != null) listOf(ToolCallSpec(suggestedToolName, suggestedToolInput))
        else emptyList()
}

/**
 * Calls your secure backend proxy (/api/gemini/chat) instead of embedding GEMINI_API_KEY in the APK.
 */
class GeminiClient(
    private val httpClient: OkHttpClient,
    private val baseUrlProvider: () -> String
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    val isConfigured: Boolean
        get() = baseUrlProvider().isNotBlank()

    suspend fun chat(
        prompt: String,
        model: String,
        language: String,
        responseLength: String,
        memoryContext: List<String>
    ): Result<GeminiResponse> = withContext(Dispatchers.IO) {
        val baseUrl = baseUrlProvider().trimEnd('/')
        if (baseUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Backend proxy URL not configured. Set JARVIS_BACKEND_URL in Settings or local.properties.")
            )
        }
        runCatching {
            val payload = buildJsonObject {
                put("message", prompt)
                put("model", model)
                put("language", language)
                put("responseLength", responseLength)
                put("memory", buildJsonArray { memoryContext.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
                put("allowedTools", buildJsonArray { ToolRegistry.coreTools.forEach { add(kotlinx.serialization.json.JsonPrimitive(it.name)) } })
            }.toString()

            val request = Request.Builder()
                .url("$baseUrl/api/gemini/chat")
                .post(payload.toRequestBody(mediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Gemini proxy returned HTTP ${response.code}.")
                }
                val root = json.parseToJsonElement(raw).jsonObject
                val text = root["text"]?.jsonPrimitive?.content ?: "No response text returned."
                val sources = root["sources"]?.jsonArray.orEmpty().mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val url = obj["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val title = obj["title"]?.jsonPrimitive?.content ?: url
                    ChatSource(url, title)
                }
                val parsedCalls = mutableListOf<ToolCallSpec>()
                root["toolCalls"]?.jsonArray?.forEach { elem ->
                    val obj = elem.jsonObject
                    val n = obj["name"]?.jsonPrimitive?.content ?: return@forEach
                    val a = obj["args"]?.jsonObject?.entries?.associate {
                        it.key to it.value.jsonPrimitive.content
                    }.orEmpty()
                    parsedCalls.add(ToolCallSpec(n, a))
                }
                val toolObj = root["toolCall"]?.jsonObject
                val toolName = toolObj?.get("name")?.jsonPrimitive?.content
                val toolArgs = toolObj?.get("args")?.jsonObject?.entries?.associate {
                    it.key to it.value.jsonPrimitive.content
                }.orEmpty()
                GeminiResponse(text, sources, toolName, toolArgs, parsedCalls)
            }
        }
    }
}
