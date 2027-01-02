package org.s3m4su.accesspath.ui.nearby

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.location.Location
import org.s3m4su.accesspath.map.MapBounds
import org.s3m4su.accesspath.ui.components.AppDrawer
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.components.PlaceList
import org.s3m4su.accesspath.ui.components.SearchBar
import org.s3m4su.accesspath.ui.landing.PlaceFilter
import org.s3m4su.accesspath.ui.landing.applyFilter
import org.s3m4su.accesspath.ui.landing.withFitState
import org.s3m4su.accesspath.ui.theme.AccessPathTheme
import kotlin.math.roundToInt

/**
 * Lista de sitios de la zona visible del mapa ([bounds]) con la misma busqueda
 * y filtros, agrupados por si encajan con la persona cuando hay perfil. Si no
 * hay bounds (restauracion antigua), carga los cercanos a [center].
 */
@Composable
fun NearbyPlacesScreen(
    center: Location,
    onBack: () -> Unit,
    onPlaceSelected: (Place) -> Unit,
    modifier: Modifier = Modifier,
    onDrawerItemSelected: (DrawerMenuItem) -> Unit = {},
    radiusKm: Double = 5.0,
    bounds: MapBounds? = null,
    initialFilter: PlaceFilter = PlaceFilter()
) {
    val colors = AccessPathTheme.colors
    val viewModel: NearbyPlacesViewModel = viewModel(key = "nearby-places") { NearbyPlacesViewModel() }
    val state by viewModel.state.collectAsState()

    val focusManager = LocalFocusManager.current

    var filter by remember { mutableStateOf(initialFilter) }
    var addedPlaces by remember { mutableStateOf<List<Place>>(emptyList()) }
    val listState = rememberLazyListState()
    val serverFilters = remember(filter) { filter.toServerFilters() }

    LaunchedEffect(bounds, center.latitude, center.longitude, radiusKm, serverFilters) {
        if (bounds != null) {
            viewModel.loadArea(bounds, center, serverFilters)
        } else {
            viewModel.load(center.latitude, center.longitude, radiusKm, serverFilters)
        }
    }

    val distances = remember(state.places) {
        state.places.associate { it.place.id to it.distanceKm }
    }

    val allPlaces = remember(state.places, addedPlaces) {
        val loaded = state.places.map { it.place }
        val loadedIds = loaded.map { it.id }.toSet()
        loaded + addedPlaces.filterNot { it.id in loadedIds }
    }

    // Se espera al primer resultado de "Apto para mi" para no pintar una lista
    // suelta y reordenarla en grupos un instante despues.
    LaunchedEffect(state.sort) {
        if (listState.firstVisibleItemIndex > 0) listState.scrollToItem(0)
    }

    val waitingForFit = state.fitLoading && state.fitByPlaceId.isEmpty()
    val loading = state.loading || waitingForFit

    val visiblePlaces = remember(allPlaces, filter, state.fitByPlaceId, waitingForFit, state.sort) {
        if (waitingForFit) {
            emptyList()
        } else {
            // El filtro es el mismo que el del mapa; para ordenar cuenta el
            // estado que ve la persona.
            val personalState = allPlaces.withFitState(state.fitByPlaceId)
                .associate { it.id to it.overallState }
            allPlaces.applyFilter(filter, state.fitByPlaceId)
                .sortedFor(state.sort, distances) { personalState[it.id] ?: it.overallState }
        }
    }

    AppDrawer(
        selectedItem = DrawerMenuItem.EXPLORE,
        onItemSelected = onDrawerItemSelected,
        modifier = modifier
    ) { openDrawer ->
        Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.header)
                    .statusBarsPadding()
                    .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        focusManager.clearFocus()
                        openDrawer()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = "Abrir menú",
                        tint = colors.iconTint
                    )
                }
                SearchBar(
                    query = filter.query,
                    onQueryChange = { filter = filter.copy(query = it) },
                    onMenuClick = {},
                    showMenu = false,
                    outerPadding = PaddingValues(0.dp),
                    modifier = Modifier.weight(1f),
                    filter = filter,
                    onCategoriesChange = { filter = filter.copy(categories = it) },
                    onStatesChange = { filter = filter.copy(states = it) },
                    onCriterionToggle = { token ->
                        val next = if (token in filter.criteria) {
                            filter.criteria - token
                        } else {
                            filter.criteria + token
                        }
                        filter = filter.copy(criteria = next)
                    },
                    onIncludePartialChange = { filter = filter.copy(includePartial = it) },
                    onConfirmedOnlyChange = { filter = filter.copy(confirmedOnly = it) },
                    onOnlyFitChange = { filter = filter.copy(onlyFit = it) },
                    onClearFilters = { filter = filter.cleared() },
                    places = allPlaces,
                    fitByPlaceId = state.fitByPlaceId,
                    placesLoading = loading,
                    morePlaces = bounds == null && !state.endReached,
                    onPlaceSelected = onPlaceSelected,
                    onPlaceAdded = { place ->
                        addedPlaces = addedPlaces.filterNot { it.id == place.id } + place
                        filter = filter.copy(query = "")
                    }
                )
            }

            SortSelector(
                selected = state.sort,
                onSelected = { sort ->
                    viewModel.setSort(sort)
                },
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                PlaceList(
                    places = visiblePlaces,
                    onPlaceClick = onPlaceSelected,
                    modifier = Modifier.fillMaxSize(),
                    loading = loading,
                    error = state.error,
                    onRetry = { viewModel.retry() },
                    listState = listState,
                    onLoadMore = if (bounds == null) {
                        { viewModel.loadMore() }
                    } else {
                        null
                    },
                    loadingMore = state.loadingMore,
                    endReached = state.endReached,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 96.dp
                    ),
                    groupByFit = true,
                    emptyIcon = Icons.Filled.Place,
                    emptyTitle = when {
                        allPlaces.isNotEmpty() || filter.activeCount > 0 -> "Ningún sitio cumple todo"
                        bounds != null -> "No hay sitios en esta zona"
                        else -> "Aún no hay sitios valorados cerca de aquí"
                    },
                    emptyMessage = when {
                        allPlaces.isNotEmpty() || filter.activeCount > 0 ->
                            "Prueba a quitar algún filtro o a buscar otra cosa."
                        bounds != null -> "Mueve el mapa o busca en otra zona."
                        else -> "Busca un sitio que conozcas y cuenta cómo es."
                    },
                    fitForPlace = { place -> state.fitByPlaceId[place.id.toLongOrNull()] },
                    trailing = { place ->
                        distances[place.id]?.let { distanceKm ->
                            Text(
                                text = formatDistanceKm(distanceKm),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        }
                    }
                )

                ExtendedFloatingActionButton(
                    onClick = {
                        focusManager.clearFocus()
                        onBack()
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = 16.dp),
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Map,
                            contentDescription = null
                        )
                    },
                    text = { Text("Ver mapa") }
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
