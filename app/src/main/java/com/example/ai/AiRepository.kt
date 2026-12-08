package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.data.ActiveAiConfig
import com.example.data.ActiveAiConfigProvider
import com.example.data.ApiKeyStorage
import com.example.data.InMemoryAiConfigProvider
import com.example.data.InMemoryApiKeyStorage
import com.example.domain.AiProvider
import com.example.domain.CategoryCatalog
import com.example.domain.CategorySuggester
import com.example.domain.CurrencyCatalog
import com.example.domain.LedgerQuerySpec
import com.example.domain.LedgerTime
import com.example.domain.LocalQueryParser
import com.example.domain.LocalSentenceParser
import com.example.domain.MalaysiaTime
import com.example.domain.MoneyFormatter
import com.example.domain.ParsedSentenceItem
import com.example.domain.ReceiptParseResult
import com.example.domain.TransactionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "AiRepository"
val PRIMARY_GEMINI_MODEL = AiProvider.GEMINI.defaultModel
const val FALLBACK_GEMINI_MODEL = "gemini-3.5-flash-lite"
private const val ANTHROPIC_VERSION = "2026-10-21"
private const val PRIMARY_TIMEOUT_MS = 30_000L
private const val FALLBACK_TIMEOUT_MS = 45_000L

class MissingApiKeyException(
    val provider: AiProvider = AiProvider.GEMINI
) : IllegalStateException("${provider.shortName} API Key is not configured")

class VisionNotSupportedException(
    val provider: AiProvider,
    val model: String
) : IllegalStateException("${provider.shortName} ($model) does not support image recognition")

enum class GeminiErrorCategory {
    INVALID_KEY,
    QUOTA_EXCEEDED,
    INVALID_ENDPOINT,
    INVALID_RESPONSE,
    MODEL_NOT_FOUND,
    NETWORK,
    SERVER
}

class GeminiApiException(
    val category: GeminiErrorCategory,
    val httpStatus: Int? = null,
    message: String
) : IllegalStateException(message)

sealed interface ConnectionTestOutcome {
    data class Success(
        val provider: AiProvider,
        val modelName: String,
        val latencyMs: Long
    ) : ConnectionTestOutcome

    data class Failure(
        val provider: AiProvider,
        val category: GeminiErrorCategory,
        val httpStatus: Int? = null,
        val detail: String = ""
    ) : ConnectionTestOutcome
}

data class SentenceAiResult(
    val items: List<ParsedSentenceItem>,
    val usedOfflineFallback: Boolean,
    val missingApiKey: Boolean = false,
    val activeProvider: AiProvider = AiProvider.GEMINI,
    val notice: String? = null
)

data class QueryAiResult(
    val spec: LedgerQuerySpec,
    val usedOfflineFallback: Boolean,
    val missingApiKey: Boolean = false,
    val activeProvider: AiProvider = AiProvider.GEMINI
)

data class GeminiHttpResponse(
    val statusCode: Int,
    val body: String
)

interface ProviderHttpTransport {
    suspend fun getJson(url: String, headers: Map<String, String>): GeminiHttpResponse


    suspend fun postJson(
        url: String,
        headers: Map<String, String>,
        requestJson: String
    ): GeminiHttpResponse
}

class OkHttpProviderTransport(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) : ProviderHttpTransport {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun getJson(url: String, headers: Map<String, String>): GeminiHttpResponse =
        execute(Request.Builder().url(url), headers)

    override suspend fun postJson(
        url: String,
        headers: Map<String, String>,
        requestJson: String
    ): GeminiHttpResponse = execute(
        Request.Builder().url(url).post(requestJson.toRequestBody(jsonMediaType)), headers
    )

    private suspend fun execute(builder: Request.Builder, headers: Map<String, String>): GeminiHttpResponse =
        withContext(Dispatchers.IO) {
            for ((name, value) in headers) builder.addHeader(name, value)
            client.newCall(builder.build()).execute().use { response ->
                GeminiHttpResponse(response.code, response.body?.string().orEmpty())
            }
        }
}

