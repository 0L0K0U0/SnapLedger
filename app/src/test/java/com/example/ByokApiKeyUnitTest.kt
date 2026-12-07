package com.example

import com.example.ai.AiRepository
import com.example.ai.ConnectionTestOutcome
import com.example.ai.FALLBACK_GEMINI_MODEL
import com.example.ai.GeminiApiException
import com.example.ai.GeminiErrorCategory
import com.example.ai.GeminiHttpResponse
import com.example.ai.MissingApiKeyException
import com.example.ai.PRIMARY_GEMINI_MODEL
import com.example.ai.ProviderHttpTransport
import com.example.ai.VisionNotSupportedException
import com.example.data.ActiveAiConfig
import com.example.data.HexCodec
import com.example.data.InMemoryAiConfigProvider
import com.example.data.InMemoryApiKeyStorage
import com.example.domain.AiProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ByokApiKeyUnitTest {

    @Test
    fun `hex codec roundtrips bytes and rejects malformed input`() {
        val sample = byteArrayOf(0x00, 0x0F, 0x7A, 0xFF.toByte(), 0x42)
        val encoded = HexCodec.encode(sample)
        assertEquals("000f7aff42", encoded)
        assertEquals(sample.toList(), HexCodec.decode(encoded)?.toList())
        assertNull(HexCodec.decode("abc"))
        assertNull(HexCodec.decode("zzzz"))
    }

    @Test
    fun `in-memory api key storage isolates keys per provider`() = runTest {
        val store = InMemoryApiKeyStorage()
        assertTrue(store.configuredProvidersFlow.first().isEmpty())

        store.saveApiKey("  AIzaGeminiKey123  ", AiProvider.GEMINI)
        store.saveApiKey("  sk-openai-123  ", AiProvider.OPENAI)
        store.saveApiKey("  sk-ant-claude-456  ", AiProvider.CLAUDE)
        store.saveApiKey("  sk-deepseek-789  ", AiProvider.DEEPSEEK)

        val configured = store.configuredProvidersFlow.first()
        assertEquals(
            setOf(AiProvider.GEMINI, AiProvider.OPENAI, AiProvider.CLAUDE, AiProvider.DEEPSEEK),
            configured
        )
        assertEquals("AIzaGeminiKey123", store.getApiKey(AiProvider.GEMINI))
        assertEquals("sk-openai-123", store.getApiKey(AiProvider.OPENAI))
        assertEquals("sk-ant-claude-456", store.getApiKey(AiProvider.CLAUDE))
        assertEquals("sk-deepseek-789", store.getApiKey(AiProvider.DEEPSEEK))
        assertNull(store.getApiKey(AiProvider.OLLAMA))

        store.clearApiKey(AiProvider.OPENAI)
        assertNull(store.getApiKey(AiProvider.OPENAI))
        assertEquals("sk-ant-claude-456", store.getApiKey(AiProvider.CLAUDE))
    }

    @Test
    fun `missing api key immediately uses local rules for sentence and query without network`() = runTest {
        var transportCalls = 0
        val spyTransport = object : ProviderHttpTransport {
            override suspend fun postJson(
                url: String,
                headers: Map<String, String>,
                requestJson: String
            ): GeminiHttpResponse {
                transportCalls++
                return GeminiHttpResponse(200, "{}")
            }
        }
        val repo = AiRepository(
            apiKeyStorage = InMemoryApiKeyStorage(emptyMap()),
            configProvider = InMemoryAiConfigProvider(ActiveAiConfig(provider = AiProvider.OPENAI)),
            transport = spyTransport,
            bitmapEncoder = { "fakeBase64" }
        )

        val sentenceResult = repo.parseSentence("今天午餐 12 块，搭 Grab 花了 8 块")
        assertTrue(sentenceResult.missingApiKey)
        assertTrue(sentenceResult.usedOfflineFallback)
        assertEquals(AiProvider.OPENAI, sentenceResult.activeProvider)
        assertEquals(2, sentenceResult.items.size)

        val queryResult = repo.parseNaturalQuery("这个月搭 Grab 花了多少？")
        assertTrue(queryResult.missingApiKey)
        assertTrue(queryResult.usedOfflineFallback)
        assertEquals("grab", queryResult.spec.keyword?.lowercase())

        assertEquals(0, transportCalls)
    }

    @Test
    fun `buildEndpointUrl normalizes all 5 providers and rejects non-http schemes`() {
        val repo = AiRepository()
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent",
            repo.buildEndpointUrl(AiProvider.GEMINI, "https://generativelanguage.googleapis.com/", "gemini-2.5-flash")
        )
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            repo.buildEndpointUrl(AiProvider.OPENAI, "https://api.openai.com", "gpt-4o-mini")
        )
        assertEquals(
            "https://my-proxy.example.com/v1/chat/completions",
            repo.buildEndpointUrl(AiProvider.OPENAI, "https://my-proxy.example.com/v1/", "gpt-4o")
        )
        assertEquals(
            "https://api.anthropic.com/v1/messages",
            repo.buildEndpointUrl(AiProvider.CLAUDE, "https://api.anthropic.com", "claude-sonnet-4-20250514")
        )
        assertEquals(
            "https://api.deepseek.com/chat/completions",
            repo.buildEndpointUrl(AiProvider.DEEPSEEK, "https://api.deepseek.com/", "deepseek-chat")
        )
        assertEquals(
            "http://192.168.1.50:11434/api/chat",
            repo.buildEndpointUrl(AiProvider.OLLAMA, "http://192.168.1.50:11434/", "qwen2.5vl")
        )

        var threwInvalid = false
        try {
            repo.buildEndpointUrl(AiProvider.OLLAMA, "ftp://192.168.1.50:11434", "qwen2.5vl")
        } catch (e: GeminiApiException) {
            threwInvalid = e.category == GeminiErrorCategory.INVALID_ENDPOINT
        }
        assertTrue(threwInvalid)
    }

    @Test
    fun `openai gpt sends bearer auth and extracts sentence and receipt JSON`() = runTest {
        var capturedUrl = ""
        var capturedAuth = ""
        val repo = AiRepository(
            apiKeyStorage = InMemoryApiKeyStorage(mapOf(AiProvider.OPENAI to "sk-openai-user-key")),
            configProvider = InMemoryAiConfigProvider(
                ActiveAiConfig(
                    provider = AiProvider.OPENAI,
                    model = "gpt-4o-mini",
                    baseUrl = "https://api.openai.com"
                )
            ),
            transport = object : ProviderHttpTransport {
                override suspend fun postJson(
                    url: String,
                    headers: Map<String, String>,
                    requestJson: String
                ): GeminiHttpResponse {
                    capturedUrl = url
                    capturedAuth = headers["Authorization"].orEmpty()
                    return if (requestJson.contains("image_url")) {
                        GeminiHttpResponse(
                            200,
                            """{"choices":[{"message":{"content":"{\"merchant\":\"Village Park\",\"amountPaid\":24.50,\"currency\":\"MYR\",\"dateTimeIso\":\"2026-12-07 12:30\",\"paymentMethod\":\"GrabPay\",\"transactionRef\":\"GP-998\",\"suggestedCategory\":\"餐饮\",\"type\":\"EXPENSE\",\"unclearFields\":[]}"}}]}"""
                        )
                    } else {
                        GeminiHttpResponse(
                            200,
                            """{"choices":[{"message":{"content":"{\"items\":[{\"amount\":9.5,\"merchant\":\"Kopi\",\"category\":\"餐饮\",\"type\":\"EXPENSE\",\"paymentMethod\":\"现金\",\"dateOffsetDays\":0,\"note\":\"kopi\"}]}"}}]}"""
                        )
                    }
                }
            }
        )

        val sentence = repo.parseSentence("kopi 9.50")
        assertEquals("https://api.openai.com/v1/chat/completions", capturedUrl)
        assertEquals("Bearer sk-openai-user-key", capturedAuth)
        assertFalse(sentence.usedOfflineFallback)
        assertEquals(950L, sentence.items.first().amountCents)

        val receipt = repo.parseReceiptFromBase64("ZmFrZQ==")
        assertEquals("Village Park", receipt.merchant)
        assertEquals(2450L, receipt.amountCents)
    }

    @Test
    fun `anthropic claude sends x-api-key and anthropic-version headers and extracts content block`() = runTest {
        var capturedUrl = ""
        var capturedKey = ""
        var capturedVersion = ""
        val repo = AiRepository(
            apiKeyStorage = InMemoryApiKeyStorage(mapOf(AiProvider.CLAUDE to "sk-ant-user-key")),
            configProvider = InMemoryAiConfigProvider(
                ActiveAiConfig(
                    provider = AiProvider.CLAUDE,
                    model = "claude-sonnet-4-20250514",
                    baseUrl = "https://api.anthropic.com"
                )
            ),
            transport = object : ProviderHttpTransport {
                override suspend fun postJson(
                    url: String,
                    headers: Map<String, String>,
                    requestJson: String
                ): GeminiHttpResponse {
                    capturedUrl = url
                    capturedKey = headers["x-api-key"].orEmpty()
                    capturedVersion = headers["anthropic-version"].orEmpty()
                    assertTrue(requestJson.contains("\"type\":\"image\""))
                    return GeminiHttpResponse(
                        200,
                        """{"content":[{"type":"text","text":"```json\n{\"merchant\":\"Mixue\",\"amountPaid\":7.00,\"currency\":\"MYR\",\"dateTimeIso\":\"2026-12-07 15:00\",\"paymentMethod\":\"Touch 'n Go eWallet\",\"transactionRef\":\"TNG-700\",\"suggestedCategory\":\"餐饮\",\"type\":\"EXPENSE\",\"unclearFields\":[]}\n```"}]}"""
                    )
                }
            }
        )

        val receipt = repo.parseReceiptFromBase64("ZmFrZQ==")
        assertEquals("https://api.anthropic.com/v1/messages", capturedUrl)
        assertEquals("sk-ant-user-key", capturedKey)
        assertEquals("2023-06-01", capturedVersion)
        assertEquals("Mixue", receipt.merchant)
        assertEquals(700L, receipt.amountCents)
    }

    @Test
    fun `deepseek handles text parsing and throws VisionNotSupportedException for deepseek-chat receipt OCR`() = runTest {
        val repoChat = AiRepository(
            apiKeyStorage = InMemoryApiKeyStorage(mapOf(AiProvider.DEEPSEEK to "sk-deepseek-key")),
            configProvider = InMemoryAiConfigProvider(
                ActiveAiConfig(
                    provider = AiProvider.DEEPSEEK,
                    model = "deepseek-chat",
                    baseUrl = "https://api.deepseek.com"
                )
            ),
            transport = object : ProviderHttpTransport {
                override suspend fun postJson(
                    url: String,
                    headers: Map<String, String>,
                    requestJson: String
                ): GeminiHttpResponse {
                    assertEquals("https://api.deepseek.com/chat/completions", url)
                    assertEquals("Bearer sk-deepseek-key", headers["Authorization"])
                    return GeminiHttpResponse(
                        200,
                        """{"choices":[{"message":{"content":"{\"startDate\":\"2026-12-01\",\"endDate\":\"2026-12-31\",\"keyword\":\"Grab\",\"category\":null,\"paymentMethod\":null,\"type\":\"EXPENSE\",\"summaryLabel\":\"本月 Grab\"}"}}]}"""
                    )
                }
            }
        )

        val query = repoChat.parseNaturalQuery("这个月搭 Grab 花了多少？")
        assertFalse(query.usedOfflineFallback)
        assertEquals("Grab", query.spec.keyword)

        var threwVisionUnsupported = false
        try {
            repoChat.parseReceiptFromBase64("ZmFrZQ==")
        } catch (e: VisionNotSupportedException) {
            threwVisionUnsupported = e.provider == AiProvider.DEEPSEEK && e.model == "deepseek-chat"
        }
        assertTrue(threwVisionUnsupported)
    }

    @Test
    fun `ollama works with no api key on local endpoint for sentence and receipt OCR`() = runTest {
        var capturedUrl = ""
        var hadAuthHeader = false
        val repoOllama = AiRepository(
            apiKeyStorage = InMemoryApiKeyStorage(emptyMap()),
            configProvider = InMemoryAiConfigProvider(
                ActiveAiConfig(
                    provider = AiProvider.OLLAMA,
                    model = "qwen2.5vl",
                    baseUrl = "http://192.168.1.88:11434"
                )
            ),
            transport = object : ProviderHttpTransport {
                override suspend fun postJson(
                    url: String,
                    headers: Map<String, String>,
                    requestJson: String
                ): GeminiHttpResponse {
                    capturedUrl = url
                    hadAuthHeader = headers.containsKey("Authorization")
                    assertTrue(requestJson.contains("\"stream\":false"))
                    return GeminiHttpResponse(
                        200,
                        """{"message":{"role":"assistant","content":"{\"merchant\":\"99 Speedmart\",\"amountPaid\":31.40,\"currency\":\"MYR\",\"dateTimeIso\":\"2026-12-07 18:10\",\"paymentMethod\":\"现金\",\"transactionRef\":\"\",\"suggestedCategory\":\"日用\",\"type\":\"EXPENSE\",\"unclearFields\":[]}"}}"""
                    )
                }
            }
        )

        val receipt = repoOllama.parseReceiptFromBase64("ZmFrZQ==")
        assertEquals("http://192.168.1.88:11434/api/chat", capturedUrl)
        assertFalse(hadAuthHeader)
        assertEquals("99 Speedmart", receipt.merchant)
        assertEquals(3140L, receipt.amountCents)
    }

    @Test
    fun `missing api key throws MissingApiKeyException for cloud receipt OCR`() = runTest {
        var called = false
        val repoNoKey = AiRepository(
            apiKeyStorage = InMemoryApiKeyStorage(emptyMap()),
            configProvider = InMemoryAiConfigProvider(ActiveAiConfig(provider = AiProvider.CLAUDE)),
            transport = object : ProviderHttpTransport {
                override suspend fun postJson(
                    url: String,
                    headers: Map<String, String>,
                    requestJson: String
                ): GeminiHttpResponse {
                    called = true
                    return GeminiHttpResponse(200, "{}")
                }
            }
        )

        var thrownProvider: AiProvider? = null
        try {
            repoNoKey.parseReceiptFromBase64("ZmFrZQ==")
        } catch (e: MissingApiKeyException) {
            thrownProvider = e.provider
        }
        assertEquals(AiProvider.CLAUDE, thrownProvider)
        assertFalse(called)
    }

    @Test
    fun `connection tester categorizes 200 ok, 401 invalid, 429 quota, 404 model, invalid url, and network failure`() = runTest {
        val repoOk = AiRepository(
            transport = object : ProviderHttpTransport {
                override suspend fun postJson(
                    url: String,
                    headers: Map<String, String>,
                    requestJson: String
                ): GeminiHttpResponse {
                    assertTrue(url.contains(PRIMARY_GEMINI_MODEL))
                    assertEquals("AIzaMyOwnKey9876543210", headers["x-goog-api-key"])
                    return GeminiHttpResponse(200, """{"candidates":[{"content":{"parts":[{"text":"OK"}]}}]}""")
                }
            }
        )
        val okOutcome = repoOk.testConnection(
            provider = AiProvider.GEMINI,
            candidateKey = "  AIzaMyOwnKey9876543210  ",
            model = PRIMARY_GEMINI_MODEL,
            baseUrl = AiProvider.GEMINI.defaultBaseUrl
        )
        assertTrue(okOutcome is ConnectionTestOutcome.Success)
        assertEquals(AiProvider.GEMINI, (okOutcome as ConnectionTestOutcome.Success).provider)

        val repoInvalid = AiRepository(
            transport = object : ProviderHttpTransport {
                override suspend fun postJson(url: String, headers: Map<String, String>, requestJson: String) =
                    GeminiHttpResponse(401, """{"error":{"message":"invalid_api_key"}}""")
            }
        )
        val invalidOutcome = repoInvalid.testConnection(AiProvider.OPENAI, "sk-bad", "gpt-4o-mini", AiProvider.OPENAI.defaultBaseUrl)
        assertEquals(GeminiErrorCategory.INVALID_KEY, (invalidOutcome as ConnectionTestOutcome.Failure).category)

        val repoQuota = AiRepository(
            transport = object : ProviderHttpTransport {
                override suspend fun postJson(url: String, headers: Map<String, String>, requestJson: String) =
                    GeminiHttpResponse(429, """{"error":{"status":"RESOURCE_EXHAUSTED"}}""")
            }
        )
        val quotaOutcome = repoQuota.testConnection(AiProvider.DEEPSEEK, "sk-ds", "deepseek-chat", AiProvider.DEEPSEEK.defaultBaseUrl)
        assertEquals(GeminiErrorCategory.QUOTA_EXCEEDED, (quotaOutcome as ConnectionTestOutcome.Failure).category)

        val repoNotFound = AiRepository(
            transport = object : ProviderHttpTransport {
                override suspend fun postJson(url: String, headers: Map<String, String>, requestJson: String) =
                    GeminiHttpResponse(404, """{"error":"model 'unknown-model' not found"}""")
            }
        )
        val notFoundOutcome = repoNotFound.testConnection(AiProvider.OLLAMA, "", "unknown-model", "http://127.0.0.1:11434")
        assertEquals(GeminiErrorCategory.MODEL_NOT_FOUND, (notFoundOutcome as ConnectionTestOutcome.Failure).category)

        val badUrlOutcome = repoNotFound.testConnection(AiProvider.OLLAMA, "", "qwen2.5vl", "not-a-valid-url")
        assertEquals(GeminiErrorCategory.INVALID_ENDPOINT, (badUrlOutcome as ConnectionTestOutcome.Failure).category)

        val repoNet = AiRepository(
            transport = object : ProviderHttpTransport {
                override suspend fun postJson(url: String, headers: Map<String, String>, requestJson: String): GeminiHttpResponse =
                    throw IOException("No route to host")
            }
        )
        val netOutcome = repoNet.testConnection(AiProvider.OLLAMA, "", "qwen2.5vl", "http://192.168.1.2:11434")
        assertEquals(GeminiErrorCategory.NETWORK, (netOutcome as ConnectionTestOutcome.Failure).category)
    }

    @Test
    fun `primary gemini model 503 automatically falls back to fallback flash lite model`() = runTest {
        val calledUrls = mutableListOf<String>()
        val repo = AiRepository(
            apiKeyStorage = InMemoryApiKeyStorage("AIzaUserOwnKey000011112222"),
            configProvider = InMemoryAiConfigProvider(ActiveAiConfig(provider = AiProvider.GEMINI)),
            transport = object : ProviderHttpTransport {
                override suspend fun postJson(
                    url: String,
                    headers: Map<String, String>,
                    requestJson: String
                ): GeminiHttpResponse {
                    calledUrls.add(url)
                    assertEquals("AIzaUserOwnKey000011112222", headers["x-goog-api-key"])
                    return if (url.contains("$PRIMARY_GEMINI_MODEL:")) {
                        GeminiHttpResponse(503, """{"error":{"message":"Service Unavailable"}}""")
                    } else {
                        GeminiHttpResponse(
                            200,
                            """{"candidates":[{"content":{"parts":[{"text":"{\"items\":[{\"amount\":15.5,\"merchant\":\"Mamak\",\"category\":\"餐饮\",\"type\":\"EXPENSE\",\"paymentMethod\":\"现金\",\"dateOffsetDays\":0,\"note\":\"午餐 15.5\"}]}"}]}}]}"""
                        )
                    }
                }
            }
        )

        val res = repo.parseSentence("午餐 15.5")
        assertEquals(2, calledUrls.size)
        assertTrue(calledUrls[0].contains("$PRIMARY_GEMINI_MODEL:"))
        assertTrue(calledUrls[1].contains("$FALLBACK_GEMINI_MODEL:"))
        assertFalse(res.usedOfflineFallback)
        assertEquals(1550L, res.items.first().amountCents)
    }
}
