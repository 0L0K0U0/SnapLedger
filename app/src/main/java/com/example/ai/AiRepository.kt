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
import com.example.domain.LedgerQuerySpec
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
import java.util.concurrent.TimeUnit

private const val TAG = "AiRepository"
const val PRIMARY_GEMINI_MODEL = "gemini-2.5-flash"
const val FALLBACK_GEMINI_MODEL = "gemini-2.5-flash-lite"
private const val ANTHROPIC_VERSION = "2023-06-01"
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

    override suspend fun postJson(
        url: String,
        headers: Map<String, String>,
        requestJson: String
    ): GeminiHttpResponse = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
        for ((k, v) in headers) {
            builder.addHeader(k, v)
        }
        val request = builder.post(requestJson.toRequestBody(jsonMediaType)).build()
        client.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            GeminiHttpResponse(statusCode = response.code, body = bodyStr)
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
        if (scheme !in setOf("http", "https") || host.isBlank()) {
            throw GeminiApiException(
                category = GeminiErrorCategory.INVALID_ENDPOINT,
                message = "Endpoint must be a valid http:// or https:// URL"
            )
        }

        return when (provider) {
            AiProvider.GEMINI -> {
                if (base.contains("/v1beta")) "$base/models/$model:generateContent"
                else "$base/v1beta/models/$model:generateContent"
            }
            AiProvider.OPENAI -> {
                when {
                    base.endsWith("/chat/completions") -> base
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

    private fun buildHeaders(provider: AiProvider, apiKey: String?): Map<String, String> {
        val key = apiKey?.trim().orEmpty()
        return when (provider) {
            AiProvider.GEMINI -> mapOf("x-goog-api-key" to key)
            AiProvider.OPENAI -> mapOf("Authorization" to "Bearer $key")
            AiProvider.DEEPSEEK -> mapOf("Authorization" to "Bearer $key")
            AiProvider.CLAUDE -> mapOf(
                "x-api-key" to key,
                "anthropic-version" to ANTHROPIC_VERSION
            )
            AiProvider.OLLAMA -> {
                if (key.isNotEmpty()) mapOf("Authorization" to "Bearer $key") else emptyMap()
            }
        }
    }

    private fun buildReceiptSchema(): Map<String, Any?> = mapOf(
        "type" to "OBJECT",
        "properties" to mapOf(
            "merchant" to mapOf("type" to "STRING"),
            "amountPaid" to mapOf("type" to "NUMBER", "nullable" to true),
            "currency" to mapOf("type" to "STRING"),
            "dateTimeIso" to mapOf("type" to "STRING"),
            "paymentMethod" to mapOf("type" to "STRING"),
            "transactionRef" to mapOf("type" to "STRING"),
            "suggestedCategory" to mapOf("type" to "STRING", "enum" to CategoryCatalog.allCategories),
            "type" to mapOf("type" to "STRING", "enum" to listOf("EXPENSE", "INCOME", "TRANSFER")),
            "unclearFields" to mapOf("type" to "ARRAY", "items" to mapOf("type" to "STRING"))
        )
    )

    private fun buildSentenceSchema(): Map<String, Any?> = mapOf(
        "type" to "OBJECT",
        "properties" to mapOf(
            "items" to mapOf(
                "type" to "ARRAY",
                "items" to mapOf(
                    "type" to "OBJECT",
                    "properties" to mapOf(
                        "amount" to mapOf("type" to "NUMBER"),
                        "merchant" to mapOf("type" to "STRING"),
                        "category" to mapOf("type" to "STRING", "enum" to CategoryCatalog.allCategories),
                        "type" to mapOf("type" to "STRING", "enum" to listOf("EXPENSE", "INCOME", "TRANSFER")),
                        "paymentMethod" to mapOf("type" to "STRING"),
                        "dateOffsetDays" to mapOf("type" to "INTEGER"),
                        "note" to mapOf("type" to "STRING")
                    )
                )
            )
        )
    )

    private fun buildQuerySchema(): Map<String, Any?> = mapOf(
        "type" to "OBJECT",
        "properties" to mapOf(
            "startDate" to mapOf("type" to "STRING"),
            "endDate" to mapOf("type" to "STRING"),
            "keyword" to mapOf("type" to "STRING", "nullable" to true),
            "category" to mapOf("type" to "STRING", "nullable" to true),
            "paymentMethod" to mapOf("type" to "STRING", "nullable" to true),
            "type" to mapOf("type" to "STRING", "enum" to listOf("EXPENSE", "INCOME", "TRANSFER")),
            "summaryLabel" to mapOf("type" to "STRING")
        )
    )

    private fun buildProviderPayload(
        provider: AiProvider,
        model: String,
        promptText: String,
        expectJson: Boolean,
        geminiSchema: Map<String, Any?>?,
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
                if (expectJson && geminiSchema != null) {
                    generationConfig["responseMimeType"] = "application/json"
                    generationConfig["responseSchema"] = geminiSchema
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
                    "max_tokens" to maxTokens,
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
                    body["format"] = "json"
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
                        append(part.str("text"))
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
        geminiSchema: Map<String, Any?>? = null,
        imageBase64Jpeg: String? = null,
        maxTokens: Int = 2048
    ): String {
        val url = buildEndpointUrl(provider, baseUrl, model)
        val headers = buildHeaders(provider, apiKey)
        val payload = buildProviderPayload(
            provider = provider,
            model = model,
            promptText = promptText,
            expectJson = expectJson,
            geminiSchema = geminiSchema,
            imageBase64Jpeg = imageBase64Jpeg,
            maxTokens = maxTokens
        )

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
        return extractResponseText(provider, resp.body)
    }

    private suspend fun invokeConfiguredAi(
        config: ActiveAiConfig,
        apiKey: String?,
        promptText: String,
        expectJson: Boolean,
        geminiSchema: Map<String, Any?>? = null,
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
                    geminiSchema = geminiSchema,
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
                geminiSchema = geminiSchema,
                imageBase64Jpeg = imageBase64Jpeg,
                maxTokens = maxTokens
            )
        }
    }

    suspend fun testConnection(
        provider: AiProvider,
        candidateKey: String,
        model: String,
        baseUrl: String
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
            withTimeout(20_000L) {
                callSingleProvider(
                    provider = provider,
                    model = effectiveModel,
                    baseUrl = effectiveUrl,
                    apiKey = trimmedKey.takeIf { it.isNotEmpty() },
                    promptText = "Reply with OK.",
                    expectJson = false,
                    maxTokens = 12
                )
            }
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

    suspend fun parseReceiptImage(bitmap: Bitmap): ReceiptParseResult {
        return parseReceiptFromImageBytes {
            withContext(Dispatchers.IO) { bitmapEncoder(bitmap) }
        }
    }

    internal suspend fun parseReceiptFromBase64(imageBase64: String): ReceiptParseResult {
        return parseReceiptFromImageBytes { imageBase64 }
    }

    private suspend fun parseReceiptFromImageBytes(
        imageBase64Provider: suspend () -> String
    ): ReceiptParseResult {
        val config = configProvider.getActiveAiConfig()
        val key = resolveKeyOrNull(config.provider) ?: throw MissingApiKeyException(config.provider)

        if (config.provider == AiProvider.DEEPSEEK &&
            config.model.lowercase() in setOf("deepseek-chat", "deepseek-reasoner")
        ) {
            throw VisionNotSupportedException(config.provider, config.model)
        }

        val imageBase64 = imageBase64Provider()
        val categoriesStr = CategoryCatalog.allCategories.joinToString(", ")
        val promptText = """
            你是一个马来西亚消费收据与电子钱包付款截图识别助手。请识别图片中的文字（支持简体中文、繁体中文、英文、马来文），并返回严格合法的 JSON 对象（不要加 markdown 代码块）。
            重要规则：
            1. 优先提取最终实付金额（Total / Grand Total / Net Total / Amount Paid / Jumlah / 实付 / 合计）。
               例如收据写着 Total RM18.90、Cash RM20.00、Change RM1.10，amountPaid 必须返回 18.90（绝不要返回收现金 20.00 或找零 1.10）。
            2. 若字段模糊、被裁剪或无法辨认，请留空（amountPaid 设为 null，字符串设为 ""），并把字段名加入 unclearFields（可选值：金额、商家、日期、交易编号）。
            3. 默认货币 MYR（RM），时区 Asia/Kuala_Lumpur，日期格式 YYYY-MM-DD HH:mm。
            4. 给自己电子钱包充值（Reload / Top Up）设 type="TRANSFER"；退款或收款设 "INCOME"；一般消费设 "EXPENSE"。
            5. suggestedCategory 必须从以下选择之一：$categoriesStr

            JSON OUTPUT EXAMPLE:
            {"merchant":"ABC Mamak","amountPaid":18.90,"currency":"MYR","dateTimeIso":"2026-12-07 13:15","paymentMethod":"Touch 'n Go eWallet","transactionRef":"TX123456","suggestedCategory":"餐饮","type":"EXPENSE","unclearFields":[]}
        """.trimIndent()

        val jsonStr = invokeConfiguredAi(
            config = config,
            apiKey = key.takeIf { it.isNotEmpty() },
            promptText = promptText,
            expectJson = true,
            geminiSchema = buildReceiptSchema(),
            imageBase64Jpeg = imageBase64
        )
        if (jsonStr.isBlank()) {
            throw IllegalStateException("AI 未返回识别结果，请重试或手动填写。")
        }

        val obj = SimpleJson.parseObject(jsonStr)
        val merchant = obj.str("merchant").trim()
        val rawAmt = obj.dbl("amountPaid")
        val amountCents = if (rawAmt != null && rawAmt > 0.0) {
            MoneyFormatter.parseInputToCents(rawAmt.toString())
        } else {
            null
        }
        val currency = obj.str("currency", "MYR").ifBlank { "MYR" }
        val dateTimeRaw = obj.str("dateTimeIso").trim()
        val timestampMillis = MalaysiaTime.parseDateTimeOrNull(dateTimeRaw)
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

    suspend fun parseSentence(input: String): SentenceAiResult {
        val today = MalaysiaTime.today()
        val config = configProvider.getActiveAiConfig()
        val key = resolveKeyOrNull(config.provider)
        if (key == null) {
            val local = LocalSentenceParser.parse(input, today)
            return SentenceAiResult(
                items = local,
                usedOfflineFallback = true,
                missingApiKey = true,
                activeProvider = config.provider
            )
        }

        val categoriesStr = CategoryCatalog.allCategories.joinToString(", ")
        val prompt = """
            今天在 Asia/Kuala_Lumpur 的日期是 $today。
            请把用户的记账描述拆分成一笔或多笔结构化交易，返回严格合法的 JSON 对象（不要加 markdown 代码块）。
            默认货币 MYR（RM），未说明付款方式时默认 "现金"，category 必须从以下选：$categoriesStr，type 从 EXPENSE/INCOME/TRANSFER 选。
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
                geminiSchema = buildSentenceSchema()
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
                val cents = MoneyFormatter.parseInputToCents(rawAmt.toString()) ?: continue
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
                val ts = targetDate.atTime(12, 0).atZone(MalaysiaTime.ZONE_ID).toInstant().toEpochMilli()
                val note = itemObj.str("note").trim()
                parsed.add(
                    ParsedSentenceItem(
                        amountCents = cents,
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
                val fallback = LocalSentenceParser.parse(input, today)
                SentenceAiResult(fallback, usedOfflineFallback = true, activeProvider = config.provider)
            } else {
                SentenceAiResult(parsed, usedOfflineFallback = false, activeProvider = config.provider)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logWarn("Sentence parsing via ${config.provider.shortName} failed: ${e.message}")
            if (isNetworkException(e)) {
                val local = LocalSentenceParser.parse(input, today)
                SentenceAiResult(items = local, usedOfflineFallback = true, activeProvider = config.provider)
            } else {
                throw e
            }
        }
    }

    suspend fun parseNaturalQuery(question: String): QueryAiResult {
        val today = MalaysiaTime.today()
        val config = configProvider.getActiveAiConfig()
        val key = resolveKeyOrNull(config.provider)
        if (key == null) {
            return QueryAiResult(
                spec = LocalQueryParser.parse(question, today),
                usedOfflineFallback = true,
                missingApiKey = true,
                activeProvider = config.provider
            )
        }

        val monthStart = MalaysiaTime.currentYearMonth().atDay(1)
        val monthEnd = MalaysiaTime.currentYearMonth().atEndOfMonth()
        val prompt = """
            今天在 Asia/Kuala_Lumpur 的日期是 $today（本月范围为 $monthStart 至 $monthEnd）。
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
                geminiSchema = buildQuerySchema()
            )
            if (jsonStr.isBlank()) {
                return QueryAiResult(LocalQueryParser.parse(question, today), usedOfflineFallback = true, activeProvider = config.provider)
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
                QueryAiResult(LocalQueryParser.parse(question, today), usedOfflineFallback = true, activeProvider = config.provider)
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
