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

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class PulseConfigRepository(
    private val storage: KeyValueStorage = getPlatformKeyValueStorage(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
    }

    companion object {
        private const val KEY_CONFIGS = "pulse_storefront_configs"
        private const val KEY_ACTIVE_ID = "pulse_active_config_id"
        private const val KEY_POLLING_INTERVAL = "pulse_polling_interval"
        private const val DEFAULT_INTERVAL_SECONDS = 15
        const val MIN_POLLING_INTERVAL_SECONDS = 5
        const val MAX_POLLING_INTERVAL_SECONDS = 300
        const val INVALID_STOREFRONT_URL_MESSAGE =
            "Storefront URL must use https:// without query strings, fragments, or credentials (http:// is allowed only for local loopback hosts)."
        private val LOOPBACK_HOSTS = setOf("localhost", "127.0.0.1", "::1", "10.0.2.2")

        fun clampPollingIntervalSeconds(seconds: Int): Int =
            seconds.coerceIn(MIN_POLLING_INTERVAL_SECONDS, MAX_POLLING_INTERVAL_SECONDS)

        fun storefrontIdForUrl(url: String): String {
            val normalized = url.trim().removeSuffix("/").lowercase()
            var hash = -3750763034362895579L // FNV-1a 64-bit offset basis
            for (b in normalized.encodeToByteArray()) {
                hash = (hash xor (b.toLong() and 0xffL)) * 1099511628211L
            }
            val hex = hash.toULong().toString(16).padStart(16, '0')
            return "store_$hex"
        }

        fun isValidStorefrontUrl(url: String): Boolean {
            val trimmed = url.trim().removeSuffix("/")
            if (trimmed.isBlank() || trimmed.any { it.isWhitespace() } || trimmed.contains('?') || trimmed.contains('#')) {
                return false
            }
            val schemeIdx = trimmed.indexOf("://")
            if (schemeIdx <= 0) return false
            val scheme = trimmed.substring(0, schemeIdx).lowercase()
            val afterScheme = trimmed.substring(schemeIdx + 3)
            val authority = afterScheme.substringBefore('/')
            if (authority.isBlank() || authority.contains('@')) return false
            val host = if (authority.startsWith("[")) {
                val close = authority.indexOf(']')
                if (close <= 1) return false
                val remainder = authority.substring(close + 1)
                if (remainder.isNotEmpty() && !remainder.startsWith(":")) return false
                if (remainder.startsWith(":")) {
                    val port = remainder.substring(1).toIntOrNull() ?: return false
                    if (port !in 1..65535) return false
                }
                authority.substring(1, close).lowercase()
            } else {
                val colonCount = authority.count { it == ':' }
                if (colonCount > 1) return false
                if (colonCount == 1) {
                    val port = authority.substringAfter(':').toIntOrNull() ?: return false
                    if (port !in 1..65535) return false
                }
                authority.substringBefore(':').lowercase()
            }
            if (host.isBlank()) return false
            return when (scheme) {
                "https" -> true
                "http" -> host in LOOPBACK_HOSTS
                else -> false
            }
        }
    }

    fun getConfigs(): List<StorefrontConnectionConfig> {
        val raw = storage.getString(KEY_CONFIGS, "")
        if (raw.isBlank()) return emptyList()
        return try {
            json.decodeFromString(ListSerializer(StorefrontConnectionConfig.serializer()), raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveConfig(config: StorefrontConnectionConfig) {
        val current = getConfigs().toMutableList()
        val normalizedUrl = config.url.trim().removeSuffix("/")
        val index = current.indexOfFirst {
            it.id == config.id ||
                it.url.trim().removeSuffix("/").equals(normalizedUrl, ignoreCase = true)
        }
        val existingId = if (index >= 0) current[index].id else config.id
        if (index >= 0) {
            current[index] = config
        } else {
            current.add(config)
        }
        val serialized = json.encodeToString(ListSerializer(StorefrontConnectionConfig.serializer()), current)
        storage.putString(KEY_CONFIGS, serialized)

        val currentActive = storage.getString(KEY_ACTIVE_ID, "")
        if (currentActive.isBlank() || config.isDefault || currentActive == existingId) {
            setActiveConfigId(config.id)
        }
    }

    fun removeConfig(id: String) {
        val current = getConfigs().filterNot { it.id == id }
        val serialized = json.encodeToString(ListSerializer(StorefrontConnectionConfig.serializer()), current)
        storage.putString(KEY_CONFIGS, serialized)

        val activeId = storage.getString(KEY_ACTIVE_ID, "")
        if (activeId == id) {
            val nextActive = current.firstOrNull()?.id ?: ""
            storage.putString(KEY_ACTIVE_ID, nextActive)
        }
    }

    fun getActiveConfig(): StorefrontConnectionConfig? {
        val configs = getConfigs()
        if (configs.isEmpty()) return null
        val activeId = storage.getString(KEY_ACTIVE_ID, "")
        return configs.firstOrNull { it.id == activeId } ?: configs.firstOrNull()
    }

    fun setActiveConfigId(id: String) {
        storage.putString(KEY_ACTIVE_ID, id)
    }

    fun getPollingIntervalSeconds(): Int {
        val interval = storage.getInt(KEY_POLLING_INTERVAL, DEFAULT_INTERVAL_SECONDS)
        return if (interval in MIN_POLLING_INTERVAL_SECONDS..MAX_POLLING_INTERVAL_SECONDS) interval else DEFAULT_INTERVAL_SECONDS
    }

    fun setPollingIntervalSeconds(seconds: Int) {
        storage.putInt(KEY_POLLING_INTERVAL, clampPollingIntervalSeconds(seconds))
    }

    fun parsePairingPayload(payloadJson: String): PulsePairingPayload? {
        val trimmed = payloadJson.trim()
        if (trimmed.isBlank()) return null

        if (trimmed.startsWith("omnixpulse://", ignoreCase = true) ||
            trimmed.startsWith("omnix-pulse://", ignoreCase = true)
        ) {
            return parseDeepLinkPairingUri(trimmed)
        }

        return try {
            val parsed = json.decodeFromString(PulsePairingPayload.serializer(), trimmed)
            if (parsed.url.isBlank() || parsed.token.isBlank()) null else parsed
        } catch (_: Exception) {
            null
        }
    }

    private fun parseDeepLinkPairingUri(uri: String): PulsePairingPayload? {
        val qIndex = uri.indexOf('?')
        val authorityPath = (if (qIndex >= 0) uri.substring(0, qIndex) else uri)
            .substringAfter("://", "")
            .trimEnd('/')
        if (!authorityPath.equals("pair", ignoreCase = true)) return null
        if (qIndex < 0 || qIndex >= uri.lastIndex) return null
        val fragmentIndex = uri.indexOf('#', startIndex = qIndex + 1)
        val query = if (fragmentIndex >= 0) {
            uri.substring(qIndex + 1, fragmentIndex)
        } else {
            uri.substring(qIndex + 1)
        }

        val params = mutableMapOf<String, String>()
        for (pair in query.split('&')) {
            if (pair.isBlank()) continue
            val eq = pair.indexOf('=')
            val key = decodeUrlComponent(if (eq >= 0) pair.substring(0, eq) else pair)
            val value = if (eq >= 0) decodeUrlComponent(pair.substring(eq + 1)) else ""
            if (key.isNotBlank()) {
                params[key] = value
            }
        }

        val url = params["url"]?.trim().orEmpty()
        val token = params["token"]?.trim().orEmpty()
        if (url.isBlank() || token.isBlank()) return null

        val version = params["v"]?.trim()?.toIntOrNull() ?: 1
        val name = params["name"]?.trim()?.takeIf { it.isNotBlank() } ?: "Omnix Storefront"
        return PulsePairingPayload(
            v = version,
            name = name,
            url = url,
            token = token,
        )
    }

    fun validatePairingPayload(payloadJson: String): Result<PulsePairingPayload> {
        val payload = parsePairingPayload(payloadJson)
            ?: return Result.failure(
                IllegalArgumentException("Invalid pairing QR code or link. Scan the QR code from BackOffice Settings -> Pair Omnix Pulse App."),
            )
        if (PulseApiClient.isStorefrontAdminToken(payload.token)) {
            return Result.failure(
                IllegalArgumentException(
                    "This QR payload contains a Storefront admin key (omnix_sk_...). Generate a Pulse pairing QR code from BackOffice Settings -> Pair Omnix Pulse App.",
                ),
            )
        }
        if (!isValidStorefrontUrl(payload.url)) {
            return Result.failure(
                IllegalArgumentException(INVALID_STOREFRONT_URL_MESSAGE),
            )
        }
        return Result.success(payload)
    }

    fun importFromPairingPayload(payload: PulsePairingPayload): StorefrontConnectionConfig {
        val cleanUrl = payload.url.trim().removeSuffix("/")
        val id = storefrontIdForUrl(cleanUrl)
        val config = StorefrontConnectionConfig(
            id = id,
            name = payload.name.ifBlank { "Omnix Storefront" },
            url = cleanUrl,
            token = payload.token.trim(),
            isDefault = true,
            createdAt = 0L,
        )
        saveConfig(config)
        setActiveConfigId(config.id)
        return config
    }
}

internal fun decodeUrlComponent(encoded: String): String {
    val bytes = mutableListOf<Byte>()
    var i = 0
    while (i < encoded.length) {
        when (val ch = encoded[i]) {
            '+' -> {
                bytes.add(' '.code.toByte())
                i++
            }
            '%' -> {
                val parsed = if (i + 2 < encoded.length) {
                    encoded.substring(i + 1, i + 3).toIntOrNull(16)
                } else {
                    null
                }
                if (parsed != null) {
                    bytes.add(parsed.toByte())
                    i += 3
                } else {
                    bytes.addAll(ch.toString().encodeToByteArray().toList())
                    i++
                }
            }
            else -> {
                bytes.addAll(ch.toString().encodeToByteArray().toList())
                i++
            }
        }
    }
    return bytes.toByteArray().decodeToString()
}
