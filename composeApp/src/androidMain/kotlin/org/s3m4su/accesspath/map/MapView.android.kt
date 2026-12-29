package org.s3m4su.accesspath.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView as MapLibreMapView
import org.maplibre.android.maps.Style
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

// Mismos colores que ACCESSIBILITY_STATE_META.markerHex en AccessPath_web.
private const val MARKER_GREEN = 0xFF34A853.toInt()
private const val MARKER_YELLOW = 0xFFFBBC04.toInt()
private const val MARKER_RED = 0xFFEA4335.toInt()
private const val MARKER_NO_DATA = 0xFF757575.toInt()

// Capas de POIs (iglesias, tiendas, restaurantes, transporte...) que
// sobrecargan el mapa de accesibilidad. Se ocultan tras cargar el estilo.
private val POI_LAYERS_TO_HIDE = listOf(
    "poi_r20",
    "poi_r7",
    "poi_r1",
    "poi_transit",
    "airport"
)

@Composable
actual fun MapViewWithMarkers(
    modifier: Modifier,
    latitude: Double,
    longitude: Double,
    zoom: Float,
    places: List<Place>,
    onPlaceClick: (Place) -> Unit,
    onCameraIdle: ((MapCameraState) -> Unit)?,
    onMapClick: (() -> Unit)?
) {
    val context = LocalContext.current
    val onPlaceClickState = rememberUpdatedState(onPlaceClick)
    val onCameraIdleState = rememberUpdatedState(onCameraIdle)
    val onMapClickState = rememberUpdatedState(onMapClick)
    val placesState = rememberUpdatedState(places)

    val mapState = remember { mutableStateOf<MapLibreMap?>(null) }
    val mapViewState = remember { mutableStateOf<MapLibreMapView?>(null) }
    val styleReady = remember { mutableStateOf(false) }
    val cameraTick = remember { mutableStateOf(0) }
    val handler = remember { Handler(Looper.getMainLooper()) }

    // Pines dibujados en una capa Compose sobre el mapa: mismo dibujo que la
    // web (27 x 43 dp, borde blanco, figura de accesibilidad, color markerHex),
    // sin depender de la API de anotaciones de MapLibre.
    val density = context.resources.displayMetrics.density
    val densityDpi = context.resources.displayMetrics.densityDpi
    val markerBitmaps = remember(density, densityDpi) {
        mapOf(
            AccessibilityState.GREEN to markerBitmap(MARKER_GREEN, density, densityDpi),
            AccessibilityState.YELLOW to markerBitmap(MARKER_YELLOW, density, densityDpi),
            AccessibilityState.RED to markerBitmap(MARKER_RED, density, densityDpi),
            AccessibilityState.NO_DATA to markerBitmap(MARKER_NO_DATA, density, densityDpi)
        )
    }

    val reportCamera = remember {
        Runnable {
            val map = mapState.value ?: return@Runnable
            val bounds = try {
                map.projection.visibleRegion.latLngBounds
            } catch (_: Exception) {
                null
            } ?: return@Runnable
            val target = map.cameraPosition.target ?: return@Runnable
            onCameraIdleState.value?.invoke(
                MapCameraState(
                    bounds = MapBounds(
                        minLat = bounds.getLatSouth(),
                        maxLat = bounds.getLatNorth(),
                        minLng = bounds.getLonWest(),
                        maxLng = bounds.getLonEast()
                    ),
                    latitude = target.latitude,
                    longitude = target.longitude,
                    zoom = map.cameraPosition.zoom.toFloat()
                )
            )
        }
    }

    fun scheduleReport(delayMs: Long) {
        handler.removeCallbacks(reportCamera)
        handler.postDelayed(reportCamera, delayMs)
    }

    DisposableEffect(Unit) {
        onDispose {
            handler.removeCallbacks(reportCamera)
            mapViewState.value?.let { view ->
                view.onPause()
                view.onStop()
                view.onDestroy()
            }
            mapViewState.value = null
            mapState.value = null
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MapLibre.getInstance(ctx)
                MapLibreMapView(ctx).apply {
                    onCreate(null)
                    onStart()
                    onResume()
                    mapViewState.value = this
                    getMapAsync { map ->
                        map.setMinZoomPreference(3.0)
                        map.setMaxZoomPreference(19.0)
                        map.uiSettings.apply {
                            setCompassEnabled(false)
                            setRotateGesturesEnabled(false)
                            setTiltGesturesEnabled(false)
                            setLogoEnabled(false)
                            setAttributionEnabled(false)
                        }
                        map.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(latitude, longitude))
                            .zoom(zoom.toDouble())
                            .build()
                        map.addOnCameraMoveListener { cameraTick.value++ }
                        map.addOnCameraIdleListener {
                            cameraTick.value++
                            scheduleReport(0)
                        }
                        // Un toque sobre un pin abre su ficha; fuera de ellos cierra la ficha.
                        map.addOnMapClickListener { latLng ->
                            val touch = runCatching {
                                map.projection.toScreenLocation(latLng)
                            }.getOrNull()
                            val hit = touch?.let { point ->
                                findPlaceAt(point, placesState.value, map, density)
                            }
                            if (hit != null) {
                                onPlaceClickState.value(hit)
                            } else {
                                onMapClickState.value?.invoke()
                            }
                            true
                        }
                        map.setStyle(
                            Style.Builder().fromUri(MAP_STYLE_URL),
                            Style.OnStyleLoaded { style ->
                                POI_LAYERS_TO_HIDE.forEach { layerId ->
                                    style.removeLayer(layerId)
                                }
                                styleReady.value = true
                                cameraTick.value++
                                scheduleReport(100)
                            }
                        )
                        mapState.value = map
                        scheduleReport(350)
                    }
                }
            }
        )

        // Pines encima del mapa, recolocados en cada movimiento de camara.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val map = mapState.value ?: return@Canvas
            if (!styleReady.value) return@Canvas
            cameraTick.value
            val placesNow = places
            placesNow.forEach { place ->
                val point = runCatching {
                    map.projection.toScreenLocation(LatLng(place.latitude, place.longitude))
                }.getOrNull() ?: return@forEach
                val bitmap = markerBitmaps[place.overallState] ?: return@forEach
                val width = 27f * density
                val height = 43f * density
                drawImage(
                    image = bitmap.asImageBitmap(),
                    topLeft = Offset(point.x - width / 2f, point.y - height)
                )
            }
        }

        Text(
            text = "© OpenFreeMap · © OpenStreetMap contributors",
            style = MaterialTheme.typography.labelSmall,
            color = Color.Black,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 8.dp, bottom = 8.dp)
                .background(Color(0xCCFFFFFF), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }

    // Aplica cambios venidos del ViewModel solo si la camara real difiere.
    LaunchedEffect(mapState.value, latitude, longitude, zoom) {
        val map = mapState.value ?: return@LaunchedEffect
        val target = map.cameraPosition.target
        val currentZoom = map.cameraPosition.zoom
        val centerDiffers = target == null ||
            abs(target.latitude - latitude) > 1e-7 ||
            abs(target.longitude - longitude) > 1e-7
        val zoomDiffers = abs(currentZoom - zoom.toDouble()) > 0.01
        if (centerDiffers || zoomDiffers) {
            map.moveCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(LatLng(latitude, longitude))
                        .zoom(zoom.toDouble())
                        .build()
                )
            )
            scheduleReport(350)
        }
    }
}

