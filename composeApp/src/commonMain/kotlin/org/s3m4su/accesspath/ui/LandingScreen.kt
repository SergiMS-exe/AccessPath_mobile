package org.s3m4su.accesspath.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.abs
import org.s3m4su.accesspath.accessibility.rememberScreenReaderEnabled
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.location.Location
import org.s3m4su.accesspath.location.createLocationService
import org.s3m4su.accesspath.map.MapBounds
import org.s3m4su.accesspath.map.MapCameraState
import org.s3m4su.accesspath.map.MapViewWithMarkers
import org.s3m4su.accesspath.map.openInGoogleMaps
import org.s3m4su.accesspath.ui.components.AppDrawer
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.components.MapControlButtons
import org.s3m4su.accesspath.ui.components.PlaceBottomSheet
import org.s3m4su.accesspath.ui.components.SearchBar
import org.s3m4su.accesspath.ui.landing.PlaceFilter
import org.s3m4su.accesspath.ui.landing.applyFilter
import org.s3m4su.accesspath.ui.landing.withFitState
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/** Radio de las esquinas de la barra inferior y de la ficha. */
private val SheetCorner = 18.dp

/** Alto aproximado del buscador: los controles del mapa no suben hasta el. */
private val SearchBarSpace = 80.dp

/**
 * Mapa: buscador arriba, controles a la derecha y, abajo, la barra "N sitios
 * en esta zona" o la ficha del sitio elegido.
 *
 * El menu lateral avisa por [onDrawerItemSelected]; [onMapCenterChange] informa
 * del centro para que otras pantallas ("Lugares") partan de la misma zona.
 */
