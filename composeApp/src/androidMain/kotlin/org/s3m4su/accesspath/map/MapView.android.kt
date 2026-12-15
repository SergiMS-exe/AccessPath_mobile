package org.s3m4su.accesspath.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView as MapLibreMapView
import org.maplibre.android.maps.Style
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.ui.theme.AccessPathTheme
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

// Capas de POIs (iglesias, tiendas, restaurantes, transporte...) que
// sobrecargan el mapa de accesibilidad. Se ocultan tras cargar el estilo.
private val POI_LAYERS_TO_HIDE = listOf(
    "poi_r20",
    "poi_r7",
    "poi_r1",
    "poi_transit",
    "airport"
)

private data class MarkerColors(
    val green: Int,
    val yellow: Int,
    val red: Int,
    val noData: Int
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
    val themeColors = AccessPathTheme.colors
    val markerColors = remember(
        themeColors.accessVeryEasy,
        themeColors.accessModerate,
        themeColors.accessDifficult,
        themeColors.accessNoData
    ) {
        MarkerColors(
            green = themeColors.accessVeryEasy.toArgb(),
            yellow = themeColors.accessModerate.toArgb(),
            red = themeColors.accessDifficult.toArgb(),
            noData = themeColors.accessNoData.toArgb()
        )
    }

    val onPlaceClickState = rememberUpdatedState(onPlaceClick)
    val onCameraIdleState = rememberUpdatedState(onCameraIdle)
    val onMapClickState = rememberUpdatedState(onMapClick)

    val mapState = remember { mutableStateOf<MapLibreMap?>(null) }
    val mapViewState = remember { mutableStateOf<MapLibreMapView?>(null) }
    val styleReady = remember { mutableStateOf(false) }
    val markerPlaces = remember { mutableMapOf<Long, Place>() }
    val handler = remember { Handler(Looper.getMainLooper()) }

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
                        map.addOnCameraIdleListener { scheduleReport(0) }
                        map.setOnMarkerClickListener { marker ->
                            markerPlaces[marker.id]?.let { place ->
                                onPlaceClickState.value(place)
                                true
                            } ?: false
                        }
                        map.addOnMapClickListener {
                            onMapClickState.value?.invoke()
                            true
                        }
                        map.setStyle(
                            Style.Builder().fromUri(MAP_STYLE_URL),
                            Style.OnStyleLoaded { style ->
                                POI_LAYERS_TO_HIDE.forEach { layerId ->
                                    style.removeLayer(layerId)
                                }
                                styleReady.value = true
                                scheduleReport(100)
                            }
                        )
                        mapState.value = map
                        scheduleReport(350)
                    }
                }
            }
        )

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

    // Sincroniza los marcadores solo cuando cambian los lugares, el tema o el estilo.
    LaunchedEffect(styleReady.value, mapState.value, places, markerColors) {
        val map = mapState.value ?: return@LaunchedEffect
        if (!styleReady.value) return@LaunchedEffect
        syncMarkers(
            context = context,
            map = map,
            places = places,
            colors = markerColors,
            markerPlaces = markerPlaces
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

private fun syncMarkers(
    context: Context,
    map: MapLibreMap,
    places: List<Place>,
    colors: MarkerColors,
    markerPlaces: MutableMap<Long, Place>
) {
    map.removeAnnotations()
    markerPlaces.clear()

    val density = context.resources.displayMetrics.density
    val iconFactory = IconFactory.getInstance(context)
    val icons = AccessibilityState.entries.associateWith { state ->
        val color = when (state) {
            AccessibilityState.GREEN -> colors.green
            AccessibilityState.YELLOW -> colors.yellow
            AccessibilityState.RED -> colors.red
            AccessibilityState.NO_DATA -> colors.noData
        }
        iconFactory.fromBitmap(markerBitmap(color, density))
    }

    places.forEach { place ->
        val marker = map.addMarker(
            MarkerOptions()
                .position(LatLng(place.latitude, place.longitude))
                .title(place.name)
                .snippet(place.address)
                .icon(icons[place.overallState] ?: icons.getValue(AccessibilityState.NO_DATA))
        )
        markerPlaces[marker.id] = place
    }
}

private fun markerBitmap(color: Int, density: Float): Bitmap {
    val size = (22 * density).roundToInt().coerceAtLeast(1)
    val stroke = (2 * density).coerceAtLeast(1f)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val radius = size / 2f
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    canvas.drawCircle(radius, radius, radius, fill)
    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = stroke
    }
    canvas.drawCircle(radius, radius, radius - stroke / 2f, border)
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
