package org.s3m4su.accesspath.map

import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication

/** NOTA: no compilado en este entorno (sin Xcode); validar en macOS. */
actual fun shareText(title: String, text: String) {
    val root = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return
    val controller = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
    root.presentViewController(controller, animated = true, completion = null)
}
