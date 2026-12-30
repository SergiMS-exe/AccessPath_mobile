package org.s3m4su.accesspath.ui.place

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.accessibility.PlaceDetail
import org.s3m4su.accesspath.data.api.FitApi
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.data.api.ProfileApi
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState

/** Estado de la pantalla de detalle de un lugar. */
data class PlaceDetailUiState(
    val loading: Boolean = true,
    val detail: PlaceDetail? = null,
    // Necesidades del perfil funcional del usuario, para agrupar el desglose
    // ("para ti" primero). Vacio = sin perfil -> todo es igual de relevante.
    val userNeeds: Set<String> = emptySet(),
    /** Resultado personalizado "Apto para mi"; null si no hay sesion o fallo. */
    val fit: FitDto? = null,
    val error: String? = null,
    /** Guardado en favoritos; null si no hay sesion o aun no se sabe. */
    val isSaved: Boolean? = null,
    /** Aviso breve si no se pudo guardar o quitar de guardados. */
    val savedError: String? = null
)

/** Carga GET /places/:id (desglose por dimension/criterio + comentarios + fotos). */
class PlaceDetailViewModel(
    private val savePlaceCall: suspend (Long) -> Result<Unit> = { PlaceApi.savePlace(it) },
    private val unsavePlaceCall: suspend (Long) -> Result<Unit> = { PlaceApi.unsavePlace(it) }
) : ViewModel() {

    private val _state = MutableStateFlow(PlaceDetailUiState())
    val state: StateFlow<PlaceDetailUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var savedJob: Job? = null
    private var toggleJob: Job? = null
    private var generation: Int = 0
    private var currentPlaceId: Long? = null

    fun load(placeId: Long) {
        currentPlaceId = placeId
        loadJob?.cancel()
        generation++
        val gen = generation
        _state.update { it.copy(loading = true, error = null) }
        loadJob = viewModelScope.launch {
            // El perfil es opcional: si falla (sin red, sin perfil), seguimos sin el.
            val needs = ProfileApi.get().getOrNull()?.needs?.toSet() ?: emptySet()
            val fit = if (AuthRepository.state.value is AuthState.Authenticated) {
                FitApi.forPlace(placeId).getOrNull()
            } else {
                null
            }
            PlaceApi.detail(placeId)
                .onSuccess { detail ->
                    if (gen != generation) return@onSuccess
                    _state.update {
                        it.copy(
                            loading = false,
                            detail = detail,
                            userNeeds = needs,
                            fit = fit,
                            error = null
                        )
                    }
                }
                .onFailure {
                    if (gen != generation) return@onFailure
                    _state.update {
                        it.copy(
                            loading = false,
                            userNeeds = needs,
                            fit = fit,
                            error = "No se pudo cargar el detalle. Comprueba tu conexión."
                        )
                    }
                }
        }
        loadSaved(placeId)
    }

    /** Averigua si el sitio esta en favoritos. Sin sesion o sin red, no se ofrece. */
    private fun loadSaved(placeId: Long) {
        savedJob?.cancel()
        if (AuthRepository.state.value !is AuthState.Authenticated) {
            _state.update { it.copy(isSaved = null) }
            return
        }
        savedJob = viewModelScope.launch {
            PlaceApi.savedPlaces().onSuccess { places ->
                _state.update { it.copy(isSaved = places.any { p -> p.id == placeId.toString() }) }
            }
        }
    }

    /**
     * Guarda o quita el sitio de favoritos de forma optimista: el icono cambia
     * al instante y vuelve atras si la API falla.
     */
    fun toggleSaved() {
        val placeId = currentPlaceId ?: return
        val before = _state.value.isSaved ?: return
        if (toggleJob?.isActive == true) return
        // Una carga en curso traeria el valor anterior al toque.
        savedJob?.cancel()
        _state.update { it.copy(isSaved = !before, savedError = null) }
        toggleJob = viewModelScope.launch {
            val result = if (before) unsavePlaceCall(placeId) else savePlaceCall(placeId)
            result.onFailure {
                _state.update {
                    it.copy(
                        isSaved = before,
                        savedError = if (before) "No se pudo quitar de guardados."
                        else "No se pudo guardar el sitio."
                    )
                }
            }
        }
    }

    fun clearSavedError() = _state.update { it.copy(savedError = null) }
}
