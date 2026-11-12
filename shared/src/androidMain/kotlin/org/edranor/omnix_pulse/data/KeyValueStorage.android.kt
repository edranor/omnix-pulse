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

object AndroidStorageContext {
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences("omnix_pulse_prefs", Context.MODE_PRIVATE)
        }
    }

    internal fun getPrefs(): SharedPreferences? = prefs
}

class AndroidKeyValueStorage(private val prefs: SharedPreferences?) : KeyValueStorage {
    override fun getString(key: String, defaultValue: String): String =
        prefs?.getString(key, defaultValue) ?: defaultValue

    override fun putString(key: String, value: String) {
        prefs?.edit()?.putString(key, value)?.apply()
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
