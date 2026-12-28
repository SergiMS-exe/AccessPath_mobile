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
    val error: String? = null
)

/** Carga GET /places/:id (desglose por dimension/criterio + comentarios + fotos). */
class PlaceDetailViewModel : ViewModel() {

    private val _state = MutableStateFlow(PlaceDetailUiState())
    val state: StateFlow<PlaceDetailUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var generation: Int = 0

    fun load(placeId: Long) {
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
                    _state.value = PlaceDetailUiState(
                        loading = false,
                        detail = detail,
                        userNeeds = needs,
                        fit = fit
                    )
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
    }
}
