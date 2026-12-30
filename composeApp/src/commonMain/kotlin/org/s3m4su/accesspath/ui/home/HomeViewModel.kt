package org.s3m4su.accesspath.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.FunctionalNeed
import org.s3m4su.accesspath.data.accessibility.joinNames
import org.s3m4su.accesspath.data.api.FitApi
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.data.api.ProfileApi
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState

private const val HOME_PREVIEW_ITEMS = 3

data class HomeUiState(
    /** Necesidades del perfil; null mientras no se conocen. */
    val needs: List<String>? = null,
    val profileFailed: Boolean = false,
    val savedLoading: Boolean = true,
    /** Primeros sitios guardados (como mucho [HOME_PREVIEW_ITEMS]). */
    val saved: List<Place> = emptyList(),
    val savedError: String? = null,
    val fitByPlaceId: Map<Long, FitDto> = emptyMap()
)

/**
 * Datos de Inicio: que busca la persona segun su perfil y sus primeros sitios
 * guardados. Lo contado sale de MyReviewsStore, que ya es observable.
 */
class HomeViewModel : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var profileJob: Job? = null
    private var savedJob: Job? = null
    private var loadedUserId: Long? = null

    /**
     * Se llama cada vez que se entra en la pantalla: el perfil o los guardados
     * pueden haber cambiado en otra. Lo ya cargado sigue a la vista mientras
     * tanto, salvo que haya cambiado la cuenta.
     */
    fun refresh() {
        val userId = (AuthRepository.state.value as? AuthState.Authenticated)?.user?.id
        if (userId != loadedUserId) {
            loadedUserId = userId
            _state.value = HomeUiState()
        }
        loadProfile()
        loadSaved()
    }

    fun loadProfile() {
        profileJob?.cancel()
        _state.update { it.copy(profileFailed = false) }
        profileJob = viewModelScope.launch {
            ProfileApi.get()
                .onSuccess { profile -> _state.update { it.copy(needs = profile.needs) } }
                .onFailure { _state.update { it.copy(profileFailed = it.needs == null) } }
        }
    }

    fun loadSaved() {
        savedJob?.cancel()
        _state.update { it.copy(savedLoading = true, savedError = null) }
        savedJob = viewModelScope.launch {
            PlaceApi.savedPlaces()
                .onSuccess { places ->
                    val first = places.take(HOME_PREVIEW_ITEMS)
                    _state.update { it.copy(savedLoading = false, saved = first) }
                    loadFit(first)
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(
                            savedLoading = false,
                            savedError = e.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudieron cargar los sitios guardados."
                        )
                    }
                }
        }
    }

    /** Si falla se ignora: la fila muestra entonces el estado general del sitio. */
    private suspend fun loadFit(places: List<Place>) {
        if (AuthRepository.state.value !is AuthState.Authenticated) return
        val ids = places.mapNotNull { it.id.toLongOrNull() }
        if (ids.isEmpty()) return
        FitApi.forPlaces(ids).onSuccess { fits ->
            val byId = fits.mapNotNull { fit -> fit.placeId?.let { it to fit } }.toMap()
            _state.update { it.copy(fitByPlaceId = byId) }
        }
    }
}

/** Titular de Inicio, con la misma redaccion que la web. */
internal fun needSummary(needs: List<String>): String {
    if (needs.isEmpty()) return "Elige tus necesidades para buscar sitios pensados para ti"
    return "Buscamos sitios para ${joinNames(needs.map(::needPhrase))}"
}

private fun needPhrase(key: String): String = when (FunctionalNeed.fromKey(key)) {
    FunctionalNeed.SILLA -> "silla de ruedas"
    FunctionalNeed.MOVILIDAD_REDUCIDA -> "movilidad reducida"
    FunctionalNeed.BAJA_VISION -> "baja visión"
    FunctionalNeed.CEGUERA -> "ceguera"
    FunctionalNeed.AUDITIVA -> "discapacidad auditiva"
    FunctionalNeed.COGNITIVA -> "necesidades cognitivas"
    FunctionalNeed.SENSORIAL -> "sensibilidad sensorial"
    null -> key.replace('_', ' ')
}
