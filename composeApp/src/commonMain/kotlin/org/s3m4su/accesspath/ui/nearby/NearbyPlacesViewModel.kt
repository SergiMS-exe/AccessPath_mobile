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
import org.s3m4su.accesspath.data.api.PlaceApi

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
    val error: String? = null
)

/** Parametros de la ultima peticion, para poder reintentar sin repetirlos. */
private data class NearbyRequest(
    val latitude: Double,
    val longitude: Double,
    val radiusKm: Double
)

/**
 * Carga GET /places/nearby: sitios cercanos ya valorados, ordenados por
 * distancia al punto indicado.
 */
class NearbyPlacesViewModel : ViewModel() {

    private val _state = MutableStateFlow(NearbyPlacesUiState())
    val state: StateFlow<NearbyPlacesUiState> = _state.asStateFlow()

    private var lastRequest: NearbyRequest? = null
    private var loadJob: Job? = null

    /**
     * Pide los sitios cercanos a ([latitude], [longitude]) dentro de un radio
     * de [radiusKm] kilometros. Si el centro cambia mientras se espera la
     * respuesta, la peticion anterior se cancela para que no pise el resultado
     * nuevo.
     */
    fun load(latitude: Double, longitude: Double, radiusKm: Double = 5.0) {
        val request = NearbyRequest(latitude, longitude, radiusKm)
        lastRequest = request
        loadJob?.cancel()
        _state.update { it.copy(loading = true, error = null) }
        loadJob = viewModelScope.launch {
            PlaceApi.nearby(request.latitude, request.longitude, request.radiusKm)
                .onSuccess { places ->
                    _state.update {
                        it.copy(loading = false, places = places, error = null)
                    }
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(
                            loading = false,
                            error = e.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudieron cargar los sitios cercanos. Comprueba tu conexion."
                        )
                    }
                }
        }
    }

    /** Repite la ultima peticion (boton "Reintentar"). */
    fun retry() {
        val request = lastRequest ?: return
        load(request.latitude, request.longitude, request.radiusKm)
    }
}
