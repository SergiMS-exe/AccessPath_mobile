package org.s3m4su.accesspath.map

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual fun openInGoogleMaps(
    latitude: Double,
    longitude: Double,
    name: String?,
    address: String?
) {
    val query = googleMapsPlaceQuery(latitude, longitude, name, address)
    val urlString = "https://www.google.com/maps/search/?api=1&query=" + encodeUrlQuery(query)
    val url = NSURL.URLWithString(urlString)
    if (url != null) {
        UIApplication.sharedApplication.openURL(
            url = url,
            options = emptyMap<Any?, Any>(),
            completionHandler = null
        )
    }
}
