/*
 * Copyright (C) 2026 Robert Scott
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package org.edranor.omnix_pulse.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object AndroidStorageContext {
    @Volatile
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            synchronized(this) {
                if (prefs == null) {
                    prefs = context.applicationContext.getSharedPreferences("omnix_pulse_prefs", Context.MODE_PRIVATE)
                }
            }
        }
    }

    internal fun getPrefs(): SharedPreferences? = prefs
}

internal interface AndroidStringCipher {
    fun encrypt(plaintext: String): Result<String>
    fun decrypt(encoded: String): Result<String>
}

internal object AndroidKeyStoreCipher : AndroidStringCipher {
    private const val TAG = "OmnixPulseKeyStore"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "omnix_pulse_prefs_aes256_v1"
    private const val CIPHER_TRANSFORM = "AES/GCM/NoPadding"
    internal const val ENC_PREFIX = "enc:ak1:"
    private const val GCM_TAG_BITS = 128

    private val keyLock = Any()
    @Volatile
    private var cachedKey: SecretKey? = null

    private fun logWarning(message: String, cause: Exception) {
        try {
            Log.w(TAG, message, cause)
        } catch (_: RuntimeException) {
            // android.util.Log is stubbed in JVM host unit tests
        }
    }

    private fun getOrCreateSecretKey(): Result<SecretKey> {
        cachedKey?.let { return Result.success(it) }
        return synchronized(keyLock) {
            cachedKey?.let { return@synchronized Result.success(it) }
            try {
                val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
                val existing = (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
                val key = existing ?: run {
                    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
                    val spec = KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                    generator.init(spec)
                    generator.generateKey()
                }
                cachedKey = key
                Result.success(key)
            } catch (e: Exception) {
                logWarning("Failed to load or create AndroidKeyStore secret key", e)
                Result.failure(e)
            }
        }
    }

    override fun encrypt(plaintext: String): Result<String> {
        val key = getOrCreateSecretKey().getOrElse { return Result.failure(it) }
        return try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val ciphertext = cipher.doFinal(plaintext.encodeToByteArray())
            val ivB64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            Result.success("$ENC_PREFIX$ivB64:$ctB64")
        } catch (e: Exception) {
            logWarning("Failed to encrypt value with AndroidKeyStore", e)
            Result.failure(e)
        }
    }

    override fun decrypt(encoded: String): Result<String> {
        val parts = encoded.removePrefix(ENC_PREFIX).split(':')
        if (parts.size != 2) {
            return Result.failure(IllegalArgumentException("Malformed encrypted payload"))
        }
        val secretKey = getOrCreateSecretKey().getOrElse { return Result.failure(it) }
        return try {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            Result.success(cipher.doFinal(ct).decodeToString())
        } catch (e: Exception) {
            logWarning("Failed to decrypt value with AndroidKeyStore", e)
            Result.failure(e)
        }
    }
}

class AndroidKeyValueStorage internal constructor(
    private val prefs: SharedPreferences?,
    private val cipher: AndroidStringCipher,
) : KeyValueStorage {

    constructor(prefs: SharedPreferences?) : this(prefs, AndroidKeyStoreCipher)

    companion object {
        internal const val ENC_PREFIX = AndroidKeyStoreCipher.ENC_PREFIX
    }

    override fun getString(key: String, defaultValue: String): String {
        val raw = prefs?.getString(key, null) ?: return defaultValue
        if (!raw.startsWith(ENC_PREFIX)) {
            cipher.encrypt(raw).getOrNull()?.let { encrypted ->
                prefs.edit().putString(key, encrypted).apply()
            }
            return raw
        }
        return cipher.decrypt(raw).getOrElse { defaultValue }
    }

    override fun putString(key: String, value: String) {
        val encrypted = cipher.encrypt(value).getOrElse { cause ->
            throw IllegalStateException(
                "Failed to encrypt value for secure storage: ${cause.message ?: cause::class.simpleName}",
                cause,
            )
        }
        prefs?.edit()?.putString(key, encrypted)?.apply()
    }

    override fun getInt(key: String, defaultValue: Int): Int =
        prefs?.getInt(key, defaultValue) ?: defaultValue

    override fun putInt(key: String, value: Int) {
        prefs?.edit()?.putInt(key, value)?.apply()
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        prefs?.getBoolean(key, defaultValue) ?: defaultValue

    override fun putBoolean(key: String, value: Boolean) {
        prefs?.edit()?.putBoolean(key, value)?.apply()
    }

    override fun remove(key: String) {
        prefs?.edit()?.remove(key)?.apply()
    }

    override fun clear() {
        prefs?.edit()?.clear()?.apply()
    }
}

actual fun getPlatformKeyValueStorage(): KeyValueStorage {
    return AndroidStorageContext.getPrefs()?.let { AndroidKeyValueStorage(it) } ?: InMemoryKeyValueStorage()
}