class AiRepository(
    private val apiKeyStorage: ApiKeyStorage = InMemoryApiKeyStorage(),
    private val configProvider: ActiveAiConfigProvider = InMemoryAiConfigProvider(),
    private val transport: ProviderHttpTransport = OkHttpProviderTransport(),
    private val bitmapEncoder: (Bitmap) -> String = ::encodeBitmapToBase64Jpeg
) {

    private fun logWarn(msg: String) {
        try {
            Log.w(TAG, msg)
        } catch (_: Throwable) {
            // Ignored in JVM unit tests
        }
    }

    internal fun buildEndpointUrl(
        provider: AiProvider,
        rawBaseUrl: String,
        model: String
    ): String {
        val base = rawBaseUrl.trim().ifEmpty { provider.defaultBaseUrl }.trimEnd('/')
        val uri = try {
            URI(base)
        } catch (e: Exception) {
            throw GeminiApiException(
                category = GeminiErrorCategory.INVALID_ENDPOINT,
                message = "Invalid endpoint URL"
            )
        }
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host.orEmpty()
        if (scheme !in setOf("http", "https") || host.isBlank() || uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) {
            throw GeminiApiException(
                category = GeminiErrorCategory.INVALID_ENDPOINT,
                message = "Endpoint must be a valid http:// or https:// URL"
            )
        }

        return when (provider) {
            AiProvider.GEMINI -> {
                val root = when {
                    base.endsWith(":generateContent") && "/models/" in base -> base.substringBeforeLast("/models/")
                    base.endsWith("/v1beta") || base.endsWith("/v1") -> base
                    else -> "$base/v1beta"
                }
                when {
                    base.endsWith("/interactions") -> base
                    base.endsWith(":generateContent") -> "$root/models/${model.removePrefix("models/")}:generateContent"
                    uri.host.equals("generativelanguage.googleapis.com", true) && !base.endsWith("/v1") -> "$root/interactions"
                    else -> "$root/models/${model.removePrefix("models/")}:generateContent"
                }
            }
            AiProvider.OPENAI -> {
                when {
                    base.endsWith("/responses") || base.endsWith("/chat/completions") -> base
                    uri.host.equals("api.openai.com", true) -> "${base.removeSuffix("/v1")}/v1/responses"
                    base.endsWith("/v1") -> "$base/chat/completions"
                    else -> "$base/v1/chat/completions"
                }
            }
            AiProvider.CLAUDE -> {
                when {
                    base.endsWith("/messages") -> base
                    base.endsWith("/v1") -> "$base/messages"
                    else -> "$base/v1/messages"
                }
            }
            AiProvider.DEEPSEEK -> {
                when {
                    base.endsWith("/chat/completions") -> base
                    base.endsWith("/v1") -> "$base/chat/completions"
                    else -> "$base/chat/completions"
                }
            }
            AiProvider.OLLAMA -> {
                when {
                    base.endsWith("/api/chat") -> base
                    base.endsWith("/api") -> "$base/chat"
                    else -> "$base/api/chat"
                }
            }
        }
    }

    private fun buildHeaders(provider: AiProvider, apiKey: String?, url: String): Map<String, String> {
        val key = apiKey?.trim().orEmpty()
        return when (provider) {
            AiProvider.GEMINI -> mapOf("x-goog-api-key" to key)
            AiProvider.OPENAI -> mapOf("Authorization" to "Bearer $key")
            AiProvider.DEEPSEEK -> mapOf("Authorization" to "Bearer $key")
            AiProvider.CLAUDE -> mapOf(
                "x-api-key" to key,
                "anthropic-version" to if (URI(url).host.equals("api.anthropic.com", true)) ANTHROPIC_VERSION else "2023-06-01"
            )
            AiProvider.OLLAMA -> {
                if (key.isNotEmpty()) mapOf("Authorization" to "Bearer $key") else emptyMap()
            }
        }
    }

    private fun objectSchema(vararg fields: Pair<String, Any?>): Map<String, Any?> = mapOf(
        "type" to "object",
        "properties" to mapOf(*fields),
        "required" to fields.map { it.first },
        "additionalProperties" to false
    )

    private fun buildReceiptSchema(): Map<String, Any?> = objectSchema(
        "merchant" to mapOf("type" to "string"),
        "amountPaid" to mapOf("type" to listOf("number", "null")),
        "currency" to mapOf("type" to "string"),
        "dateTimeIso" to mapOf("type" to "string"),
        "paymentMethod" to mapOf("type" to "string"),
        "transactionRef" to mapOf("type" to "string"),
        "suggestedCategory" to mapOf("type" to "string", "enum" to CategoryCatalog.allCategories),
        "type" to mapOf("type" to "string", "enum" to listOf("EXPENSE", "INCOME", "TRANSFER")),
        "unclearFields" to mapOf("type" to "array", "items" to mapOf("type" to "string"))
    )

    private fun buildSentenceSchema(): Map<String, Any?> = objectSchema(
        "items" to mapOf(
            "type" to "array",
            "items" to objectSchema(
                "amount" to mapOf("type" to "number"),
                "merchant" to mapOf("type" to "string"),
                "category" to mapOf("type" to "string", "enum" to CategoryCatalog.allCategories),
                "type" to mapOf("type" to "string", "enum" to listOf("EXPENSE", "INCOME", "TRANSFER")),
                "paymentMethod" to mapOf("type" to "string"),
                "dateOffsetDays" to mapOf("type" to "integer"),
                "note" to mapOf("type" to "string")
            )
        )
    )

    private fun buildQuerySchema(): Map<String, Any?> = objectSchema(
        "startDate" to mapOf("type" to "string"),
        "endDate" to mapOf("type" to "string"),
        "keyword" to mapOf("type" to listOf("string", "null")),
        "category" to mapOf("type" to listOf("string", "null")),
        "paymentMethod" to mapOf("type" to listOf("string", "null")),
        "type" to mapOf("type" to "string", "enum" to listOf("EXPENSE", "INCOME", "TRANSFER")),
        "summaryLabel" to mapOf("type" to "string")
    )

    private fun buildInteractionsPayload(
        model: String, prompt: String, image: String?, schema: Map<String, Any?>?, maxTokens: Int
    ): String {
        val parts = mutableListOf(mapOf("type" to "text", "text" to prompt))
        if (image != null) parts.add(mapOf("type" to "image", "mime_type" to "image/jpeg", "data" to image))
        val body = linkedMapOf<String, Any?>(
            "model" to model.removePrefix("models/"), "input" to parts, "store" to false,
            "generation_config" to mapOf("max_output_tokens" to maxTokens)
        )
        if (schema != null) {
            body["response_format"] = mapOf("type" to "text", "mime_type" to "application/json", "schema" to schema)
        }
        return SimpleJson.stringify(body)
    }

    private fun buildResponsesPayload(
        model: String, prompt: String, image: String?, schema: Map<String, Any?>?, maxTokens: Int
    ): String {
        val parts = mutableListOf(mapOf("type" to "input_text", "text" to prompt))
        if (image != null) parts.add(mapOf("type" to "input_image", "image_url" to "data:image/jpeg;base64,$image"))
        val body = linkedMapOf<String, Any?>(
            "model" to model, "input" to listOf(mapOf("role" to "user", "content" to parts)),
            "max_output_tokens" to maxTokens, "store" to false
        )
        if (schema != null) {
            body["text"] = mapOf("format" to mapOf(
                "type" to "json_schema", "name" to "ledger_result", "schema" to schema, "strict" to true
            ))
        }
        return SimpleJson.stringify(body)
    }

    private fun buildProviderPayload(
        provider: AiProvider,
        officialClaude: Boolean,
        model: String,
        promptText: String,
        expectJson: Boolean,
        schema: Map<String, Any?>?,
        imageBase64Jpeg: String? = null,
        maxTokens: Int = 2048
    ): String {
        return when (provider) {
            AiProvider.GEMINI -> {
                val parts = mutableListOf<Map<String, Any?>>()
                if (imageBase64Jpeg != null) {
                    parts.add(
                        mapOf(
                            "inlineData" to mapOf(
                                "mimeType" to "image/jpeg",
                                "data" to imageBase64Jpeg
                            )
                        )
                    )
                }
                parts.add(mapOf("text" to promptText))

                val generationConfig = linkedMapOf<String, Any?>(
                    "maxOutputTokens" to maxTokens
                )
                if (expectJson && schema != null) {
                    generationConfig["responseMimeType"] = "application/json"
                    generationConfig["responseJsonSchema"] = schema
                }
                SimpleJson.stringify(
                    mapOf(
                        "contents" to listOf(mapOf("parts" to parts)),
                        "generationConfig" to generationConfig
                    )
                )
            }

            AiProvider.OPENAI, AiProvider.DEEPSEEK -> {
                val userContent: Any = if (imageBase64Jpeg != null) {
                    listOf(
                        mapOf("type" to "text", "text" to promptText),
                        mapOf(
                            "type" to "image_url",
                            "image_url" to mapOf("url" to "data:image/jpeg;base64,$imageBase64Jpeg")
                        )
                    )
                } else {
                    promptText
                }
                val messages = mutableListOf<Map<String, Any?>>()
                if (expectJson) {
                    messages.add(
                        mapOf(
                            "role" to "system",
                            "content" to "You are a precise Malaysian ledger assistant. Always respond with valid JSON only, with no markdown fences or commentary."
                        )
                    )
                }
                messages.add(mapOf("role" to "user", "content" to userContent))

                val body = linkedMapOf<String, Any?>(
                    "model" to model,
                    (if (provider == AiProvider.OPENAI) "max_completion_tokens" else "max_tokens") to maxTokens,
                    "messages" to messages
                )
                if (expectJson) {
                    body["response_format"] = mapOf("type" to "json_object")
                }
                SimpleJson.stringify(body)
            }

            AiProvider.CLAUDE -> {
                val contentBlocks = mutableListOf<Map<String, Any?>>()
                if (imageBase64Jpeg != null) {
                    contentBlocks.add(
                        mapOf(
                            "type" to "image",
                            "source" to mapOf(
                                "type" to "base64",
                                "media_type" to "image/jpeg",
                                "data" to imageBase64Jpeg
                            )
                        )
                    )
                }
                contentBlocks.add(mapOf("type" to "text", "text" to promptText))

                val body = linkedMapOf<String, Any?>(
                    "model" to model,
                    "max_tokens" to maxTokens,
                    "messages" to listOf(
                        mapOf(
                            "role" to "user",
                            "content" to contentBlocks
                        )
                    )
                )
                if (expectJson) {
                    body["system"] = "Respond with strict valid JSON only. Do not include markdown backticks or explanation."
                    if (officialClaude && schema != null) {
                        body["output_config"] = mapOf("format" to mapOf("type" to "json_schema", "schema" to schema))
                    }
                }
                SimpleJson.stringify(body)
            }

            AiProvider.OLLAMA -> {
                val msg = linkedMapOf<String, Any?>(
                    "role" to "user",
                    "content" to promptText
                )
                if (imageBase64Jpeg != null) {
                    msg["images"] = listOf(imageBase64Jpeg)
                }
                val body = linkedMapOf<String, Any?>(
                    "model" to model,
                    "stream" to false,
                    "messages" to listOf(msg)
                )
                if (expectJson) {
                    body["format"] = schema ?: "json"
                }
                SimpleJson.stringify(body)
            }
        }
    }

    private fun extractResponseText(provider: AiProvider, responseBody: String): String {
        val root = runCatching { SimpleJson.parseObject(responseBody) }.getOrNull() ?: return ""
        val rawText = when (provider) {
            AiProvider.GEMINI -> {
                val candidates = root.arr("candidates") ?: return ""
                @Suppress("UNCHECKED_CAST")
                val first = candidates.firstOrNull() as? Map<String, Any?> ?: return ""
                val content = first.obj("content") ?: return ""
                val parts = content.arr("parts") ?: return ""
                buildString {
                    for (item in parts) {
                        @Suppress("UNCHECKED_CAST")
                        val part = item as? Map<String, Any?> ?: continue
                        if (part["thought"] != true) append(part.str("text"))
                    }
                }
            }

            AiProvider.OPENAI, AiProvider.DEEPSEEK -> {
                val choices = root.arr("choices") ?: return ""
                @Suppress("UNCHECKED_CAST")
                val first = choices.firstOrNull() as? Map<String, Any?> ?: return ""
                val message = first.obj("message") ?: return ""
                message.str("content")
            }

            AiProvider.CLAUDE -> {
                val content = root.arr("content") ?: return ""
                buildString {
                    for (item in content) {
                        @Suppress("UNCHECKED_CAST")
                        val block = item as? Map<String, Any?> ?: continue
                        if (block.str("type") == "text") {
                            append(block.str("text"))
                        }
                    }
                }
            }

            AiProvider.OLLAMA -> {
                root.obj("message")?.str("content") ?: root.str("response")
            }
        }
        return cleanJsonFences(rawText)
    }

    private fun cleanJsonFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    private fun parseErrorCategory(statusCode: Int, responseBody: String): Pair<GeminiErrorCategory, String> {
        val lower = responseBody.lowercase()
        val root = runCatching { SimpleJson.parseObject(responseBody) }.getOrNull()
        val apiMessage = root?.obj("error")?.str("message")
            ?: root?.str("error")
            ?: root?.str("message")
            ?: ""
        val cleanMsg = apiMessage.ifBlank { "HTTP $statusCode" }

        return when {
            statusCode == 401 || statusCode == 403 ||
                "api_key_invalid" in lower || "invalid_api_key" in lower ||
                "authentication_error" in lower || "api key not valid" in lower -> {
                GeminiErrorCategory.INVALID_KEY to cleanMsg
            }
            statusCode == 429 || "resource_exhausted" in lower || "insufficient_quota" in lower ||
                "rate_limit" in lower || "rate limit" in lower || "quota" in lower -> {
                GeminiErrorCategory.QUOTA_EXCEEDED to cleanMsg
            }
            statusCode == 404 || "model_not_found" in lower || "not_found_error" in lower ||
                ("model" in lower && "not found" in lower) -> {
                GeminiErrorCategory.MODEL_NOT_FOUND to cleanMsg
            }
            else -> GeminiErrorCategory.SERVER to cleanMsg
        }
    }

    private fun isTransientHttpError(e: GeminiApiException): Boolean {
        return e.category == GeminiErrorCategory.QUOTA_EXCEEDED ||
            e.httpStatus in listOf(429, 500, 503, 504)
    }

    private fun isNetworkException(e: Exception): Boolean {
        if (e is GeminiApiException && e.category == GeminiErrorCategory.NETWORK) return true
        var cur: Throwable? = e
        while (cur != null) {
            if (cur is UnknownHostException || cur is SocketTimeoutException || cur is IOException) {
                return true
            }
            cur = cur.cause
        }
        return false
    }

    private suspend fun callSingleProvider(
        provider: AiProvider,
        model: String,
        baseUrl: String,
        apiKey: String?,
        promptText: String,
        expectJson: Boolean,
        schema: Map<String, Any?>? = null,
        imageBase64Jpeg: String? = null,
        maxTokens: Int = 2048
    ): String {
        val url = buildEndpointUrl(provider, baseUrl, model)
        val interactions = provider == AiProvider.GEMINI && url.endsWith("/interactions")
        val responses = provider == AiProvider.OPENAI && url.endsWith("/responses")
        val headers = buildHeaders(provider, apiKey, url).toMutableMap()
        if (interactions) headers["Api-Revision"] = "2026-05-20"
        val payload = when {
            interactions -> buildInteractionsPayload(model, promptText, imageBase64Jpeg, schema, maxTokens)
            responses -> buildResponsesPayload(model, promptText, imageBase64Jpeg, schema, maxTokens)
            else -> buildProviderPayload(
                provider = provider,
                officialClaude = provider == AiProvider.CLAUDE && URI(url).host.equals("api.anthropic.com", true),
                model = model,
                promptText = promptText,
                expectJson = expectJson,
                schema = schema,
                imageBase64Jpeg = imageBase64Jpeg,
                maxTokens = maxTokens
            )
        }

        val resp = try {
            transport.postJson(url, headers, payload)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            throw GeminiApiException(
                category = GeminiErrorCategory.NETWORK,
                message = e.localizedMessage ?: "Network unavailable"
            )
        }

        if (resp.statusCode !in 200..299) {
            val (category, msg) = parseErrorCategory(resp.statusCode, resp.body)
            throw GeminiApiException(category = category, httpStatus = resp.statusCode, message = msg)
        }
        return if (interactions || responses) {
            val root = SimpleJson.parseObject(resp.body)
            val items = root.arr(if (interactions) "steps" else "output").orEmpty()
            val messageType = if (interactions) "model_output" else "message"
            val textType = if (interactions) "text" else "output_text"
            val text = items.filterIsInstance<Map<*, *>>()
                .filter { it["type"] == messageType }
                .flatMap { (it["content"] as? List<*>).orEmpty() }
                .filterIsInstance<Map<*, *>>()
                .filter { it["type"] == textType }
                .mapNotNull { it["text"] as? String }
                .joinToString("")
            cleanJsonFences(text)
        } else extractResponseText(provider, resp.body)
    }

    private suspend fun invokeConfiguredAi(
        config: ActiveAiConfig,
        apiKey: String?,
        promptText: String,
        expectJson: Boolean,
        schema: Map<String, Any?>? = null,
        imageBase64Jpeg: String? = null,
        maxTokens: Int = 2048
    ): String {
        val timeoutMs = if (config.provider == AiProvider.OLLAMA) 60_000L else PRIMARY_TIMEOUT_MS
        try {
            return withTimeout(timeoutMs) {
                callSingleProvider(
                    provider = config.provider,
                    model = config.model,
                    baseUrl = config.baseUrl,
                    apiKey = apiKey,
                    promptText = promptText,
                    expectJson = expectJson,
                    schema = schema,
                    imageBase64Jpeg = imageBase64Jpeg,
                    maxTokens = maxTokens
                )
            }
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            if (config.provider == AiProvider.GEMINI && config.model == PRIMARY_GEMINI_MODEL) {
                logWarn("Primary Gemini model timed out; falling back to $FALLBACK_GEMINI_MODEL")
            } else {
                throw GeminiApiException(GeminiErrorCategory.NETWORK, message = "Request timed out")
            }
        } catch (e: GeminiApiException) {
            if (config.provider == AiProvider.GEMINI && config.model == PRIMARY_GEMINI_MODEL && isTransientHttpError(e)) {
                logWarn("Primary Gemini model hit transient error (${e.httpStatus}); falling back to $FALLBACK_GEMINI_MODEL")
            } else {
                throw e
            }
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            callSingleProvider(
                provider = AiProvider.GEMINI,
                model = FALLBACK_GEMINI_MODEL,
                baseUrl = config.baseUrl,
                apiKey = apiKey,
                promptText = promptText,
                expectJson = expectJson,
                schema = schema,
                imageBase64Jpeg = imageBase64Jpeg,
                maxTokens = maxTokens
            )
        }
    }

    suspend fun listModels(provider: AiProvider, key: String, baseUrl: String): List<String> {
        val endpoint = buildEndpointUrl(provider, baseUrl, provider.defaultModel)
        val listUrl = when (provider) {
            AiProvider.GEMINI -> endpoint.substringBefore("/models/").removeSuffix("/interactions") + "/models"
            AiProvider.OPENAI -> endpoint.removeSuffix("/chat/completions").removeSuffix("/responses") + "/models"
            AiProvider.CLAUDE -> endpoint.removeSuffix("/messages") + "/models"
            AiProvider.DEEPSEEK -> endpoint.removeSuffix("/chat/completions") + "/models"
            AiProvider.OLLAMA -> endpoint.removeSuffix("/chat") + "/tags"
        }.toHttpUrl()
        val headers = buildHeaders(provider, key, listUrl.toString())
        val models = linkedSetOf<String>()
        val seenCursors = mutableSetOf<String>()
        var url = listUrl
        while (true) {
            currentCoroutineContext().ensureActive()
            val response = transport.getJson(url.toString(), headers)
            if (response.statusCode !in 200..299) {
                val (category, message) = parseErrorCategory(response.statusCode, response.body)
                throw GeminiApiException(category, response.statusCode, message)
            }
            val page = SimpleJson.parseObject(response.body)
            val nameBased = provider == AiProvider.GEMINI || provider == AiProvider.OLLAMA
            val entries = requireNotNull(page.arr(if (nameBased) "models" else "data"))
            for (entry in entries.filterIsInstance<Map<*, *>>()) {
                val methods = entry["supportedGenerationMethods"] as? List<*>
                if (provider == AiProvider.GEMINI && methods != null && "generateContent" !in methods &&
                    !(endpoint.endsWith("/interactions") && "createInteraction" in methods)) continue
                val id = entry[if (nameBased) "name" else "id"] as? String ?: continue
                if (id.isNotBlank()) models += if (provider == AiProvider.GEMINI) id.removePrefix("models/") else id
            }
            val cursor = when {
                provider == AiProvider.GEMINI -> page.nullableStr("nextPageToken")
                provider == AiProvider.CLAUDE && page["has_more"] == true -> page.nullableStr("last_id")
                else -> null
            } ?: break
            check(seenCursors.add(cursor)) { "Repeated model list cursor" }
            val param = if (provider == AiProvider.GEMINI) "pageToken" else "after_id"
            url = listUrl.newBuilder().addQueryParameter(param, cursor).build()
        }
        return models.toList()
    }

    suspend fun testConnection(
        provider: AiProvider,
        candidateKey: String,
        model: String,
        baseUrl: String,
        receiptImage: String? = null
    ): ConnectionTestOutcome {
        val trimmedKey = candidateKey.trim()
        val effectiveModel = model.trim().ifEmpty { provider.defaultModel }
        val effectiveUrl = baseUrl.trim().ifEmpty { provider.defaultBaseUrl }

        if (provider.requiresApiKey && trimmedKey.isEmpty()) {
            return ConnectionTestOutcome.Failure(
                provider = provider,
                category = GeminiErrorCategory.INVALID_KEY,
                detail = "API Key is required"
            )
        }

        val startMs = System.currentTimeMillis()
        return try {
            val reply = withTimeout(if (provider == AiProvider.OLLAMA) 60_000L else 45_000L) {
                callSingleProvider(
                    provider = provider,
                    model = effectiveModel,
                    baseUrl = effectiveUrl,
                    apiKey = trimmedKey.takeIf { it.isNotEmpty() },
                    promptText = if (receiptImage == null) "Reply with exactly OK." else
                        "Read the receipt total. Return JSON with the numeric field amountPaid.",
                    expectJson = receiptImage != null,
                    schema = if (receiptImage == null) null else objectSchema("amountPaid" to mapOf("type" to "number")),
                    imageBase64Jpeg = receiptImage,
                    maxTokens = 1024
                )
            }
            val valid = if (receiptImage == null) {
                reply.trim().removeSuffix(".").equals("OK", true)
            } else {
                runCatching { SimpleJson.parseObject(reply).dbl("amountPaid") == 12.50 }.getOrDefault(false)
            }
            if (!valid) throw GeminiApiException(GeminiErrorCategory.INVALID_RESPONSE, message = "Unexpected probe response")
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            ConnectionTestOutcome.Success(
                provider = provider,
                modelName = effectiveModel,
                latencyMs = elapsed
            )
        } catch (e: CancellationException) {
            if (currentCoroutineContext()[Job]?.isActive != true) throw e
            ConnectionTestOutcome.Failure(
                provider = provider,
                category = GeminiErrorCategory.NETWORK,
                detail = "Request timed out"
            )
        } catch (e: GeminiApiException) {
            ConnectionTestOutcome.Failure(
                provider = provider,
                category = e.category,
                httpStatus = e.httpStatus,
                detail = e.message.orEmpty()
            )
        } catch (e: Exception) {
            ConnectionTestOutcome.Failure(
                provider = provider,
                category = if (isNetworkException(e)) GeminiErrorCategory.NETWORK else GeminiErrorCategory.SERVER,
                detail = e.localizedMessage.orEmpty()
            )
        }
    }

    suspend fun testApiKeyConnection(candidateKey: String): ConnectionTestOutcome =
        testConnection(
            provider = AiProvider.GEMINI,
            candidateKey = candidateKey,
            model = AiProvider.GEMINI.defaultModel,
            baseUrl = AiProvider.GEMINI.defaultBaseUrl
        )

    private suspend fun resolveKeyOrNull(provider: AiProvider): String? {
        val stored = apiKeyStorage.getApiKey(provider)?.trim()?.takeIf { it.isNotEmpty() }
        if (provider.requiresApiKey && stored == null) {
            return null
        }
        return stored ?: ""
    }

    suspend fun parseReceiptImage(
        bitmap: Bitmap,
        zoneId: ZoneId = MalaysiaTime.ZONE_ID,
        defaultCurrency: String = CurrencyCatalog.DEFAULT_CODE
    ): ReceiptParseResult {
        return parseReceiptFromImageBytes(zoneId = zoneId, defaultCurrency = defaultCurrency) {
            withContext(Dispatchers.IO) { bitmapEncoder(bitmap) }
        }
    }

    internal suspend fun parseReceiptFromBase64(
        imageBase64: String,
        zoneId: ZoneId = MalaysiaTime.ZONE_ID,
        defaultCurrency: String = CurrencyCatalog.DEFAULT_CODE
    ): ReceiptParseResult {
        return parseReceiptFromImageBytes(zoneId = zoneId, defaultCurrency = defaultCurrency) { imageBase64 }
    }

    private suspend fun parseReceiptFromImageBytes(
        zoneId: ZoneId,
        defaultCurrency: String,
        imageBase64Provider: suspend () -> String
    ): ReceiptParseResult {
        val config = configProvider.getActiveAiConfig()
        val key = resolveKeyOrNull(config.provider) ?: throw MissingApiKeyException(config.provider)

        if (config.provider == AiProvider.DEEPSEEK &&
            config.model.lowercase() in setOf("deepseek-v4-pro", "deepseek-chat", "deepseek-reasoner")
        ) {
            throw VisionNotSupportedException(config.provider, config.model)
        }

        val normDefaultCurrency = CurrencyCatalog.normalizeCode(defaultCurrency)
        val imageBase64 = imageBase64Provider()
        val categoriesStr = CategoryCatalog.allCategories.joinToString(", ")
        val promptText = """
            你是一个多币种消费收据与电子钱包付款截图识别助手。请识别图片中的文字（支持简体中文、繁体中文、英文、马来文、印尼文、泰文），并返回严格合法的 JSON 对象（不要加 markdown 代码块）。
            重要规则：
            1. 优先提取最终实付金额（Total / Grand Total / Net Total / Amount Paid / Jumlah / 实付 / 合计）。
               例如收据写着 Total RM18.90、Cash RM20.00、Change RM1.10，amountPaid 必须返回 18.90（绝不要返回收现金 20.00 或找零 1.10）。
            2. 若字段模糊、被裁剪或无法辨认，请留空（amountPaid 设为 null，字符串设为 ""），并把字段名加入 unclearFields（可选值：金额、商家、日期、交易编号）。
            3. 若收据未写明币种则默认 $normDefaultCurrency，当前时区 ${zoneId.id}，日期格式 YYYY-MM-DD HH:mm。
            4. 给自己电子钱包充值（Reload / Top Up）设 type="TRANSFER"；退款或收款设 "INCOME"；一般消费设 "EXPENSE"。
            5. suggestedCategory 必须从以下选择之一：$categoriesStr

            JSON OUTPUT EXAMPLE:
            {"merchant":"ABC Mamak","amountPaid":18.90,"currency":"$normDefaultCurrency","dateTimeIso":"2026-12-07 13:15","paymentMethod":"Touch 'n Go eWallet","transactionRef":"TX123456","suggestedCategory":"餐饮","type":"EXPENSE","unclearFields":[]}
        """.trimIndent()

        val jsonStr = invokeConfiguredAi(
            config = config,
            apiKey = key.takeIf { it.isNotEmpty() },
            promptText = promptText,
            expectJson = true,
            schema = buildReceiptSchema(),
            imageBase64Jpeg = imageBase64
        )
        if (jsonStr.isBlank()) {
            throw IllegalStateException("AI returned empty response")
        }

        val obj = SimpleJson.parseObject(jsonStr)
        val merchant = obj.str("merchant").trim()
        val currency = CurrencyCatalog.normalizeCode(obj.str("currency", normDefaultCurrency).ifBlank { normDefaultCurrency })
        val rawAmt = obj.dbl("amountPaid")
        val amountCents = if (rawAmt != null && rawAmt > 0.0) {
            MoneyFormatter.parseInputToMinorUnits(rawAmt.toString(), currency, Locale.US)
        } else {
            null
        }
        val dateTimeRaw = obj.str("dateTimeIso").trim()
        val timestampMillis = LedgerTime.parseDateTimeOrNull(dateTimeRaw, zoneId, Locale.ROOT)
        val paymentMethod = obj.str("paymentMethod").trim()
        val transactionRef = obj.nullableStr("transactionRef")
        val typeStr = obj.str("type", "EXPENSE")
        val type = TransactionType.entries.firstOrNull { it.name == typeStr } ?: TransactionType.EXPENSE
        val suggestedCategory = obj.str("suggestedCategory").ifBlank {
            CategorySuggester.suggest(merchant, type)
        }
        val unclearList = obj.arr("unclearFields")
            .orEmpty()
            .mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotBlank() } }
            .toMutableList()
        if (amountCents == null && "金额" !in unclearList) unclearList.add("金额")
        if (merchant.isBlank() && "商家" !in unclearList) unclearList.add("商家")
        if (timestampMillis == null && "日期" !in unclearList) unclearList.add("日期")

        return ReceiptParseResult(
            merchant = merchant,
            amountCents = amountCents,
            currency = currency,
            timestampMillis = timestampMillis,
            paymentMethod = paymentMethod,
            transactionRef = transactionRef,
            suggestedCategory = suggestedCategory,
            type = type,
            unclearFields = unclearList.distinct()
        )
    }

    suspend fun parseSentence(
        input: String,
        zoneId: ZoneId = MalaysiaTime.ZONE_ID,
        defaultCurrency: String = CurrencyCatalog.DEFAULT_CODE
    ): SentenceAiResult {
        val today = LedgerTime.today(zoneId)
        val normDefaultCurrency = CurrencyCatalog.normalizeCode(defaultCurrency)
        val config = configProvider.getActiveAiConfig()
        val key = resolveKeyOrNull(config.provider)
        if (key == null) {
            val local = LocalSentenceParser.parse(input, today, zoneId, normDefaultCurrency)
            return SentenceAiResult(
                items = local,
                usedOfflineFallback = true,
                missingApiKey = true,
                activeProvider = config.provider
            )
        }

        val categoriesStr = CategoryCatalog.allCategories.joinToString(", ")
        val prompt = """
            今天在 ${zoneId.id} 的日期是 $today。
            请把用户的记账描述拆分成一笔或多笔结构化交易，返回严格合法的 JSON 对象（不要加 markdown 代码块）。
            默认货币 $normDefaultCurrency，未说明付款方式时默认 "现金"，category 必须从以下选：$categoriesStr，type 从 EXPENSE/INCOME/TRANSFER 选。
            dateOffsetDays 为整数（0=今天，-1=昨天，-2=前天）。
            用户输入：$input

            JSON OUTPUT EXAMPLE:
            {"items":[{"amount":12.00,"merchant":"午餐","category":"餐饮","type":"EXPENSE","paymentMethod":"现金","dateOffsetDays":0,"note":"今天午餐 12 块"}]}
        """.trimIndent()

        return try {
            val jsonStr = invokeConfiguredAi(
                config = config,
                apiKey = key.takeIf { it.isNotEmpty() },
                promptText = prompt,
                expectJson = true,
                schema = buildSentenceSchema()
            )
            if (jsonStr.isBlank()) {
                throw IllegalStateException("Empty AI response")
            }
            val obj = SimpleJson.parseObject(jsonStr)
            val arr = obj.arr("items") ?: throw IllegalStateException("No items array")
            val parsed = mutableListOf<ParsedSentenceItem>()
            for (rawItem in arr) {
                @Suppress("UNCHECKED_CAST")
                val itemObj = rawItem as? Map<String, Any?> ?: continue
                val rawAmt = itemObj.dbl("amount") ?: 0.0
                val itemCurrency = CurrencyCatalog.normalizeCode(
                    itemObj.str("currency", normDefaultCurrency).ifBlank { normDefaultCurrency }
                )
                val cents = MoneyFormatter.parseInputToMinorUnits(rawAmt.toString(), itemCurrency, Locale.US) ?: continue
                if (cents <= 0L) continue
                val merchant = itemObj.str("merchant").trim()
                val typeStr = itemObj.str("type", "EXPENSE")
                val type = TransactionType.entries.firstOrNull { it.name == typeStr } ?: TransactionType.EXPENSE
                val category = itemObj.str("category").ifBlank {
                    CategorySuggester.suggest(merchant, type)
                }
                val payment = itemObj.str("paymentMethod", "现金").ifBlank { "现金" }
                val offset = itemObj.intVal("dateOffsetDays", 0)
                val targetDate = today.plusDays(offset.toLong())
                val ts = targetDate.atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()
                val note = itemObj.str("note").trim()
                parsed.add(
                    ParsedSentenceItem(
                        amountCents = cents,
                        currency = itemCurrency,
                        merchant = merchant.ifBlank { category },
                        category = category,
                        type = type,
                        paymentMethod = payment,
                        timestampMillis = ts,
                        note = note
                    )
                )
            }
            if (parsed.isEmpty()) {
                val fallback = LocalSentenceParser.parse(input, today, zoneId, normDefaultCurrency)
                SentenceAiResult(fallback, usedOfflineFallback = true, activeProvider = config.provider)
            } else {
                SentenceAiResult(parsed, usedOfflineFallback = false, activeProvider = config.provider)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logWarn("Sentence parsing via ${config.provider.shortName} failed: ${e.message}")
            if (isNetworkException(e)) {
                val local = LocalSentenceParser.parse(input, today, zoneId, normDefaultCurrency)
                SentenceAiResult(items = local, usedOfflineFallback = true, activeProvider = config.provider)
            } else {
                throw e
            }
        }
    }

    suspend fun parseNaturalQuery(
        question: String,
        zoneId: ZoneId = MalaysiaTime.ZONE_ID
    ): QueryAiResult {
        val today = LedgerTime.today(zoneId)
        val config = configProvider.getActiveAiConfig()
        val key = resolveKeyOrNull(config.provider)
        if (key == null) {
            return QueryAiResult(
                spec = LocalQueryParser.parse(question, today, zoneId),
                usedOfflineFallback = true,
                missingApiKey = true,
                activeProvider = config.provider
            )
        }

        val currentMonth = YearMonth.from(today)
        val monthStart = currentMonth.atDay(1)
        val monthEnd = currentMonth.atEndOfMonth()
        val prompt = """
            今天在 ${zoneId.id} 的日期是 $today（本月范围为 $monthStart 至 $monthEnd）。
            请把用户的自然语言查账问题解析成严格合法的 JSON 查询条件（不要加 markdown 代码块），以便程序在本地数据库精确统计金额。
            注意：
            - 问具体商家或项目（例如“搭 Grab 花了多少？”）时设 keyword="Grab"，category=null。
            - 问某个分类（例如“本月餐饮花了多少？”）时设 category="餐饮"，keyword=null。
            - 问付款方式（例如“电子钱包消费”）时设置 paymentMethod。
            用户问题：$question

            JSON OUTPUT EXAMPLE:
            {"startDate":"$monthStart","endDate":"$monthEnd","keyword":"Grab","category":null,"paymentMethod":null,"type":"EXPENSE","summaryLabel":"本月 Grab 支出"}
        """.trimIndent()

        return try {
            val jsonStr = invokeConfiguredAi(
                config = config,
                apiKey = key.takeIf { it.isNotEmpty() },
                promptText = prompt,
                expectJson = true,
                schema = buildQuerySchema()
            )
            if (jsonStr.isBlank()) {
                return QueryAiResult(LocalQueryParser.parse(question, today, zoneId), usedOfflineFallback = true, activeProvider = config.provider)
            }
            val obj = SimpleJson.parseObject(jsonStr)
            val startStr = obj.str("startDate", monthStart.toString())
            val endStr = obj.str("endDate", monthEnd.toString())
            val startDate = runCatching { LocalDate.parse(startStr) }.getOrElse { monthStart }
            val endDate = runCatching { LocalDate.parse(endStr) }.getOrElse { monthEnd }
            val keyword = obj.nullableStr("keyword")
            val category = obj.nullableStr("category")
            val paymentMethod = obj.nullableStr("paymentMethod")
            val typeStr = obj.str("type", "EXPENSE")
            val type = TransactionType.entries.firstOrNull { it.name == typeStr } ?: TransactionType.EXPENSE
            val summary = obj.str("summaryLabel", question).ifBlank { question }

            QueryAiResult(
                spec = LedgerQuerySpec(
                    originalQuestion = question,
                    startDate = startDate,
                    endDate = endDate,
                    keyword = keyword,
                    category = category,
                    paymentMethod = paymentMethod,
                    type = type,
                    summaryLabel = summary
                ),
                usedOfflineFallback = false,
                activeProvider = config.provider
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logWarn("Natural query parsing via ${config.provider.shortName} failed: ${e.message}")
            if (isNetworkException(e)) {
                QueryAiResult(LocalQueryParser.parse(question, today, zoneId), usedOfflineFallback = true, activeProvider = config.provider)
            } else {
                throw e
            }
        }
    }
}

fun encodeBitmapToBase64Jpeg(bitmap: Bitmap): String {
    val stream = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
    return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
}