@Composable
fun LandingScreen(
    onRequestPermission: (suspend () -> Boolean)? = null,
    selectedPlace: Place? = null,
    onSelectedPlaceChange: (Place?) -> Unit = {},
    onPlaceDetails: (Place) -> Unit = {},
    onOpenNearbyPlaces: (Location, MapBounds?, PlaceFilter) -> Unit = { _, _, _ -> },
    onDrawerItemSelected: (DrawerMenuItem) -> Unit = {},
    onMapCenterChange: (Location) -> Unit = {},
    /** Abre la lista de sitios cercanos a la persona, sin pasar por el mapa. */
    onOpenPlacesAroundMe: (Location, PlaceFilter) -> Unit = { _, _ -> },
    /** True la primera vez: con lector de pantalla se entra directo a la lista. */
    autoOpenList: Boolean = false
) {
    val viewModel: LandingViewModel = viewModel(key = "landing") { LandingViewModel() }
    val state by viewModel.state.collectAsState()

    // Al cambiar la sesion el VM limpia lo que era del usuario anterior.
    val authState by AuthRepository.state.collectAsState()
    LaunchedEffect(authState) { viewModel.onAuthStateChanged(authState) }

    val locationService = remember { createLocationService() }
    val focusManager = LocalFocusManager.current
    val screenReader = rememberScreenReaderEnabled()

    // El mapa no se puede recorrer sin verlo: en cuanto hay ubicacion se abre
    // la lista. Sin ubicacion se queda aqui, que es donde se explica como activarla.
    LaunchedEffect(screenReader, autoOpenList, state.currentLocation) {
        val location = state.currentLocation
        if (screenReader && autoOpenList && selectedPlace == null && location != null) {
            onOpenPlacesAroundMe(location, state.filter)
        }
    }

    // Lista visible tras aplicar busqueda + filtros sobre el dataset cargado.
    val visiblePlaces = remember(state.places, state.filter, state.fitByPlaceId) {
        state.places.applyFilter(state.filter, state.fitByPlaceId)
    }

    // Pines con el mismo color que la ficha: el resultado de "Apto para mi" si
    // lo hay y, si no, el estado general.
    val mapPlaces = remember(visiblePlaces, state.fitByPlaceId) {
        visiblePlaces.withFitState(state.fitByPlaceId)
    }

    // Bootstrap: al volver del detalle centra en selectedPlace; en arranque en
    // frio pide ubicacion. Lo dispara el VM, no la UI.
    LaunchedEffect(Unit) {
        viewModel.bootstrap(selectedPlace, locationService, onRequestPermission)
    }

    // Sitios guardados del usuario (para el marcador de la ficha).
    LaunchedEffect(Unit) { viewModel.loadSavedPlaces() }

    val currentOnMapCenterChange by rememberUpdatedState(onMapCenterChange)
    LaunchedEffect(state.mapCenter) {
        state.mapCenter?.let { currentOnMapCenterChange(it) }
    }

    // Primera carga: en cuanto el mapa reporta su primera region visible.
    LaunchedEffect(state.mapBounds) {
        val b = state.mapBounds
        if (b != null && state.loadedBounds == null) viewModel.loadArea(b)
    }

    // Al volver al mapa (p.ej. tras valorar o cerrar el detalle) recargamos
    // los pines para reflejar estados de accesibilidad actualizados.
    LaunchedEffect(Unit) {
        val b = state.mapBounds
        if (b != null && state.loadedBounds != null) viewModel.refreshArea(b)
    }

    val displayedSelectedPlace = selectedPlace?.let { sp ->
        state.places.firstOrNull { it.id == sp.id } ?: sp
    }

    val showSearchArea = remember(state.mapBounds, state.loadedBounds) {
        val current = state.mapBounds
        val loaded = state.loadedBounds
        current != null && loaded != null && movedEnough(loaded, current)
    }

    // Atras cierra la ficha del lugar antes de salir de la pantalla.
    PlatformBackHandler(enabled = selectedPlace != null) {
        onSelectedPlaceChange(null)
    }

    AppDrawer(
        selectedItem = DrawerMenuItem.EXPLORE,
        onItemSelected = { item ->
            // Ya estamos en el mapa: basta con cerrar el menu.
            if (item != DrawerMenuItem.EXPLORE) onDrawerItemSelected(item)
        }
    ) { openDrawer ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize().background(AccessPathTheme.colors.background)) {
            val screenHeight = maxHeight
            val density = LocalDensity.current
            var barHeight by remember { mutableStateOf(0.dp) }

            state.mapCenter?.let { center ->
                MapViewWithMarkers(
                    // El mapa acaba justo bajo el borde de la barra inferior,
                    // para que no tape la atribucion que lleva en su esquina.
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = (barHeight - 8.dp).coerceAtLeast(0.dp)),
                    latitude = center.latitude,
                    longitude = center.longitude,
                    zoom = state.zoom,
                    places = mapPlaces,
                    selectedPlaceId = selectedPlace?.id,
                    hiddenFromScreenReader = screenReader,
                    onPlaceClick = { pin ->
                        // El pin lleva el estado personal; seleccionamos el original.
                        val place = visiblePlaces.firstOrNull { it.id == pin.id } ?: pin
                        onSelectedPlaceChange(place)
                        viewModel.onPlaceClicked(place)
                    },
                    onCameraIdle = { cam: MapCameraState ->
                        viewModel.onCameraIdle(
                            bounds = cam.bounds,
                            center = Location(cam.latitude, cam.longitude),
                            zoom = cam.zoom
                        )
                    },
                    onMapClick = {
                        if (selectedPlace != null) {
                            onSelectedPlaceChange(null)
                        }
                    }
                )
            }

            // Controles y, debajo, barra o ficha. Al ir en la misma columna
            // los controles suben con la ficha y nada los tapa.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = SearchBarSpace),
                horizontalAlignment = Alignment.End
            ) {
                val controlsGap by animateDpAsState(
                    targetValue = if (selectedPlace != null) {
                        16.dp
                    } else {
                        ((screenHeight - 360.dp) * 0.45f).coerceIn(16.dp, 230.dp)
                    },
                    label = "controlsGap"
                )
                // En una pantalla muy baja (apaisado) no caben con la ficha.
                if (selectedPlace == null || screenHeight >= 560.dp) {
                    MapControlButtons(
                        onMyLocationClick = {
                            focusManager.clearFocus()
                            viewModel.onMyLocationClick()
                        },
                        onZoomInClick = {
                            focusManager.clearFocus()
                            viewModel.onZoomIn()
                        },
                        onZoomOutClick = {
                            focusManager.clearFocus()
                            viewModel.onZoomOut()
                        },
                        modifier = Modifier.padding(end = 12.dp, bottom = controlsGap)
                    )
                }

                AnimatedContent(
                    targetState = displayedSelectedPlace,
                    transitionSpec = {
                        if (targetState != null) {
                            (slideInVertically(
                                animationSpec = tween(300)
                            ) { height -> height } + fadeIn(tween(200))).togetherWith(
                                fadeOut(tween(150))
                            )
                        } else {
                            fadeIn(tween(150)).togetherWith(
                                slideOutVertically(
                                    animationSpec = tween(250)
                                ) { height -> height } + fadeOut(tween(200))
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter,
                    label = "mapBottom",
                    // Si solo cambian los datos del mismo sitio no se anima.
                    contentKey = { it?.id }
                ) { place ->
                    if (place != null) {
                        PlaceBottomSheet(
                            place = place,
                            fit = state.fitByPlaceId[place.id.toLongOrNull()],
                            isSaved = state.savedPlaceIds.contains(place.id),
                            onToggleSaved = { viewModel.toggleSavedPlace(place) },
                            onDismiss = { onSelectedPlaceChange(null) },
                            onDetailsClick = { onPlaceDetails(place) },
                            onNavigateClick = {
                                openInGoogleMaps(place.latitude, place.longitude, place.name, place.address)
                            }
                        )
                    } else {
                        val aroundMe = state.currentLocation.takeIf { screenReader }
                        ZoneBar(
                            text = if (aroundMe != null) {
                                "Sitios cerca de ti"
                            } else {
                                zoneText(state, visiblePlaces.size)
                            },
                            onClick = {
                                focusManager.clearFocus()
                                if (aroundMe != null) {
                                    onOpenPlacesAroundMe(aroundMe, state.filter)
                                } else {
                                    onOpenNearbyPlaces(
                                        state.mapCenter ?: defaultLocation,
                                        state.loadedBounds ?: state.mapBounds,
                                        state.filter
                                    )
                                }
                            },
                            modifier = Modifier.onSizeChanged { size ->
                                barHeight = with(density) { size.height.toDp() }
                            }
                        )
                    }
                }
            }

            if (state.searchActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { focusManager.clearFocus() }
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                SearchBar(
                    query = state.filter.query,
                    onQueryChange = { viewModel.onQueryChange(it) },
                    onMenuClick = {
                        focusManager.clearFocus()
                        openDrawer()
                    },
                    filter = state.filter,
                    onCategoriesChange = { viewModel.onCategoriesChange(it) },
                    onStatesChange = { viewModel.onStatesChange(it) },
                    onCriterionToggle = { viewModel.onCriterionToggle(it) },
                    onIncludePartialChange = { viewModel.onIncludePartialChange(it) },
                    onConfirmedOnlyChange = { viewModel.onConfirmedOnlyChange(it) },
                    onOnlyFitChange = { viewModel.onOnlyFitChange(it) },
                    onClearFilters = { viewModel.onClearFilters() },
                    places = state.places,
                    fitByPlaceId = state.fitByPlaceId,
                    placesLoading = state.loading,
                    onActiveChange = { viewModel.onSearchActiveChange(it) },
                    onPlaceSelected = { place ->
                        onSelectedPlaceChange(place)
                        viewModel.onPlaceSelectedFromSearch(place)
                    },
                    onPlaceAdded = { place ->
                        viewModel.onPlaceAdded(place)
                        onSelectedPlaceChange(place)
                    }
                )

                if (state.locationDisabled) {
                    Card(
                        modifier = Modifier
                            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "La ubicación está desactivada. Actívala en los ajustes y pulsa recargar.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    viewModel.refreshLocation(locationService, onRequestPermission)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Recargar ubicación",
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                // Va dentro de la misma Column que la barra de busqueda para
                // que nunca se solapen, independientemente del alto de esta.
                AnimatedVisibility(
                    visible = showSearchArea,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = AccessPathTheme.colors.surface,
                            border = BorderStroke(1.dp, AccessPathTheme.colors.lineStrong),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(
                                    onClickLabel = "Cargar lugares en esta zona",
                                    role = Role.Button
                                ) {
                                    state.mapBounds?.let { b -> viewModel.loadArea(b) }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    tint = AccessPathTheme.colors.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Buscar en esta zona",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AccessPathTheme.colors.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Texto de la barra inferior. Un fallo o una carga no son "0 sitios". */
private fun zoneText(state: LandingUiState, count: Int): String = when {
    state.places.isEmpty() && state.error != null -> "No se pudo cargar la zona"
    state.loadedBounds == null -> "Buscando sitios…"
    count == 1 -> "1 sitio en esta zona"
    else -> "$count sitios en esta zona"
}

/** Barra inferior del mapa: toda ella es el boton que abre "Lugares". */
@Composable
private fun ZoneBar(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val shape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surface,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .navigationBarsPadding()
                .heightIn(min = 64.dp)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
            Text(
                text = "Ver lista",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.primary
            )
        }
    }
}

/**
 * Decide si la region visible se ha alejado lo suficiente de la ya cargada como
 * para ofrecer recargar. Umbral: 30% del ancho/alto, o un cambio de zoom similar.
 */
private fun movedEnough(loaded: MapBounds, current: MapBounds): Boolean {
    val latSpan = loaded.maxLat - loaded.minLat
    val lngSpan = loaded.maxLng - loaded.minLng
    if (latSpan <= 0.0 || lngSpan <= 0.0) return false

    val loadedCenterLat = (loaded.minLat + loaded.maxLat) / 2
    val loadedCenterLng = (loaded.minLng + loaded.maxLng) / 2
    val currentCenterLat = (current.minLat + current.maxLat) / 2
    val currentCenterLng = (current.minLng + current.maxLng) / 2

    val movedLat = abs(currentCenterLat - loadedCenterLat) > latSpan * 0.3
    val movedLng = abs(currentCenterLng - loadedCenterLng) > lngSpan * 0.3
    val zoomed = abs((current.maxLat - current.minLat) - latSpan) > latSpan * 0.3

    return movedLat || movedLng || zoomed
}
