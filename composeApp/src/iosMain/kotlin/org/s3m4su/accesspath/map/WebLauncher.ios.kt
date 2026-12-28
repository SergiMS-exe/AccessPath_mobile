package org.s3m4su.accesspath.map

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual fun openWebUrl(url: String) {
    val nsUrl = NSURL.URLWithString(url) ?: return
    UIApplication.sharedApplication.openURL(
        url = nsUrl,
        options = emptyMap<Any?, Any>(),
        completionHandler = null
    )
}
