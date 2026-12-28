package org.s3m4su.accesspath.ui.nearby

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.location.Location
import org.s3m4su.accesspath.ui.components.AppDrawer
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.components.PlaceList
import org.s3m4su.accesspath.ui.components.SearchBar
import org.s3m4su.accesspath.ui.landing.PlaceFilter
import org.s3m4su.accesspath.ui.landing.applyFilter
import org.s3m4su.accesspath.ui.theme.AccessPathTheme
import kotlin.math.roundToInt

/**
 * Pantalla con los sitios cercanos YA VALORADOS alrededor de [center].
 *
 * Se llega desde el FAB del mapa como una vista mas del stack de navegacion
 * (no como hoja modal). Mantiene el mismo formato que el mapa: barra de
 * busqueda con filtros y menu lateral, pero con fondo de listado y sin los
 * botones de accion del mapa (ubicacion y zoom). El FAB inferior con icono de
 * mapa vuelve al mapa.
 */
@Composable
fun NearbyPlacesScreen(
    center: Location,
    onBack: () -> Unit,
    onPlaceSelected: (Place) -> Unit,
    modifier: Modifier = Modifier,
    onDrawerItemSelected: (DrawerMenuItem) -> Unit = {},
    radiusKm: Double = 5.0
) {
    val colors = AccessPathTheme.colors
    val viewModel: NearbyPlacesViewModel = viewModel(key = "nearby-places") { NearbyPlacesViewModel() }
    val state by viewModel.state.collectAsState()

    val focusManager = LocalFocusManager.current

    var filter by remember { mutableStateOf(PlaceFilter()) }
    var addedPlaces by remember { mutableStateOf<List<Place>>(emptyList()) }
    val listState = rememberLazyListState()
    val serverFilters = remember(filter) { filter.toServerFilters() }

    LaunchedEffect(center.latitude, center.longitude, radiusKm, serverFilters) {
        viewModel.load(center.latitude, center.longitude, radiusKm, serverFilters)
    }

    val distances = remember(state.places) {
        state.places.associate { it.place.id to it.distanceKm }
    }

    val allPlaces = remember(state.places, addedPlaces) {
        val loaded = state.places.map { it.place }
        val loadedIds = loaded.map { it.id }.toSet()
        loaded + addedPlaces.filterNot { it.id in loadedIds }
    }

    val visiblePlaces = remember(allPlaces, filter) {
        allPlaces.applyFilter(filter)
    }

    AppDrawer(
        selectedItem = DrawerMenuItem.HOME,
        onItemSelected = onDrawerItemSelected,
        modifier = modifier
    ) { openDrawer ->
        Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                SearchBar(
                    query = filter.query,
                    onQueryChange = { filter = filter.copy(query = it) },
                    onMenuClick = {
                        focusManager.clearFocus()
                        openDrawer()
                    },
                    filter = filter,
                    onCategoriesChange = { filter = filter.copy(categories = it) },
                    onStatesChange = { filter = filter.copy(states = it) },
                    onCriterionToggle = { token ->
                        val next = filter.criteria.toMutableSet().apply {
                            if (token in this) remove(token) else add(token)
                        }
                        filter = filter.copy(criteria = next)
                    },
                    onIncludePartialChange = { filter = filter.copy(includePartial = it) },
                    onConfirmedOnlyChange = { filter = filter.copy(confirmedOnly = it) },
                    onClearFilters = {
                        filter = filter.copy(
                            query = "",
                            categories = emptySet(),
                            states = emptySet(),
                            criteria = emptySet(),
                            includePartial = false,
                            confirmedOnly = false
                        )
                    },
                    places = allPlaces,
                    onPlaceSelected = onPlaceSelected,
                    onPlaceAdded = { place ->
                        addedPlaces = addedPlaces.filterNot { it.id == place.id } + place
                        filter = filter.copy(query = "")
                    }
                )

                Text(
                    text = "Sitios ya valorados en un radio de ${formatDistanceKm(radiusKm)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                PlaceList(
                    places = visiblePlaces,
                    onPlaceClick = onPlaceSelected,
                    modifier = Modifier.weight(1f),
                    loading = state.loading,
                    error = state.error,
                    onRetry = { viewModel.retry() },
                    listState = listState,
                    onLoadMore = { viewModel.loadMore() },
                    loadingMore = state.loadingMore,
                    endReached = state.endReached,
                    emptyIcon = Icons.Filled.NearMe,
                    emptyTitle = if (allPlaces.isNotEmpty()) {
                        "No hay sitios que coincidan con los filtros"
                    } else {
                        "No hay sitios valorados cerca de aqui"
                    },
                    emptyMessage = if (allPlaces.isNotEmpty()) {
                        "Prueba a cambiar la busqueda o los filtros."
                    } else {
                        "En cuanto alguien valore un sitio de esta zona aparecera aqui. " +
                            "Tambien puedes anadir tu propia valoracion desde la ficha del sitio."
                    },
                    fitForPlace = { place -> state.fitByPlaceId[place.id.toLongOrNull()] },
                    trailing = { place ->
                        distances[place.id]?.let { distanceKm ->
                            Text(
                                text = formatDistanceKm(distanceKm),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                )
            }

            // FAB con icono de mapa para volver al mapa.
            FloatingActionButton(
                onClick = {
                    focusManager.clearFocus()
                    onBack()
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 24.dp),
                containerColor = colors.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 4.dp,
                    pressedElevation = 8.dp
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Map,
                    contentDescription = "Volver al mapa"
                )
            }
        }
    }
}

/**
 * Distancia legible en espanol: "350 m" por debajo del kilometro y "1,2 km" a
 * partir de ahi (coma decimal).
 */
fun formatDistanceKm(distanceKm: Double): String {
    if (distanceKm <= 0.0) return "0 m"
    if (distanceKm < 1.0) return "${(distanceKm * 1000).roundToInt()} m"
    val tenths = (distanceKm * 10).roundToInt()
    val whole = tenths / 10
    val decimal = tenths % 10
    return if (decimal == 0) "$whole km" else "$whole,$decimal km"
}
