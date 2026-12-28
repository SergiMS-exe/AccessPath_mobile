package org.s3m4su.accesspath.map

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

internal var mapsContext: Context? = null

/** Inicializa el contexto usado para abrir Google Maps desde MainActivity. */
fun initGoogleMapsLauncher(context: Context) {
    mapsContext = context.applicationContext
}

actual fun openInGoogleMaps(
    latitude: Double,
    longitude: Double,
    name: String?,
    address: String?
) {
    val context = mapsContext ?: return
    val query = googleMapsPlaceQuery(latitude, longitude, name, address)
    val encodedQuery = encodeUrlQuery(query)

    // geo:0,0?q=<texto> hace que Google Maps busque el sitio por nombre y
    // direccion y abra su ficha (con resenas, fotos, horarios, etc.) en vez
    // de dejar un pin generico en la coordenada. No usa la API de Places.
    val geoUri = Uri.parse("geo:0,0?q=$encodedQuery")
    val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
        setPackage("com.google.android.apps.maps")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    try {
        context.startActivity(mapsIntent)
    } catch (_: ActivityNotFoundException) {
        val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$encodedQuery")
        val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(webIntent)
        } catch (_: ActivityNotFoundException) {
            // Sin Google Maps ni navegador disponible: no hacemos nada.
        }
    }
}
