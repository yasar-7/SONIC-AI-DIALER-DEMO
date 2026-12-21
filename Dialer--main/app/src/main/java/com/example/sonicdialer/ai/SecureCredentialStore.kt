package com.example.sonicdialer.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.sonicdialer.data.model.AiProviderOption
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecureCredentialStore(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun saveApiKey(provider: AiProviderOption, rawKey: String): Boolean {
    val clean = rawKey.trim()
    if (clean.isEmpty()) {
      clearApiKey(provider)
      return true
    }
    return runCatching {
      val secretKey = getOrCreateMasterKey()
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, secretKey)
      val iv = cipher.iv
      val cipherText = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
      val combined = ByteArray(1 + iv.size + cipherText.size)
      combined[0] = iv.size.toByte()
      System.arraycopy(iv, 0, combined, 1, iv.size)
      System.arraycopy(cipherText, 0, combined, 1 + iv.size, cipherText.size)
      val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
      prefs.edit().putString(keyForProvider(provider), encoded).apply()
      true
    }.getOrDefault(false)
  }

  fun getApiKey(provider: AiProviderOption): String? {
    val encoded = prefs.getString(keyForProvider(provider), null) ?: return null
    return runCatching {
      val combined = Base64.decode(encoded, Base64.NO_WRAP)
      if (combined.size < 16) return null
      val ivLen = combined[0].toInt() and 0xFF
      if (ivLen <= 0 || combined.size <= 1 + ivLen) return null
      val iv = combined.copyOfRange(1, 1 + ivLen)
      val cipherText = combined.copyOfRange(1 + ivLen, combined.size)
      val secretKey = getOrCreateMasterKey()
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
      String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }.getOrNull()
  }

  fun hasApiKey(provider: AiProviderOption): Boolean {
    return !getApiKey(provider).isNullOrBlank()
  }

  fun maskKeyPreview(provider: AiProviderOption): String {
    val key = getApiKey(provider) ?: return "Not set"
    return if (key.length <= 8) "••••••••" else "${key.take(4)}••••${key.takeLast(4)}"
  }

  fun clearApiKey(provider: AiProviderOption) {
    prefs.edit().remove(keyForProvider(provider)).apply()
  }

  private fun keyForProvider(provider: AiProviderOption): String = "enc_key_${provider.name}"

  private fun getOrCreateMasterKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      KEY_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    keyGen.init(spec)
    return keyGen.generateKey()
  }

  companion object {
    private const val PREFS_NAME = "sonic_ai_vault"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "sonic_ai_master_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
  }
}
