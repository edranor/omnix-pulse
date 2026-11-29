/*
 * Copyright (C) 2026 Robert Scott
 *
 * SPDX-License-Identifier: MPL-2.0
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package org.edranor.omnix_pulse.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.edranor.omnix_pulse.formatCurrentClockTime
import kotlin.concurrent.Volatile
import org.edranor.omnix_pulse.data.HealthResponse
import org.edranor.omnix_pulse.data.PulseApiClient
import org.edranor.omnix_pulse.data.PulseConfigRepository
import org.edranor.omnix_pulse.data.PulseHealthClient
import org.edranor.omnix_pulse.data.PulseHttpException
import org.edranor.omnix_pulse.data.PulsePairingPayload
import org.edranor.omnix_pulse.data.StorefrontConnectionConfig
import org.edranor.omnix_pulse.domain.PulseAlert
import org.edranor.omnix_pulse.domain.PulseDiffEngine
import org.edranor.omnix_pulse.platform.DeepLinkBridge

data class PulseUiState(
    val activeConfig: StorefrontConnectionConfig? = null,
    val configs: List<StorefrontConnectionConfig> = emptyList(),
    val isPairingDialogOpen: Boolean = false,
    val pairingError: String? = null,
    val storefrontActionError: String? = null,
    val isRefreshing: Boolean = false,
    val health: HealthResponse? = null,
    val lastPingMs: Long? = null,
    val lastUpdatedText: String? = null,
    val errorMessage: String? = null,
    val alerts: List<PulseAlert> = emptyList(),
    val isAutoPolling: Boolean = true,
    val pollingIntervalSeconds: Int = 15,
    val isTestingConnection: Boolean = false,
    val testFeedback: String? = null,
    val testIsSuccess: Boolean = false,
    val pendingDeepLinkPairing: PulsePairingPayload? = null,
)

class PulseViewModel(
    private val repository: PulseConfigRepository = PulseConfigRepository(),
    private val apiClient: PulseHealthClient = PulseApiClient(),
    private val scopeOverride: CoroutineScope? = null,
) : ViewModel() {

    private val scope: CoroutineScope
        get() = scopeOverride ?: viewModelScope

    private val _uiState = MutableStateFlow(PulseUiState())
    val uiState: StateFlow<PulseUiState> = _uiState.asStateFlow()

    private var previousHealth: HealthResponse? = null
    private var pollingJob: Job? = null
    private var refreshJob: Job? = null
    private var refreshGeneration: Long = 0L
    private var testConnectionJob: Job? = null
    private var testConnectionGeneration: Long = 0L
    private var alertEpoch: Long = 0L
    private var consecutiveFailures = 0
    @Volatile
    private var isAppInForeground: Boolean = true

    init {
        loadData()
        scope.launch {
            DeepLinkBridge.pendingPayload.collect { payload ->
                if (!payload.isNullOrBlank() && DeepLinkBridge.consume(payload)) {
                    val validation = repository.validatePairingPayload(payload)
                    validation.fold(
                        onSuccess = { parsed ->
                            _uiState.update {
                                it.copy(pendingDeepLinkPairing = parsed, pairingError = null)
                            }
                        },
                        onFailure = { error ->
                            _uiState.update {
                                it.copy(
                                    isPairingDialogOpen = true,
                                    pairingError = error.message
                                        ?: "Invalid pairing QR code or link. Scan the QR code from BackOffice Settings -> Pair Omnix Pulse App.",
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    fun loadData() {
        val configs = repository.getConfigs()
        val active = repository.getActiveConfig()
        val interval = repository.getPollingIntervalSeconds()
        val autoPolling = repository.isAutoPollingEnabled()

        _uiState.update { current ->
            current.copy(
                configs = configs,
                activeConfig = active,
                pollingIntervalSeconds = interval,
                isAutoPolling = autoPolling,
                isPairingDialogOpen = active == null,
            )
        }

        if (active != null) {
            refresh(forceRefresh = false)
        }
        startPollingLoop()
    }

    fun isInForeground(): Boolean = isAppInForeground

    internal fun isPollingLoopActive(): Boolean = pollingJob?.isActive == true

    fun setAppForeground(inForeground: Boolean) {
        val wasBackground = !isAppInForeground
        isAppInForeground = inForeground
        if (!inForeground) {
            pollingJob?.cancel()
            pollingJob = null
            return
        }
        if (wasBackground) {
            startPollingLoop()
            val state = _uiState.value
            if (state.isAutoPolling && state.activeConfig != null && !state.isPairingDialogOpen) {
                refresh(forceRefresh = false, isBackground = true)
            }
        }
    }

    private fun startPollingLoop() {
        pollingJob?.cancel()
        pollingJob = null
        if (!isAppInForeground || !_uiState.value.isAutoPolling) return
        pollingJob = scope.launch {
            while (isActive) {
                delay(_uiState.value.pollingIntervalSeconds * 1000L)
                if (isAppInForeground && _uiState.value.isAutoPolling && _uiState.value.activeConfig != null && !_uiState.value.isPairingDialogOpen) {
                    refresh(forceRefresh = false, isBackground = true)
                }
            }
        }
    }

    fun refresh(forceRefresh: Boolean = false, isBackground: Boolean = false) {
        val config = _uiState.value.activeConfig ?: return
        if (isBackground && refreshJob?.isActive == true) {
            return
        }
        if (!isBackground) {
            refreshJob?.cancel()
        }
        val targetConfigId = config.id
        val generation = ++refreshGeneration
        refreshJob = scope.launch {
            if (!isBackground) {
                _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            }

            val result = apiClient.checkHealth(
                baseUrl = config.url,
                token = config.token,
                forceRefresh = forceRefresh,
            )

            result.fold(
                onSuccess = { (response, latencyMs) ->
                    if (generation != refreshGeneration || _uiState.value.activeConfig?.id != targetConfigId) return@fold
                    consecutiveFailures = 0
                    val newAlerts = PulseDiffEngine.computeAlerts(previousHealth, response, now = ++alertEpoch)
                    previousHealth = response

                    val timeStr = formatCurrentTime()
                    _uiState.update { current ->
                        current.copy(
                            isRefreshing = false,
                            health = response,
                            lastPingMs = latencyMs,
                            lastUpdatedText = timeStr,
                            errorMessage = null,
                            alerts = (newAlerts + current.alerts).distinctBy { it.id }.take(10),
                        )
                    }
                },
                onFailure = { error ->
                    if (generation != refreshGeneration || _uiState.value.activeConfig?.id != targetConfigId) return@fold
                    consecutiveFailures++
                    val isAuthError = (error as? PulseHttpException)?.statusCode == 401 ||
                        error.message?.contains("Unauthorized", ignoreCase = true) == true ||
                        error.message?.contains("Storefront API Key", ignoreCase = true) == true
                    // On background wake/poll, don't flash an error banner on a single transient glitch unless authentication failed
                    val shouldShowError = !isBackground || isAuthError || consecutiveFailures >= 2 || _uiState.value.health == null
                    _uiState.update { current ->
                        current.copy(
                            isRefreshing = false,
                            errorMessage = if (shouldShowError) (error.message ?: "Failed to connect to storefront.") else current.errorMessage,
                            lastPingMs = if (shouldShowError) null else current.lastPingMs,
                        )
                    }
                },
            )
        }
    }

    fun openPairingDialog() {
        cancelTestConnection()
        _uiState.update {
            it.copy(
                isPairingDialogOpen = true,
                pairingError = null,
                storefrontActionError = null,
                isTestingConnection = false,
                testFeedback = null,
            )
        }
    }

    fun closePairingDialog() {
        cancelTestConnection()
        _uiState.update {
            it.copy(
                isPairingDialogOpen = false,
                pairingError = null,
                storefrontActionError = null,
                isTestingConnection = false,
                testFeedback = null,
            )
        }
    }

    private fun cancelTestConnection() {
        testConnectionJob?.cancel()
        testConnectionJob = null
        testConnectionGeneration++
    }

    private fun resetActiveSessionState() {
        cancelTestConnection()
        refreshJob?.cancel()
        refreshGeneration++
        previousHealth = null
        consecutiveFailures = 0
    }

    fun saveStorefront(name: String, url: String, token: String) {
        cancelTestConnection()
        if (token.isBlank()) {
            _uiState.update {
                it.copy(
                    isTestingConnection = false,
                    testIsSuccess = false,
                    testFeedback = "Omnix Pulse API Key is required.",
                )
            }
            return
        }
        if (PulseApiClient.isStorefrontAdminToken(token)) {
            _uiState.update {
                it.copy(
                    isTestingConnection = false,
                    testIsSuccess = false,
                    testFeedback = "Storefront API Key (omnix_sk_...) cannot be used in Omnix Pulse. Enter the read-only Omnix Pulse API Key (omnix_pk_...).",
                )
            }
            return
        }
        val cleanUrl = url.trim().removeSuffix("/")
        if (!PulseConfigRepository.isValidStorefrontUrl(cleanUrl)) {
            _uiState.update {
                it.copy(
                    isTestingConnection = false,
                    testIsSuccess = false,
                    testFeedback = PulseConfigRepository.INVALID_STOREFRONT_URL_MESSAGE,
                )
            }
            return
        }
        val id = PulseConfigRepository.storefrontIdForUrl(cleanUrl)
        val config = StorefrontConnectionConfig(
            id = id,
            name = name.ifBlank { "Omnix Storefront" },
            url = cleanUrl,
            token = token.trim(),
            isDefault = true,
        )
        runCatching {
            repository.saveConfig(config)
            repository.setActiveConfigId(config.id)
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isTestingConnection = false,
                    testIsSuccess = false,
                    testFeedback = "Unable to save credentials securely: ${err.message ?: "storage error"}",
                )
            }
            return
        }

        val allConfigs = repository.getConfigs()
        resetActiveSessionState()
        _uiState.update { current ->
            current.copy(
                configs = allConfigs,
                activeConfig = config,
                isPairingDialogOpen = false,
                pairingError = null,
                storefrontActionError = null,
                isTestingConnection = false,
                testFeedback = null,
                isRefreshing = false,
                health = null,
                lastPingMs = null,
                lastUpdatedText = null,
                errorMessage = null,
                alerts = emptyList(),
            )
        }
        refresh(forceRefresh = true)
    }

    fun validateAndImportQrPayload(jsonText: String): String? {
        val validation = repository.validatePairingPayload(jsonText)
        val payload = validation.getOrElse { error ->
            return error.message ?: "Invalid pairing QR code or link. Scan the QR code from BackOffice Settings -> Pair Omnix Pulse App."
        }
        val config = runCatching {
            repository.importFromPairingPayload(payload)
        }.getOrElse { error ->
            return "Unable to save credentials securely: ${error.message ?: "storage error"}"
        }
        val allConfigs = repository.getConfigs()

        resetActiveSessionState()
        _uiState.update { current ->
            current.copy(
                configs = allConfigs,
                activeConfig = config,
                isPairingDialogOpen = false,
                pairingError = null,
                storefrontActionError = null,
                isTestingConnection = false,
                testFeedback = null,
                isRefreshing = false,
                health = null,
                lastPingMs = null,
                lastUpdatedText = null,
                errorMessage = null,
                alerts = emptyList(),
            )
        }
        refresh(forceRefresh = true)
        return null
    }

    fun selectStorefront(id: String) {
        runCatching {
            repository.setActiveConfigId(id)
        }.onFailure { err ->
            _uiState.update {
                it.copy(storefrontActionError = "Unable to update active storefront: ${err.message ?: "storage error"}")
            }
            return
        }
        val active = repository.getActiveConfig()
        resetActiveSessionState()
        _uiState.update { current ->
            current.copy(
                activeConfig = active,
                storefrontActionError = null,
                isTestingConnection = false,
                testFeedback = null,
                isRefreshing = false,
                health = null,
                lastPingMs = null,
                lastUpdatedText = null,
                errorMessage = null,
                alerts = emptyList(),
            )
        }
        refresh(forceRefresh = true)
    }

    fun deleteStorefront(id: String) {
        val previousActiveId = _uiState.value.activeConfig?.id
        runCatching {
            repository.removeConfig(id)
        }.onFailure { err ->
            _uiState.update {
                it.copy(storefrontActionError = "Unable to delete storefront: ${err.message ?: "storage error"}")
            }
            return
        }
        val allConfigs = repository.getConfigs()
        val active = repository.getActiveConfig()
        val activeChanged = previousActiveId != active?.id

        if (activeChanged) {
            resetActiveSessionState()
        }

        _uiState.update { current ->
            if (activeChanged) {
                current.copy(
                    configs = allConfigs,
                    activeConfig = active,
                    storefrontActionError = null,
                    isTestingConnection = false,
                    testFeedback = null,
                    isRefreshing = false,
                    health = null,
                    lastPingMs = null,
                    lastUpdatedText = null,
                    errorMessage = null,
                    alerts = emptyList(),
                )
            } else {
                current.copy(
                    configs = allConfigs,
                    activeConfig = active,
                    storefrontActionError = null,
                )
            }
        }
        if (activeChanged && active != null) {
            refresh(forceRefresh = true)
        }
    }

    fun testConnection(url: String, token: String) {
        testConnectionJob?.cancel()
        val generation = ++testConnectionGeneration
        testConnectionJob = scope.launch {
            _uiState.update { it.copy(isTestingConnection = true, testFeedback = null) }
            val result = apiClient.checkHealth(baseUrl = url, token = token, forceRefresh = false)
            if (generation != testConnectionGeneration) return@launch
            result.fold(
                onSuccess = { (health, latency) ->
                    if (generation != testConnectionGeneration) return@fold
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            testIsSuccess = true,
                            testFeedback = "Connected successfully in ${latency}ms (Status: ${health.healthStatus.uppercase()})",
                        )
                    }
                },
                onFailure = { error ->
                    if (generation != testConnectionGeneration) return@fold
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            testIsSuccess = false,
                            testFeedback = "Connection Failed: ${error.message}",
                        )
                    }
                },
            )
        }
    }

    fun setPollingInterval(seconds: Int) {
        val clamped = PulseConfigRepository.clampPollingIntervalSeconds(seconds)
        repository.setPollingIntervalSeconds(clamped)
        _uiState.update { it.copy(pollingIntervalSeconds = clamped) }
        startPollingLoop()
    }

    fun setAutoPolling(enabled: Boolean) {
        repository.setAutoPollingEnabled(enabled)
        _uiState.update { it.copy(isAutoPolling = enabled) }
        startPollingLoop()
    }

    fun dismissAlert(alertId: String) {
        _uiState.update { current ->
            current.copy(alerts = current.alerts.filterNot { it.id == alertId })
        }
    }

    fun dismissAllAlerts() {
        _uiState.update { current ->
            current.copy(alerts = emptyList())
        }
    }

    fun confirmPendingDeepLinkPairing() {
        val pending = _uiState.value.pendingDeepLinkPairing ?: return
        val config = runCatching {
            repository.importFromPairingPayload(pending)
        }.getOrElse { err ->
            _uiState.update {
                it.copy(
                    pendingDeepLinkPairing = null,
                    isPairingDialogOpen = true,
                    pairingError = "Unable to save credentials securely: ${err.message ?: "storage error"}",
                )
            }
            return
        }
        val allConfigs = repository.getConfigs()

        resetActiveSessionState()
        _uiState.update { current ->
            current.copy(
                configs = allConfigs,
                activeConfig = config,
                pendingDeepLinkPairing = null,
                isPairingDialogOpen = false,
                pairingError = null,
                storefrontActionError = null,
                isTestingConnection = false,
                testFeedback = null,
                isRefreshing = false,
                health = null,
                lastPingMs = null,
                lastUpdatedText = null,
                errorMessage = null,
                alerts = emptyList(),
            )
        }
        refresh(forceRefresh = true)
    }

    fun dismissPendingDeepLinkPairing() {
        _uiState.update { it.copy(pendingDeepLinkPairing = null) }
    }

    private fun formatCurrentTime(): String {
        return formatCurrentClockTime()
    }

    override fun onCleared() {
        pollingJob?.cancel()
        refreshJob?.cancel()
        cancelTestConnection()
        apiClient.close()
        super.onCleared()
    }
}
