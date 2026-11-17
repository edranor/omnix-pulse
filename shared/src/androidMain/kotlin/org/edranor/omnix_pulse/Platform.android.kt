package org.edranor.omnix_pulse

import android.os.Build

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

actual fun formatCurrentClockTime(): String =
    java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.UK).format(java.util.Date())