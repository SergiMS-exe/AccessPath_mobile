package org.s3m4su.accesspath.ui.saved

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.api.FitApi
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState

/**
 * Estado de la pantalla de sitios guardados (favoritos).
 *
 * La lista vacia NO es un error: significa que el usuario todavia no ha
 * guardado ningun sitio. El error solo aparece cuando la peticion falla.
 */
data class SavedPlacesUiState(
    val loading: Boolean = true,
    val places: List<Place> = emptyList(),
    val error: String? = null,
    /** Resultado de "Apto para mi" por id de lugar. */
    val fitByPlaceId: Map<Long, FitDto> = emptyMap()
)

/**
 * Vista model de los sitios guardados del usuario.
 *
 * Las tres operaciones (cargar, guardar y quitar) se inyectan por constructor
 * para poder sustituirse en los tests: por defecto delegan en [PlaceApi], que
 * ya expone `savedPlacesOverride` para la carga. Asi el test puede simular
 * tanto la carga como el guardado/quitado sin tocar la capa de red.
 */
class SavedPlacesViewModel(
    private val fetchSavedPlaces: suspend () -> Result<List<Place>> = { PlaceApi.savedPlaces() },
    private val savePlaceCall: suspend (Long) -> Result<Unit> = { PlaceApi.savePlace(it) },
    private val unsavePlaceCall: suspend (Long) -> Result<Unit> = { PlaceApi.unsavePlace(it) }
) : ViewModel() {

    private val _state = MutableStateFlow(SavedPlacesUiState())
    val state: StateFlow<SavedPlacesUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    /**
     * Carga los sitios guardados del usuario (GET /me/saved-places). Es
     * idempotente: se puede volver a llamar para reintentar.
     */
    fun load() {
        loadJob?.cancel()
        _state.update { it.copy(loading = true, error = null) }
        loadJob = viewModelScope.launch {
            fetchSavedPlaces()
                .onSuccess { places ->
                    _state.update { it.copy(loading = false, places = places, error = null) }
                    loadFit(places)
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(
                            loading = false,
                            error = e.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudieron cargar los sitios guardados. Comprueba tu conexion."
                        )
                    }
                }
        }
    }

    private suspend fun loadFit(places: List<Place>) {
        if (AuthRepository.state.value !is AuthState.Authenticated) return
        val ids = places.mapNotNull { it.id.toLongOrNull() }
        if (ids.isEmpty()) return
        FitApi.forPlaces(ids).onSuccess { fits ->
            val byId = fits.mapNotNull { fit -> fit.placeId?.let { it to fit } }.toMap()
            if (byId.isNotEmpty()) {
                _state.update { it.copy(fitByPlaceId = byId) }
            }
        }
    }

    /**
     * Guarda un sitio en los favoritos de forma optimista: la lista se
     * actualiza al instante y, si la API falla, se restaura SOLO la entrada
     * afectada (sin pisar cambios concurrentes de otros sitios).
     */
    fun save(place: Place) {
        val id = place.id.toLongOrNull()
        if (id == null) {
            _state.update { it.copy(error = "No se pudo guardar el sitio.") }
            return
        }
        val snapshot = _state.value.places
        val previousIndex = snapshot.indexOfFirst { it.id == place.id }
        val previousPlace = snapshot.getOrNull(previousIndex)
        _state.update {
            it.copy(
                places = it.places.filterNot { p -> p.id == place.id } + place,
                error = null
            )
        }
        viewModelScope.launch {
            savePlaceCall(id)
                .onFailure { e ->
                    _state.update { current ->
                        val without = current.places.filterNot { p -> p.id == place.id }
                        val restored = if (previousPlace != null) {
                            val idx = previousIndex.coerceIn(0, without.size)
                            without.toMutableList().apply { add(idx, previousPlace) }
                        } else {
                            without
                        }
                        current.copy(
                            places = restored,
                            error = e.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudo guardar el sitio."
                        )
                    }
                }
        }
    }

    /**
     * Quita un sitio de los favoritos de forma optimista: la fila desaparece al
     * instante y, si la API falla, se restaura SOLO la entrada eliminada.
     */
    fun unsave(place: Place) {
        val id = place.id.toLongOrNull()
        if (id == null) {
            _state.update { it.copy(error = "No se pudo quitar el sitio.") }
            return
        }
        val snapshot = _state.value.places
        val previousIndex = snapshot.indexOfFirst { it.id == place.id }
        val previousPlace = snapshot.getOrNull(previousIndex) ?: place
        _state.update {
            it.copy(
                places = it.places.filterNot { p -> p.id == place.id },
                error = null
            )
        }
        viewModelScope.launch {
            unsavePlaceCall(id)
                .onFailure { e ->
                    _state.update { current ->
                        val restored = if (current.places.none { p -> p.id == place.id }) {
                            val list = current.places.toMutableList()
                            val idx = previousIndex.coerceIn(0, list.size)
                            list.add(idx, previousPlace)
                            list
                        } else {
                            current.places
                        }
                        current.copy(
                            places = restored,
                            error = e.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudo quitar el sitio."
                        )
                    }
                }
        }
    }
}
