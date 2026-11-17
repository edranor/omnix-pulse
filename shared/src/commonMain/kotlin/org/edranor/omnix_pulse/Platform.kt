package org.edranor.omnix_pulse

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

expect fun formatCurrentClockTime(): String