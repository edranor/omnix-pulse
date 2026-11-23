package org.edranor.omnix_pulse

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.UIKit.UIDevice

class IOSPlatform : Platform {
    override val name: String = UIDevice.currentDevice.systemName() + " " + UIDevice.currentDevice.systemVersion
}

actual fun getPlatform(): Platform = IOSPlatform()

actual fun formatCurrentClockTime(): String =
    NSDateFormatter().apply {
        locale = NSLocale("en_US_POSIX")
        dateFormat = "HH:mm:ss"
    }.stringFromDate(NSDate())