/** Devuelve el lugar cuyo pin contiene el punto de pantalla indicado. */
private fun findPlaceAt(
    point: android.graphics.PointF,
    places: List<Place>,
    map: MapLibreMap,
    density: Float
): Place? {
    val pinWidth = 27f * density
    val pinHeight = 43f * density
    val padding = 6f * density
    // Recorre en orden inverso para que el pin dibujado encima gane si se solapan.
    places.asReversed().forEach { place ->
        val projected = runCatching {
            map.projection.toScreenLocation(LatLng(place.latitude, place.longitude))
        }.getOrNull() ?: return@forEach
        val left = projected.x - pinWidth / 2f - padding
        val right = projected.x + pinWidth / 2f + padding
        val top = projected.y - pinHeight - padding
        val bottom = projected.y + padding
        if (point.x in left..right && point.y in top..bottom) {
            return place
        }
    }
    return null
}

/**
 * Pin identico al marcador SVG de la web: 27 x 43 dp, borde blanco de 1.5,
 * circulo blanco con la figura de accesibilidad y color markerHex. La densidad
 * del bitmap se fija a la de la pantalla para que MapLibre lo escale a
 * 27 x 43 dp reales.
 */
private fun markerBitmap(color: Int, density: Float, densityDpi: Int): Bitmap {
    val scale = density.coerceAtLeast(1f)
    val width = (27f * scale).roundToInt().coerceAtLeast(2)
    val height = (43f * scale).roundToInt().coerceAtLeast(4)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bitmap.density = densityDpi
    val canvas = Canvas(bitmap)

    val pin = Path().apply {
        moveTo(13.5f * scale, 1f * scale)
        cubicTo(6.6f * scale, 1f * scale, 1f * scale, 6.6f * scale, 1f * scale, 13.5f * scale)
        cubicTo(1f * scale, 22.9f * scale, 13.5f * scale, 41.2f * scale, 13.5f * scale, 41.2f * scale)
        cubicTo(13.5f * scale, 41.2f * scale, 26f * scale, 22.9f * scale, 26f * scale, 13.5f * scale)
        cubicTo(26f * scale, 6.6f * scale, 20.4f * scale, 1f * scale, 13.5f * scale, 1f * scale)
        close()
    }

    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    canvas.drawPath(pin, fill)

    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * scale
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawPath(pin, border)

    // Circulo blanco con la figura de accesibilidad (svg/marcador-*.svg).
    val whiteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = AndroidColor.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(13.5f * scale, 13.2f * scale, 8.6f * scale, whiteFill)

    val inkColor = AndroidColor.rgb(31, 31, 31)
    val inkFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = inkColor
        style = Paint.Style.FILL
    }
    canvas.drawCircle(13.5f * scale, 8.1f * scale, 1.55f * scale, inkFill)

    val figureStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = inkColor
        style = Paint.Style.STROKE
        strokeWidth = 1.7f * scale
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val figure = Path().apply {
        moveTo(8.8f * scale, 11.2f * scale)
        lineTo(13.5f * scale, 12f * scale)
        lineTo(18.2f * scale, 11.2f * scale)
        moveTo(13.5f * scale, 12f * scale)
        lineTo(13.5f * scale, 14.6f * scale)
        lineTo(11.6f * scale, 18.8f * scale)
        moveTo(13.5f * scale, 14.6f * scale)
        lineTo(15.4f * scale, 18.8f * scale)
    }
    canvas.drawPath(figure, figureStroke)
    return bitmap
}

// Keep the original MapView for backward compatibility
@Composable
actual fun MapView(
    modifier: Modifier,
    latitude: Double,
    longitude: Double,
    zoom: Float
) {
    MapViewWithMarkers(
        modifier = modifier,
        latitude = latitude,
        longitude = longitude,
        zoom = zoom,
        places = emptyList(),
        onPlaceClick = {},
        onCameraIdle = null,
        onMapClick = null
    )
}
