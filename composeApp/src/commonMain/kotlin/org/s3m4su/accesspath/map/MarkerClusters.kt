package org.s3m4su.accesspath.map

import org.s3m4su.accesspath.data.Place
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

/** A partir de este zoom (teselas de 512) ya no se agrupa. */
const val CLUSTER_MAX_ZOOM = 16

/** Distancia en dp por debajo de la cual dos sitios se juntan. */
const val CLUSTER_RADIUS_DP = 56.0

data class MarkerCluster(
    val places: List<Place>,
    val latitude: Double,
    val longitude: Double
)

/** Posicion en dp (Web Mercator) con el mundo entero al zoom dado. */
private fun project(place: Place, zoom: Int): Pair<Double, Double> {
    val size = 512.0 * 2.0.pow(zoom)
    val sin = sin(place.latitude.coerceIn(-85.0, 85.0) * PI / 180.0)
    return Pair(
        (place.longitude + 180.0) / 360.0 * size,
        (0.5 - ln((1 + sin) / (1 - sin)) / (4 * PI)) * size
    )
}

/**
 * Junta los sitios que se pisarian en pantalla. Cada grupo se forma alrededor
 * del primer sitio libre, asi que no cambia al desplazar el mapa, solo al
 * cambiar el zoom. El sitio elegido nunca se esconde en un grupo.
 */
fun clusterPlaces(places: List<Place>, zoom: Float, selectedId: String? = null): List<MarkerCluster> {
    val level = floor(zoom).toInt()
    val groups = mutableListOf<Pair<Pair<Double, Double>, MutableList<Place>>>()
    places.forEach { place ->
        if (place.id == selectedId) return@forEach
        val point = project(place, level)
        val group = if (level >= CLUSTER_MAX_ZOOM) {
            null
        } else {
            groups.firstOrNull { (anchor, _) ->
                hypot(anchor.first - point.first, anchor.second - point.second) < CLUSTER_RADIUS_DP
            }
        }
        if (group != null) group.second.add(place) else groups.add(point to mutableListOf(place))
    }
    // El elegido va al final para dibujarse encima.
    val selected = places.filter { it.id == selectedId }.map { listOf(it) }
    return (groups.map { it.second } + selected).map { items ->
        MarkerCluster(
            places = items,
            latitude = items.sumOf { it.latitude } / items.size,
            longitude = items.sumOf { it.longitude } / items.size
        )
    }
}

/** Primer zoom en el que el grupo se abre; como mucho, el que ya no agrupa. */
fun zoomToSplit(cluster: MarkerCluster, zoom: Float): Float {
    var level = floor(zoom).toInt() + 1
    while (level < CLUSTER_MAX_ZOOM && clusterPlaces(cluster.places, level.toFloat()).size < 2) {
        level++
    }
    return level.toFloat()
}
