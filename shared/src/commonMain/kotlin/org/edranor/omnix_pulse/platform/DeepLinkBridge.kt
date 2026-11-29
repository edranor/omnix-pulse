/*
 * Copyright (C) 2026 Robert Scott
 *
 * SPDX-License-Identifier: MPL-2.0
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package org.edranor.omnix_pulse.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object DeepLinkBridge {
    private val _pendingPayload = MutableStateFlow<String?>(null)
    val pendingPayload: StateFlow<String?> = _pendingPayload.asStateFlow()

    fun emit(payload: String) {
        val trimmed = payload.trim()
        if (trimmed.isNotBlank()) {
            _pendingPayload.value = trimmed
        }
    }

    fun consume(expectedPayload: String): Boolean =
        _pendingPayload.compareAndSet(expectedPayload, null)
}
