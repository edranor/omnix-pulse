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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package org.edranor.omnix_pulse.data

import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.NSUserDefaults
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

class IosKeyValueStorage : KeyValueStorage {
    private val defaults = NSUserDefaults.standardUserDefaults

    companion object {
        private const val KEYCHAIN_SERVICE = "org.edranor.omnix_pulse.keychain"
    }

    private fun readKeychainString(key: String): String? = memScoped {
        val toRelease = mutableListOf<CFTypeRef?>()
        try {
            val dict: CFMutableDictionaryRef = CFDictionaryCreateMutable(
                kCFAllocatorDefault,
                5.convert(),
                kCFTypeDictionaryKeyCallBacks.ptr,
                kCFTypeDictionaryValueCallBacks.ptr,
            ) ?: return null
            toRelease.add(dict)

            val serviceStr = CFStringCreateWithCString(kCFAllocatorDefault, KEYCHAIN_SERVICE, kCFStringEncodingUTF8)
                ?: return null
            toRelease.add(serviceStr)
            val accountStr = CFStringCreateWithCString(kCFAllocatorDefault, key, kCFStringEncodingUTF8)
                ?: return null
            toRelease.add(accountStr)

            CFDictionarySetValue(dict, kSecClass, kSecClassGenericPassword)
            CFDictionarySetValue(dict, kSecAttrService, serviceStr)
            CFDictionarySetValue(dict, kSecAttrAccount, accountStr)
            CFDictionarySetValue(dict, kSecReturnData, kCFBooleanTrue)
            CFDictionarySetValue(dict, kSecMatchLimit, kSecMatchLimitOne)

            val result = alloc<CFTypeRefVar>()
            val status = SecItemCopyMatching(dict, result.ptr)
            val rawRef = result.value
            if (status != errSecSuccess || rawRef == null) {
                if (rawRef != null) CFRelease(rawRef)
                return null
            }
            toRelease.add(rawRef)
            val cfData: CFDataRef = rawRef.reinterpret()
            val len = CFDataGetLength(cfData).toInt()
            if (len <= 0) return ""
            val bytesPtr = CFDataGetBytePtr(cfData) ?: return null
            val bytes = ByteArray(len) { idx -> bytesPtr[idx].toByte() }
            return bytes.decodeToString()
        } finally {
            for (ref in toRelease.asReversed()) {
                if (ref != null) CFRelease(ref)
            }
        }
    }

