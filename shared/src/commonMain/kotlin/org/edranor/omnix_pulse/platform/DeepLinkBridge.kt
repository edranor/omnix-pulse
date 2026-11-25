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
