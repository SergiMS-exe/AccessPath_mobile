package org.s3m4su.accesspath.ui.nearby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.NearbyPlace
import org.s3m4su.accesspath.data.api.FitApi
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.NEARBY_PAGE_SIZE
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.data.api.PlaceFilters
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState
import org.s3m4su.accesspath.location.Location
import org.s3m4su.accesspath.map.MapBounds
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Estado de la hoja de sitios cercanos.
 *
 * Solo contiene sitios YA VALORADOS (el backend filtra published = true) y los
 * ordena por distancia. La lista vacia no es un error: significa que todavia
 * nadie ha valorado nada en esa zona.
 */
data class NearbyPlacesUiState(
    val loading: Boolean = false,
    val places: List<NearbyPlace> = emptyList(),
    val loadingMore: Boolean = false,
    val endReached: Boolean = false,
    val error: String? = null,
    /** Resultado de "Apto para mi" por id de lugar (solo si hay perfil vigente). */
    val fitByPlaceId: Map<Long, FitDto> = emptyMap(),
    /** Se esta calculando "Apto para mi" de la ultima pagina. */
    val fitLoading: Boolean = false,
    /** Orden elegido; se conserva al ir a una ficha y volver. */
    val sort: PlaceSort = PlaceSort.DISTANCE
)

/** Parametros de la ultima peticion, para poder reintentar sin repetirlos. */
private data class NearbyRequest(
    val latitude: Double,
    val longitude: Double,
    val radiusKm: Double,
    val filters: PlaceFilters = PlaceFilters.None
)

/** Peticion de los sitios de la zona visible del mapa. */
private data class AreaRequest(
    val bounds: MapBounds,
    val center: Location,
    val filters: PlaceFilters = PlaceFilters.None
)

/**
 * Carga GET /places/nearby: sitios cercanos ya valorados, ordenados por
 * distancia al punto indicado. La lista esta paginada (limit/offset) y la UI
 * pide la siguiente pagina al acercarse al final del scroll.
 */
class NearbyPlacesViewModel : ViewModel() {

    private val _state = MutableStateFlow(NearbyPlacesUiState())
    val state: StateFlow<NearbyPlacesUiState> = _state.asStateFlow()

    private var lastRequest: NearbyRequest? = null
    private var lastArea: AreaRequest? = null
    private var currentFilters: PlaceFilters = PlaceFilters.None
    private var loadJob: Job? = null
    private var nextOffset: Int = 0
    // Generacion para descartar respuestas de una carga anterior (cambio de
    // centro/radio) que lleguen tarde.
    private var generation: Int = 0

    /**
     * Pide la primera pagina de sitios cercanos a ([latitude], [longitude])
     * dentro de un radio de [radiusKm] kilometros. Si el centro cambia, se
     * cancela la peticion anterior y se reinicia la paginacion.
     */
    fun load(
        latitude: Double,
        longitude: Double,
        radiusKm: Double = 5.0,
        filters: PlaceFilters = currentFilters
    ) {
        currentFilters = filters
        val request = NearbyRequest(latitude, longitude, radiusKm, filters)
        lastRequest = request
        lastArea = null
        generation++
        val gen = generation
        loadJob?.cancel()
        nextOffset = 0
        _state.update {
            it.copy(
                loading = true,
                loadingMore = false,
                places = emptyList(),
                endReached = false,
                error = null,
                fitByPlaceId = emptyMap(),
                fitLoading = false
            )
        }
        loadJob = viewModelScope.launch { fetchPage(gen, request, offset = 0, initial = true) }
    }

    /** Carga los sitios de la zona visible del mapa, con su distancia al centro. */
    fun loadArea(
        bounds: MapBounds,
        center: Location,
        filters: PlaceFilters = currentFilters
    ) {
        currentFilters = filters
        val request = AreaRequest(bounds, center, filters)
        lastArea = request
        lastRequest = null
        generation++
        val gen = generation
        loadJob?.cancel()
        nextOffset = 0
        _state.update {
            it.copy(
                loading = true,
                loadingMore = false,
                places = emptyList(),
                endReached = true,
                error = null,
                fitByPlaceId = emptyMap(),
                fitLoading = false
            )
        }
        loadJob = viewModelScope.launch { fetchArea(gen, request) }
    }

    fun setSort(sort: PlaceSort) {
        _state.update { it.copy(sort = sort) }
    }

    /** Aplica nuevos filtros por criterio/categoria y recarga la primera pagina. */
    fun applyFilters(filters: PlaceFilters) {
        if (filters == currentFilters) return
        currentFilters = filters
        lastArea?.let { area ->
            loadArea(area.bounds, area.center, filters)
            return
        }
        val request = lastRequest
        if (request == null) return
        load(request.latitude, request.longitude, request.radiusKm, filters)
    }