    private fun writeKeychainString(key: String, value: String): Boolean = memScoped {
        val toRelease = mutableListOf<CFTypeRef?>()
        try {
            val queryDict: CFMutableDictionaryRef = CFDictionaryCreateMutable(
                kCFAllocatorDefault,
                5.convert(),
                kCFTypeDictionaryKeyCallBacks.ptr,
                kCFTypeDictionaryValueCallBacks.ptr,
            ) ?: return false
            toRelease.add(queryDict)

            val serviceStr = CFStringCreateWithCString(kCFAllocatorDefault, KEYCHAIN_SERVICE, kCFStringEncodingUTF8)
                ?: return false
            toRelease.add(serviceStr)
            val accountStr = CFStringCreateWithCString(kCFAllocatorDefault, key, kCFStringEncodingUTF8)
                ?: return false
            toRelease.add(accountStr)

            val utf8 = value.encodeToByteArray()
            val dataRef: CFDataRef = if (utf8.isNotEmpty()) {
                utf8.usePinned { pinned ->
                    CFDataCreate(
                        kCFAllocatorDefault,
                        pinned.addressOf(0).reinterpret<UByteVar>(),
                        utf8.size.convert(),
                    )
                }
            } else {
                CFDataCreate(kCFAllocatorDefault, null, 0.convert())
            } ?: return false
            toRelease.add(dataRef)

            CFDictionarySetValue(queryDict, kSecClass, kSecClassGenericPassword)
            CFDictionarySetValue(queryDict, kSecAttrService, serviceStr)
            CFDictionarySetValue(queryDict, kSecAttrAccount, accountStr)

            val updateDict: CFMutableDictionaryRef = CFDictionaryCreateMutable(
                kCFAllocatorDefault,
                2.convert(),
                kCFTypeDictionaryKeyCallBacks.ptr,
                kCFTypeDictionaryValueCallBacks.ptr,
            ) ?: return false
            toRelease.add(updateDict)
            CFDictionarySetValue(updateDict, kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
            CFDictionarySetValue(updateDict, kSecValueData, dataRef)

            val updateStatus = SecItemUpdate(queryDict, updateDict)
            if (updateStatus == errSecSuccess) {
                return true
            }
            if (updateStatus != errSecItemNotFound) {
                return false
            }

            CFDictionarySetValue(queryDict, kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
            CFDictionarySetValue(queryDict, kSecValueData, dataRef)
            return SecItemAdd(queryDict, null) == errSecSuccess
        } finally {
            for (ref in toRelease.asReversed()) {
                if (ref != null) CFRelease(ref)
            }
        }
    }

    private fun deleteKeychainItem(key: String?) {
        val toRelease = mutableListOf<CFTypeRef?>()
        try {
            val dict: CFMutableDictionaryRef = CFDictionaryCreateMutable(
                kCFAllocatorDefault,
                3.convert(),
                kCFTypeDictionaryKeyCallBacks.ptr,
                kCFTypeDictionaryValueCallBacks.ptr,
            ) ?: return
            toRelease.add(dict)

            val serviceStr = CFStringCreateWithCString(kCFAllocatorDefault, KEYCHAIN_SERVICE, kCFStringEncodingUTF8)
                ?: return
            toRelease.add(serviceStr)

            CFDictionarySetValue(dict, kSecClass, kSecClassGenericPassword)
            CFDictionarySetValue(dict, kSecAttrService, serviceStr)
            if (key != null) {
                val accountStr = CFStringCreateWithCString(kCFAllocatorDefault, key, kCFStringEncodingUTF8)
                    ?: return
                toRelease.add(accountStr)
                CFDictionarySetValue(dict, kSecAttrAccount, accountStr)
            }
            SecItemDelete(dict)
        } finally {
            for (ref in toRelease.asReversed()) {
                if (ref != null) CFRelease(ref)
            }
        }
    }

    override fun getString(key: String, defaultValue: String): String {
        readKeychainString(key)?.let { return it }
        val legacy = defaults.stringForKey(key) ?: return defaultValue
        if (writeKeychainString(key, legacy)) {
            defaults.removeObjectForKey(key)
        }
        return legacy
    }

    override fun putString(key: String, value: String) {
        if (!writeKeychainString(key, value)) {
            throw IllegalStateException("Failed to store value securely in iOS Keychain.")
        }
        defaults.removeObjectForKey(key)
    }

    override fun getInt(key: String, defaultValue: Int): Int =
        if (defaults.objectForKey(key) != null) defaults.integerForKey(key).toInt() else defaultValue

    override fun putInt(key: String, value: Int) {
        defaults.setInteger(value.toLong(), forKey = key)
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        if (defaults.objectForKey(key) != null) defaults.boolForKey(key) else defaultValue

    override fun putBoolean(key: String, value: Boolean) {
        defaults.setBool(value, forKey = key)
    }

    override fun remove(key: String) {
        deleteKeychainItem(key)
        defaults.removeObjectForKey(key)
    }

    override fun clear() {
        deleteKeychainItem(null)
        listOf(
            "pulse_storefront_configs",
            "pulse_active_config_id",
            "pulse_polling_interval",
        ).forEach { key ->
            defaults.removeObjectForKey(key)
        }
    }
}

actual fun getPlatformKeyValueStorage(): KeyValueStorage = IosKeyValueStorage()
