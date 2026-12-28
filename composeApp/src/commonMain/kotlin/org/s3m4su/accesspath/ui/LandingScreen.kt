package org.s3m4su.accesspath.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.abs
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.location.Location
import org.s3m4su.accesspath.location.createLocationService
import org.s3m4su.accesspath.map.MapBounds
import org.s3m4su.accesspath.map.MapCameraState
import org.s3m4su.accesspath.map.MapViewWithMarkers
import org.s3m4su.accesspath.map.openInGoogleMaps
import org.s3m4su.accesspath.ui.components.DrawerMenu
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.components.MapControlButtons
import org.s3m4su.accesspath.ui.components.MapFab
import org.s3m4su.accesspath.ui.components.PlaceBottomSheet
import org.s3m4su.accesspath.ui.components.SearchBar
import org.s3m4su.accesspath.ui.components.UserProfile
import org.s3m4su.accesspath.ui.landing.applyFilter
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Pantalla principal: mapa + busqueda + menu lateral.
 * [onOpenSettings] abre la pantalla de Configuracion, que es donde viven el
 * perfil de accesibilidad y el modo oscuro/claro. [onOpenProfile] se mantiene
 * para la pantalla de perfil autonomous (el acceso habitual es Configuracion).
 */
@Composable
fun LandingScreen(
    onRequestPermission: (suspend () -> Boolean)? = null,
    selectedPlace: Place? = null,
    onSelectedPlaceChange: (Place?) -> Unit = {},
    onPlaceDetails: (Place) -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenSavedPlaces: () -> Unit = {},
    onOpenNearbyPlaces: (Location) -> Unit = {}
) {
    val viewModel: LandingViewModel = viewModel(key = "landing") { LandingViewModel() }
    val state by viewModel.state.collectAsState()

    // Propaga el username autenticado al estado del VM para la cabecera del drawer.
    val authState by AuthRepository.state.collectAsState()
    LaunchedEffect(authState) { viewModel.onAuthStateChanged(authState) }

    val locationService = remember { createLocationService() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    // Lista visible tras aplicar busqueda + filtros sobre el dataset cargado.
    val visiblePlaces = remember(state.places, state.filter) {
        state.places.applyFilter(state.filter)
    }

    val userProfile = remember(state.username) { UserProfile(name = state.username) }

    // Bootstrap: al volver del detalle centra en selectedPlace; en arranque en
    // frio pide ubicacion. Lo dispara el VM, no la UI.
    LaunchedEffect(Unit) {
        viewModel.bootstrap(selectedPlace, locationService, onRequestPermission)
    }

    // Sitios guardados del usuario (para el corazon de la ficha).
    LaunchedEffect(Unit) { viewModel.loadSavedPlaces() }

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

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DrawerMenu(
                userProfile = userProfile,
                selectedItem = state.selectedMenuItem,
                onItemSelected = { item ->
                    scope.launch { drawerState.close() }
                    // El perfil de accesibilidad y el modo oscuro viven
                    // dentro de Configuracion.
                    when (item) {
                        DrawerMenuItem.SETTINGS -> onOpenSettings()
                        DrawerMenuItem.SAVED_PLACES -> onOpenSavedPlaces()
                        else -> viewModel.onMenuItemSelected(item)
                    }
                },
                onLogout = {
                    scope.launch { drawerState.close() }
                    AuthRepository.logout()
                }
            )
        },
        gesturesEnabled = drawerState.isOpen
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            state.mapCenter?.let { center ->
                MapViewWithMarkers(
                    modifier = Modifier.fillMaxSize(),
                    latitude = center.latitude,
                    longitude = center.longitude,
                    zoom = state.zoom,
                    places = visiblePlaces,
                    onPlaceClick = { place ->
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
                        scope.launch { drawerState.open() }
                    },
                    filter = state.filter,
                    onCategoriesChange = { viewModel.onCategoriesChange(it) },
                    onStatesChange = { viewModel.onStatesChange(it) },
                    onCriterionToggle = { viewModel.onCriterionToggle(it) },
                    onIncludePartialChange = { viewModel.onIncludePartialChange(it) },
                    onConfirmedOnlyChange = { viewModel.onConfirmedOnlyChange(it) },
                    onClearFilters = { viewModel.onClearFilters() },
                    places = state.places,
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
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite },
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
                                text = "La ubicacion esta desactivada. Activala en los ajustes y pulsa recargar.",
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
                                    contentDescription = "Recargar ubicacion",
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
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = AccessPathTheme.colors.primary,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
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
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Buscar en esta zona",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }

            // FAB de sitios cercanos: navega a la pantalla de listado dentro
            // del stack de navegacion. Se oculta con una transicion suave
            // cuando hay un sitio seleccionado para no pisar la modal de abajo.
            AnimatedVisibility(
                visible = selectedPlace == null,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 24.dp),
                enter = fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.85f,
                    animationSpec = tween(220)
                ),
                exit = fadeOut(tween(140)) + scaleOut(
                    targetScale = 0.85f,
                    animationSpec = tween(160)
                )
            ) {
                MapFab(
                    onClick = {
                        focusManager.clearFocus()
                        onOpenNearbyPlaces(state.mapCenter ?: defaultLocation)
                    }
                )
            }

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
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp, bottom = 100.dp)
            )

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
                modifier = Modifier.align(Alignment.BottomCenter),
                label = "placeModal"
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
                }
            }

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