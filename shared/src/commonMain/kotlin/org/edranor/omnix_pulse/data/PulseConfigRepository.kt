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
        val index = current.indexOfFirst { it.id == config.id }
        if (index >= 0) {
            current[index] = config
        } else {
            current.add(config)
        }
        val serialized = json.encodeToString(ListSerializer(StorefrontConnectionConfig.serializer()), current)
        storage.putString(KEY_CONFIGS, serialized)

        if (storage.getString(KEY_ACTIVE_ID, "").isBlank() || config.isDefault) {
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
        return if (interval in 5..300) interval else DEFAULT_INTERVAL_SECONDS
    }

    fun setPollingIntervalSeconds(seconds: Int) {
        storage.putInt(KEY_POLLING_INTERVAL, seconds)
    }

    fun parsePairingPayload(payloadJson: String): PulsePairingPayload? {
        val trimmed = payloadJson.trim()
        return try {
            val parsed = json.decodeFromString(PulsePairingPayload.serializer(), trimmed)
            if (parsed.url.isBlank() || parsed.token.isBlank()) null else parsed
        } catch (_: Exception) {
            null
        }
    }

    fun validatePairingPayload(payloadJson: String): Result<PulsePairingPayload> {
        val payload = parsePairingPayload(payloadJson)
            ?: return Result.failure(
                IllegalArgumentException("Invalid QR code JSON format. Please verify the copied string."),
            )
        if (PulseApiClient.isStorefrontAdminToken(payload.token)) {
            return Result.failure(
                IllegalArgumentException(
                    "This QR payload contains a Storefront admin key (omnix_sk_...). Generate a Pulse pairing QR code from BackOffice Settings -> Pair Omnix Pulse App.",
                ),
            )
        }
        return Result.success(payload)
    }

    fun importFromPairingPayload(payload: PulsePairingPayload): StorefrontConnectionConfig {
        val cleanUrl = payload.url.trim().removeSuffix("/")
        val id = "store_${cleanUrl.hashCode()}_${payload.name.hashCode()}"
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
