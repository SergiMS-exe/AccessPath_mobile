package org.s3m4su.accesspath.map

/**
 * Abre Google Maps buscando el sitio por nombre y direccion (para que lleve a
 * la ficha del lugar, no solo a un pin en las coordenadas). Usa el esquema
 * geo:/enlace web de Google Maps, sin llamar a la API de Google Places.
 * Si no hay nombre ni direccion, usa las coordenadas como respaldo.
 */
expect fun openInGoogleMaps(
    latitude: Double,
    longitude: Double,
    name: String? = null,
    address: String? = null
)

/** Texto de busqueda para Google Maps: "Nombre, direccion" o coordenadas. */
internal fun googleMapsPlaceQuery(
    latitude: Double,
    longitude: Double,
    name: String?,
    address: String?
): String {
    val parts = buildList {
        name?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        address?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
    }
    return if (parts.isEmpty()) "$latitude,$longitude" else parts.joinToString(", ")
}

/** Codificacion percent-encoding para parametros de URL (comun a Android/iOS). */
internal fun encodeUrlQuery(value: String): String {
    val allowed = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.~"
    val hex = "0123456789ABCDEF"
    return buildString {
        for (byte in value.encodeToByteArray()) {
            val code = byte.toInt() and 0xFF
            val char = code.toChar()
            if (char in allowed) {
                append(char)
            } else {
                append('%')
                append(hex[code shr 4])
                append(hex[code and 0x0F])
            }
        }
    }
}
