package org.s3m4su.accesspath.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.s3m4su.accesspath.data.Place

/** Region visible del mapa, usada para pedir al backend solo los lugares en pantalla. */
data class MapBounds(
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double
)

/** Estado completo de la camara tras moverse: region visible, centro y zoom. */
data class MapCameraState(
    val bounds: MapBounds,
    val latitude: Double,
    val longitude: Double,
    val zoom: Float
)

@Composable
expect fun MapView(
    modifier: Modifier,
    latitude: Double,
    longitude: Double,
    zoom: Float = 15f
)

@Composable
expect fun MapViewWithMarkers(
    modifier: Modifier,
    latitude: Double,
    longitude: Double,
    zoom: Float = 15f,
    places: List<Place>,
    onPlaceClick: (Place) -> Unit,
    // Se invoca cuando la camara deja de moverse, con region, centro y zoom.
    onCameraIdle: ((MapCameraState) -> Unit)? = null,
    // Se invoca al tocar el mapa (tap sin arrastrar).
    onMapClick: (() -> Unit)? = null,
    // Sitio elegido: se dibuja mas grande y nunca dentro de un grupo.
    selectedPlaceId: String? = null,
    // Saca el mapa del recorrido del lector de pantalla (se usa la lista).
    hiddenFromScreenReader: Boolean = false
)
