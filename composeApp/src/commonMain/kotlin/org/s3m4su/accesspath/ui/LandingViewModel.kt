package org.s3m4su.accesspath.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.PlaceCategory
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.data.api.FitApi
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState
import org.s3m4su.accesspath.location.Location
import org.s3m4su.accesspath.location.LocationService
import org.s3m4su.accesspath.map.MapBounds
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.landing.PlaceFilter

/**
 * Estado de la pantalla principal. Sobrevive a la navegacion (Detail/Contribute
 * y vuelta): al volver del detalle no se repite la peticion al backend; el
 * usuario recarga con "Buscar en esta zona" si quiere datos frescos.
 */
data class LandingUiState(
    val places: List<Place> = emptyList(),
    val loadedBounds: MapBounds? = null,
    val mapBounds: MapBounds? = null,
    val mapCenter: Location? = null,
    val zoom: Float = 15f,
    val currentLocation: Location? = null,
    val locationDisabled: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val filter: PlaceFilter = PlaceFilter(),
    val searchActive: Boolean = false,
    val selectedMenuItem: DrawerMenuItem = DrawerMenuItem.HOME,
    val username: String = "",
    // Ids de los sitios guardados por el usuario (para pintar el corazon).
    val savedPlaceIds: Set<String> = emptySet(),
    /** Resultado de "Apto para mi" por id de lugar (solo con perfil vigente). */
    val fitByPlaceId: Map<Long, FitDto> = emptyMap()
)

/** Ubicacion por defecto (centro de Oviedo, Asturias) si no hay GPS/permiso. */
val defaultLocation = Location(43.3619, -5.8494)

class LandingViewModel : ViewModel() {

    private val _state = MutableStateFlow(LandingUiState())
    val state: StateFlow<LandingUiState> = _state.asStateFlow()

    private var fetchJob: Job? = null
    private var fetchGeneration: Int = 0
    private var locationJob: Job? = null
    private val savedToggleGeneration = mutableMapOf<String, Int>()

    // ---------- Mapa: region visible y carga ----------

    /**
     * Actualiza el estado con lo reportado por la camara del mapa. Ademas de
     * la region visible sincroniza centro y zoom para que los botones +/- y
     * "Mi ubicacion" partan de la camara real tras pan/pinch.
     */
    fun onCameraIdle(bounds: MapBounds, center: Location? = null, zoom: Float? = null) {
        _state.update {
            it.copy(
                mapBounds = bounds,
                mapCenter = center ?: it.mapCenter,
                zoom = zoom ?: it.zoom
            )
        }
    }

    /**
     * Carga lugares de la region visible y la marca como cargada. Si ya estaba
     * cargada la misma region, no repite la peticion.
     */
    fun loadArea(bounds: MapBounds) {
        if (_state.value.loadedBounds == bounds) return
        fetchArea(bounds)
    }

    /** Recarga la zona actual aunque sus bounds ya estuvieran cargados. */
    fun refreshArea(bounds: MapBounds? = _state.value.mapBounds) {
        val b = bounds ?: return
        fetchArea(b)
    }

    private fun fetchArea(bounds: MapBounds) {
        fetchJob?.cancel()
        fetchGeneration++
        val gen = fetchGeneration
        val serverFilters = _state.value.filter.toServerFilters()
        _state.update { it.copy(loading = true, error = null, fitByPlaceId = emptyMap()) }
        fetchJob = viewModelScope.launch {
            PlaceApi.mapPins(
                minLat = bounds.minLat,
                maxLat = bounds.maxLat,
                minLng = bounds.minLng,
                maxLng = bounds.maxLng,
                filters = serverFilters
            )
                .onSuccess { pins ->
                    if (gen != fetchGeneration) return@onSuccess
                    _state.update {
                        it.copy(
                            loading = false,
                            places = pins,
                            loadedBounds = bounds,
                            error = null
                        )
                    }
                    loadFit(gen, pins)
                }
                .onFailure { e ->
                    if (gen != fetchGeneration) return@onFailure
                    _state.update {
                        it.copy(
                            loading = false,
                            error = e.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudo cargar la zona."
                        )
                    }
                }
        }
    }

