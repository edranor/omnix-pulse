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

package org.edranor.omnix_pulse

import android.content.SharedPreferences
import org.edranor.omnix_pulse.data.AndroidKeyStoreCipher
import org.edranor.omnix_pulse.data.AndroidKeyValueStorage
import org.edranor.omnix_pulse.data.AndroidStringCipher
import java.security.GeneralSecurityException
import java.security.KeyStoreException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AndroidKeyValueStorageTest {

    private class FakeSharedPreferences : SharedPreferences {
        val backing = linkedMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = backing.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? =
            (backing[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (backing[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (backing[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (backing[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (backing[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (backing[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = backing.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = linkedMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = values
            }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) removals.add(key)
            }
            override fun clear(): SharedPreferences.Editor = apply { clearAll = true }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearAll) backing.clear()
                removals.forEach { backing.remove(it) }
                pending.forEach { (k, v) ->
                    if (v == null) backing.remove(k) else backing[k] = v
                }
            }
        }
    }

    private class ToggleableCipher(var shouldFailEncrypt: Boolean = false) : AndroidStringCipher {
        override fun encrypt(plaintext: String): Result<String> {
            if (shouldFailEncrypt) {
                return Result.failure(GeneralSecurityException("Keystore key invalidated"))
            }
            return Result.success("${AndroidKeyValueStorage.ENC_PREFIX}fakeiv:${plaintext.reversed()}")
        }

        override fun decrypt(encoded: String): Result<String> {
            if (!encoded.startsWith("${AndroidKeyValueStorage.ENC_PREFIX}fakeiv:")) {
                return Result.failure(IllegalArgumentException("Bad ciphertext"))
            }
            return Result.success(encoded.removePrefix("${AndroidKeyValueStorage.ENC_PREFIX}fakeiv:").reversed())
        }
    }

    @Test
    fun testPutStringEncryptsAndNeverWritesPlaintextOnFailure() {
        val prefs = FakeSharedPreferences()
        val cipher = ToggleableCipher(shouldFailEncrypt = true)
        val storage = AndroidKeyValueStorage(prefs, cipher)

        assertFailsWith<IllegalStateException> {
            storage.putString("pulse_storefront_configs", "omnix_pk_secret_token")
        }
        assertFalse(prefs.contains("pulse_storefront_configs"))
    }

    @Test
    fun testFailedOverwritePreservesExistingEncryptedValue() {
        val prefs = FakeSharedPreferences()
        val cipher = ToggleableCipher(shouldFailEncrypt = false)
        val storage = AndroidKeyValueStorage(prefs, cipher)

        storage.putString("pulse_storefront_configs", "omnix_pk_original")
        val rawStored = prefs.getString("pulse_storefront_configs", null)
        assertTrue(rawStored != null && rawStored.startsWith(AndroidKeyValueStorage.ENC_PREFIX))
        assertFalse(rawStored.contains("omnix_pk_original"))
        assertEquals("omnix_pk_original", storage.getString("pulse_storefront_configs", ""))

        cipher.shouldFailEncrypt = true
        assertFailsWith<IllegalStateException> {
            storage.putString("pulse_storefront_configs", "omnix_pk_new_value")
        }
        // Existing encrypted payload remains intact and readable
        assertEquals(rawStored, prefs.getString("pulse_storefront_configs", null))
        assertEquals("omnix_pk_original", storage.getString("pulse_storefront_configs", ""))
    }

    @Test
    fun testLegacyPlaintextIsMigratedToCiphertextOnRead() {
        val prefs = FakeSharedPreferences()
        prefs.backing["pulse_storefront_configs"] = "omnix_pk_legacy"
        val storage = AndroidKeyValueStorage(prefs, ToggleableCipher(shouldFailEncrypt = false))

        assertEquals("omnix_pk_legacy", storage.getString("pulse_storefront_configs", ""))
        val migratedRaw = prefs.getString("pulse_storefront_configs", "")!!
        assertTrue(migratedRaw.startsWith(AndroidKeyValueStorage.ENC_PREFIX))
        assertFalse(migratedRaw.contains("omnix_pk_legacy"))
    }

    @Test
    fun testCorruptedCiphertextReturnsDefaultValue() {
        val prefs = FakeSharedPreferences()
        prefs.backing["pulse_storefront_configs"] = "${AndroidKeyValueStorage.ENC_PREFIX}corrupted"
        val storage = AndroidKeyValueStorage(prefs, ToggleableCipher(shouldFailEncrypt = false))

        assertEquals("fallback", storage.getString("pulse_storefront_configs", "fallback"))
    }

    @Test
    fun testPutStringPreservesUnderlyingCipherFailureCause() {
        val prefs = FakeSharedPreferences()
        val storage = AndroidKeyValueStorage(prefs, ToggleableCipher(shouldFailEncrypt = true))

        val ex = assertFailsWith<IllegalStateException> {
            storage.putString("pulse_storefront_configs", "omnix_pk_secret")
        }
        assertIs<GeneralSecurityException>(ex.cause)
        assertTrue(ex.message?.contains("Keystore key invalidated") == true)
    }

    @Test
    fun testAndroidKeyStoreCipherPreservesExceptionCauseWhenProviderUnavailable() {
        val encryptResult = AndroidKeyStoreCipher.encrypt("omnix_pk_secret")
        assertTrue(encryptResult.isFailure)
        assertIs<KeyStoreException>(encryptResult.exceptionOrNull())

        val malformedDecrypt = AndroidKeyStoreCipher.decrypt("${AndroidKeyValueStorage.ENC_PREFIX}missing_colon")
        assertTrue(malformedDecrypt.isFailure)
        assertIs<IllegalArgumentException>(malformedDecrypt.exceptionOrNull())
    }
}
