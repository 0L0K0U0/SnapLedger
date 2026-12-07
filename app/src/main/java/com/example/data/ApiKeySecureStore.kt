package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AiProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val TAG = "ApiKeySecureStore"
private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
private const val KEY_ALIAS = "suishouji_gemini_api_key_v1"
private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_TAG_LENGTH_BITS = 128

private val Context.secretDataStore: DataStore<Preferences> by preferencesDataStore(name = "suishouji_secure_secrets")

interface ApiKeyStorage {
    val configuredProvidersFlow: Flow<Set<AiProvider>>
    val hasApiKeyFlow: Flow<Boolean>
        get() = configuredProvidersFlow.map { AiProvider.GEMINI in it }

    suspend fun getApiKey(provider: AiProvider = AiProvider.GEMINI): String?
    suspend fun saveApiKey(rawKey: String, provider: AiProvider = AiProvider.GEMINI)
    suspend fun clearApiKey(provider: AiProvider = AiProvider.GEMINI)
}

interface SecretCipher {
    fun encryptToHex(plainText: String): String
    fun decryptFromHex(encodedHex: String): String?
}

object HexCodec {
    private const val HEX_CHARS = "0123456789abcdef"

    fun encode(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }

    fun decode(hex: String): ByteArray? {
        val clean = hex.trim()
        if (clean.length % 2 != 0) return null
        val out = ByteArray(clean.length / 2)
        for (i in out.indices) {
            val hi = clean[i * 2].digitToIntOrNull(16) ?: return null
            val lo = clean[i * 2 + 1].digitToIntOrNull(16) ?: return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}

class AndroidKeyStoreSecretCipher(
    private val keyAlias: String = KEY_ALIAS
) : SecretCipher {

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = (keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    override fun encryptToHex(plainText: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val packed = ByteArray(1 + iv.size + cipherBytes.size)
        packed[0] = iv.size.toByte()
        System.arraycopy(iv, 0, packed, 1, iv.size)
        System.arraycopy(cipherBytes, 0, packed, 1 + iv.size, cipherBytes.size)
        return HexCodec.encode(packed)
    }

    override fun decryptFromHex(encodedHex: String): String? {
        return try {
            val packed = HexCodec.decode(encodedHex) ?: return null
            if (packed.size < 2) return null
            val ivLen = packed[0].toInt() and 0xFF
            if (ivLen <= 0 || packed.size <= 1 + ivLen) return null
            val iv = packed.copyOfRange(1, 1 + ivLen)
            val cipherBytes = packed.copyOfRange(1 + ivLen, packed.size)

            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val key = (keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey ?: return null
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to decrypt stored API key entry", e)
            null
        }
    }
}

class AndroidApiKeySecureStore(
    private val context: Context,
    private val cipher: SecretCipher = AndroidKeyStoreSecretCipher()
) : ApiKeyStorage {

    private object Keys {
        val LEGACY_GEMINI_KEY = stringPreferencesKey("encrypted_gemini_api_key")
        fun forProvider(provider: AiProvider) = stringPreferencesKey("encrypted_api_key_${provider.id}")
    }

    override val configuredProvidersFlow: Flow<Set<AiProvider>> = context.secretDataStore.data.map { prefs ->
        AiProvider.entries.filter { provider ->
            val current = prefs[Keys.forProvider(provider)]
            val legacy = if (provider == AiProvider.GEMINI) prefs[Keys.LEGACY_GEMINI_KEY] else null
            !current.isNullOrBlank() || !legacy.isNullOrBlank()
        }.toSet()
    }

    override suspend fun getApiKey(provider: AiProvider): String? {
        val prefs = context.secretDataStore.data.first()
        val encrypted = prefs[Keys.forProvider(provider)]
            ?: if (provider == AiProvider.GEMINI) prefs[Keys.LEGACY_GEMINI_KEY] else null
        if (encrypted.isNullOrBlank()) return null
        return cipher.decryptFromHex(encrypted)?.trim()?.takeIf { it.isNotEmpty() }
    }

    override suspend fun saveApiKey(rawKey: String, provider: AiProvider) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            clearApiKey(provider)
            return
        }
        val encrypted = cipher.encryptToHex(trimmed)
        context.secretDataStore.edit { prefs ->
            prefs[Keys.forProvider(provider)] = encrypted
            if (provider == AiProvider.GEMINI) {
                prefs.remove(Keys.LEGACY_GEMINI_KEY)
            }
        }
    }

    override suspend fun clearApiKey(provider: AiProvider) {
        context.secretDataStore.edit { prefs ->
            prefs.remove(Keys.forProvider(provider))
            if (provider == AiProvider.GEMINI) {
                prefs.remove(Keys.LEGACY_GEMINI_KEY)
            }
        }
    }
}

class InMemoryApiKeyStorage(
    initialKeys: Map<AiProvider, String> = emptyMap()
) : ApiKeyStorage {

    constructor(initialGeminiKey: String?) : this(
        initialGeminiKey?.trim()?.takeIf { it.isNotEmpty() }?.let { mapOf(AiProvider.GEMINI to it) } ?: emptyMap()
    )

    private val keyMapFlow = MutableStateFlow(
        initialKeys
            .mapValues { it.value.trim() }
            .filterValues { it.isNotEmpty() }
    )

    override val configuredProvidersFlow: Flow<Set<AiProvider>> = keyMapFlow.map { it.keys }

    override suspend fun getApiKey(provider: AiProvider): String? = keyMapFlow.value[provider]

    override suspend fun saveApiKey(rawKey: String, provider: AiProvider) {
        val trimmed = rawKey.trim()
        val next = keyMapFlow.value.toMutableMap()
        if (trimmed.isEmpty()) {
            next.remove(provider)
        } else {
            next[provider] = trimmed
        }
        keyMapFlow.value = next
    }

    override suspend fun clearApiKey(provider: AiProvider) {
        val next = keyMapFlow.value.toMutableMap()
        next.remove(provider)
        keyMapFlow.value = next
    }
}