    /** Calcula "Apto para mi" en lote para los pines visibles; si falla, se ignora. */
    private suspend fun loadFit(gen: Int, places: List<Place>) {
        if (AuthRepository.state.value !is AuthState.Authenticated) return
        val ids = places.mapNotNull { it.id.toLongOrNull() }
        if (ids.isEmpty()) return
        FitApi.forPlaces(ids).onSuccess { fits ->
            if (gen != fetchGeneration) return@onSuccess
            val byId = fits.mapNotNull { fit -> fit.placeId?.let { it to fit } }.toMap()
            if (byId.isNotEmpty()) {
                _state.update { it.copy(fitByPlaceId = it.fitByPlaceId + byId) }
            }
        }
    }

    /**
     * Pide permiso y resuelve la ubicacion actual del dispositivo. [requestPermission]
     * se invoca si no hay permiso todavia (null si no hay forma de pedirlo).
     */
    fun refreshLocation(
        service: LocationService,
        requestPermission: (suspend () -> Boolean)?
    ) {
        _state.update { it.copy(locationDisabled = !service.isLocationEnabled()) }
        locationJob?.cancel()
        locationJob = viewModelScope.launch {
            val granted = try {
                service.hasLocationPermission() ||
                    (requestPermission?.let { withTimeoutOrNull(15_000) { it() } } ?: false)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                false
            }
            val loc = if (granted) {
                try {
                    withTimeoutOrNull(10_000) { service.getCurrentLocation() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    null
                }
            } else {
                null
            }
            _state.update {
                it.copy(
                    currentLocation = loc,
                    mapCenter = loc ?: it.currentLocation ?: defaultLocation
                )
            }
        }
    }

    /** Centra el mapa en la ubicacion del dispositivo si la tenemos. */
    fun onMyLocationClick() {
        val loc = _state.value.currentLocation ?: return
        _state.update { it.copy(mapCenter = loc, zoom = 16f) }
    }

    fun onZoomIn() = _state.update { it.copy(zoom = (it.zoom + 1f).coerceAtMost(20f)) }
    fun onZoomOut() = _state.update { it.copy(zoom = (it.zoom - 1f).coerceAtLeast(5f)) }

    /**
     * Bootstrap de entrada: si volvemos del detalle con un lugar seleccionado,
     * centramos en el; si es arranque en frio, pedimos ubicacion.
     */
    fun bootstrap(
        selectedPlace: Place?,
        service: LocationService,
        requestPermission: (suspend () -> Boolean)?
    ) {
        val sp = selectedPlace
        if (sp != null) {
            _state.update { it.copy(mapCenter = Location(sp.latitude, sp.longitude)) }
        } else if (_state.value.mapCenter == null) {
            refreshLocation(service, requestPermission)
        }
    }

    // ---------- Seleccion y busqueda ----------

    fun onPlaceClicked(place: Place) {
        _state.update {
            it.copy(mapCenter = Location(place.latitude, place.longitude))
        }
    }

    fun onPlaceSelectedFromSearch(place: Place) {
        _state.update {
            it.copy(
                mapCenter = Location(place.latitude, place.longitude),
                filter = it.filter.copy(query = "")
            )
        }
    }

    /**
     * Sitio recien importado del catalogo: aun no esta publicado (sin valoracion),
     * asi que no vendra del endpoint del mapa. Lo anadimos localmente para poder
     * seleccionarlo y valorarlo.
     */
    fun onPlaceAdded(place: Place) {
        _state.update {
            it.copy(
                places = it.places.filterNot { p -> p.id == place.id } + place,
                mapCenter = Location(place.latitude, place.longitude),
                filter = it.filter.copy(query = "")
            )
        }
    }

    fun onQueryChange(query: String) =
        _state.update { it.copy(filter = it.filter.copy(query = query)) }

    fun onCategoriesChange(categories: Set<PlaceCategory>) {
        _state.update { it.copy(filter = it.filter.copy(categories = categories)) }
        reloadWithServerFilters()
    }

    fun onStatesChange(states: Set<AccessibilityState>) =
        _state.update { it.copy(filter = it.filter.copy(states = states)) }

    /** Anade o quita un filtro por criterio (el servidor lo aplica en SQL). */
    fun onCriterionToggle(token: String) {
        _state.update { current ->
            val next = current.filter.criteria.toMutableSet().apply {
                if (token in this) remove(token) else add(token)
            }
            current.copy(filter = current.filter.copy(criteria = next))
        }
        reloadWithServerFilters()
    }

    fun onIncludePartialChange(value: Boolean) {
        _state.update { it.copy(filter = it.filter.copy(includePartial = value)) }
        reloadWithServerFilters()
    }

    fun onConfirmedOnlyChange(value: Boolean) {
        _state.update { it.copy(filter = it.filter.copy(confirmedOnly = value)) }
        reloadWithServerFilters()
    }

    fun onClearFilters() {
        _state.update {
            it.copy(
                filter = it.filter.copy(
                    query = "",
                    categories = emptySet(),
                    states = emptySet(),
                    criteria = emptySet(),
                    includePartial = false,
                    confirmedOnly = false
                )
            )
        }
        reloadWithServerFilters()
    }

    /** Recarga la zona visible cuando cambian filtros que aplica el servidor. */
    private fun reloadWithServerFilters() {
        val bounds = _state.value.mapBounds ?: _state.value.loadedBounds ?: return
        fetchArea(bounds)
    }

    fun onSearchActiveChange(active: Boolean) =
        _state.update { it.copy(searchActive = active) }

    // ---------- Sitios guardados ----------

    /**
     * Carga que sitios tiene guardados el usuario. Solo se usan los ids para
     * pintar el corazon de la ficha; el listado completo vive en su pantalla.
     */
    fun loadSavedPlaces() {
        viewModelScope.launch {
            PlaceApi.savedPlaces()
                .onSuccess { places ->
                    _state.update { it.copy(savedPlaceIds = places.map { p -> p.id }.toSet()) }
                }
                // Si falla (sin sesion, red...), no tocamos el estado: la app
                // sigue funcionando, solo no muestra el corazon.
        }
    }

    /**
     * Guarda o quita un sitio de los favoritos. Es optimista: el corazon
     * cambia al instante y, si la API falla, se revierte solo si esta sigue
     * siendo la ultima accion del usuario sobre ese sitio.
     */
    fun toggleSavedPlace(place: Place) {
        val id = place.id
        val idLong = id.toLongOrNull() ?: return
        val wasSaved = _state.value.savedPlaceIds.contains(id)
        val gen = (savedToggleGeneration[id] ?: 0) + 1
        savedToggleGeneration[id] = gen

        _state.update { current ->
            current.copy(
                savedPlaceIds = if (wasSaved) current.savedPlaceIds - id else current.savedPlaceIds + id
            )
        }
        viewModelScope.launch {
            val result = if (wasSaved) PlaceApi.unsavePlace(idLong) else PlaceApi.savePlace(idLong)
            result.onFailure {
                if (savedToggleGeneration[id] != gen) return@onFailure
                _state.update { current ->
                    current.copy(
                        savedPlaceIds = if (wasSaved) {
                            current.savedPlaceIds + id
                        } else {
                            current.savedPlaceIds - id
                        }
                    )
                }
            }
        }
    }

    // ---------- Drawer ----------

    fun onMenuItemSelected(item: DrawerMenuItem) =
        _state.update { it.copy(selectedMenuItem = item) }

    fun onAuthStateChanged(authState: AuthState) {
        val username = (authState as? AuthState.Authenticated)?.user?.username ?: ""
        _state.update {
            it.copy(
                username = username,
                // Al cerrar sesion no dejamos ids de favoritos del usuario anterior.
                savedPlaceIds = if (authState is AuthState.Authenticated) it.savedPlaceIds else emptySet()
            )
        }
    }
}