    /**
     * Carga la siguiente pagina y la anade a la lista actual. Es idempotente
     * frente a llamadas repetidas mientras ya hay una pagina en curso o se ha
     * alcanzado el final.
     */
    fun loadMore() {
        val request = lastRequest ?: return
        val current = _state.value
        if (current.loading || current.loadingMore || current.endReached || current.error != null) {
            return
        }
        val gen = generation
        val offset = nextOffset
        _state.update { it.copy(loadingMore = true, error = null) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch { fetchPage(gen, request, offset, initial = false) }
    }

    private suspend fun fetchPage(
        gen: Int,
        request: NearbyRequest,
        offset: Int,
        initial: Boolean
    ) {
        val result = PlaceApi.nearby(
            latitude = request.latitude,
            longitude = request.longitude,
            radiusKm = request.radiusKm,
            limit = NEARBY_PAGE_SIZE,
            offset = offset,
            filters = request.filters
        )
        if (gen != generation) return

        result
            .onSuccess { page ->
                nextOffset += page.size
                val fitIds = fitIdsFor(page)
                _state.update { current ->
                    if (initial) {
                        current.copy(
                            loading = false,
                            loadingMore = false,
                            places = page,
                            endReached = page.size < NEARBY_PAGE_SIZE,
                            error = null,
                            fitLoading = fitIds.isNotEmpty()
                        )
                    } else {
                        // Evita ids duplicados (LazyColumn usa el id como key)
                        // si el orden cambia entre paginas.
                        val seen = current.places.map { it.place.id }.toSet()
                        val merged = current.places + page.filterNot { it.place.id in seen }
                        current.copy(
                            loading = false,
                            loadingMore = false,
                            places = merged,
                            endReached = page.size < NEARBY_PAGE_SIZE,
                            error = null,
                            fitLoading = fitIds.isNotEmpty()
                        )
                    }
                }
                // En su propio trabajo: pedir otra pagina cancela loadJob y se
                // perderia el resultado de esta.
                if (fitIds.isNotEmpty()) {
                    viewModelScope.launch { loadFit(gen, fitIds) }
                }
            }
            .onFailure { e ->
                _state.update { current ->
                    current.copy(
                        loading = false,
                        loadingMore = false,
                        error = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "No se pudieron cargar los sitios cercanos. Comprueba tu conexión."
                    )
                }
            }
    }

    private suspend fun fetchArea(gen: Int, request: AreaRequest) {
        val result = PlaceApi.mapPins(
            minLat = request.bounds.minLat,
            maxLat = request.bounds.maxLat,
            minLng = request.bounds.minLng,
            maxLng = request.bounds.maxLng,
            filters = request.filters
        )
        if (gen != generation) return

        result
            .onSuccess { places ->
                val nearby = places.map { place ->
                    NearbyPlace(
                        place = place,
                        distanceKm = distanceKm(
                            request.center.latitude,
                            request.center.longitude,
                            place.latitude,
                            place.longitude
                        )
                    )
                }.sortedBy { it.distanceKm }
                val fitIds = fitIdsFor(nearby)
                _state.update { current ->
                    current.copy(
                        loading = false,
                        loadingMore = false,
                        places = nearby,
                        endReached = true,
                        error = null,
                        fitLoading = fitIds.isNotEmpty()
                    )
                }
                if (fitIds.isNotEmpty()) {
                    viewModelScope.launch { loadFit(gen, fitIds) }
                }
            }
            .onFailure { e ->
                _state.update { current ->
                    current.copy(
                        loading = false,
                        loadingMore = false,
                        error = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "No se pudieron cargar los sitios de esta zona. Comprueba tu conexión."
                    )
                }
            }
    }

    /** Ids a consultar en "Apto para mi"; vacio si no hay sesion. */
    private fun fitIdsFor(page: List<NearbyPlace>): List<Long> {
        if (AuthRepository.state.value !is AuthState.Authenticated) return emptyList()
        return page.mapNotNull { it.place.id.toLongOrNull() }
    }

    /** Calcula "Apto para mi" en lote para una pagina; si falla no afecta a la lista. */
    private suspend fun loadFit(gen: Int, ids: List<Long>) {
        val byId = FitApi.forPlaces(ids).getOrNull().orEmpty()
            .mapNotNull { fit -> fit.placeId?.let { it to fit } }
            .toMap()
        if (gen != generation) return
        _state.update { current ->
            current.copy(
                fitByPlaceId = current.fitByPlaceId + byId,
                fitLoading = false
            )
        }
    }

    /**
     * Reintenta la ultima operacion fallida: la carga inicial si aun no hay
     * sitios, o la siguiente pagina si el fallo fue al paginar.
     */
    fun retry() {
        lastArea?.let { area ->
            loadArea(area.bounds, area.center, area.filters)
            return
        }
        val request = lastRequest ?: return
        if (_state.value.places.isEmpty()) {
            load(request.latitude, request.longitude, request.radiusKm, request.filters)
        } else {
            _state.update { it.copy(error = null) }
            loadMore()
        }
    }
}

/** Distancia en kilometros entre dos puntos (haversine). */
private fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val dLat = (lat2 - lat1) * PI / 180.0
    val dLng = (lng2 - lng1) * PI / 180.0
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(lat1 * PI / 180.0) * cos(lat2 * PI / 180.0) * sin(dLng / 2) * sin(dLng / 2)
    return 2.0 * 6371.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
}
