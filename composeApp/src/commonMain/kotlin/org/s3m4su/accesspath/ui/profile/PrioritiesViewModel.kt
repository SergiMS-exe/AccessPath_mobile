package org.s3m4su.accesspath.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.api.FitApi
import org.s3m4su.accesspath.data.api.PriorityDto

/** Estado de la pantalla "Mis prioridades" (imprescindible / preferible / no me afecta). */
data class PrioritiesUiState(
    val loading: Boolean = true,
    val items: List<PriorityDto> = emptyList(),
    val updating: Set<String> = emptySet(),
    val resetting: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

class PrioritiesViewModel : ViewModel() {

    private val _state = MutableStateFlow(PrioritiesUiState())
    val state: StateFlow<PrioritiesUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            FitApi.priorities()
                .onSuccess { items ->
                    _state.update {
                        it.copy(loading = false, items = items, error = null)
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            loading = false,
                            error = err.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudieron cargar tus prioridades."
                        )
                    }
                }
        }
    }

    /** Cambia la prioridad de un criterio y actualiza su estado al confirmar. */
    fun setLevel(item: PriorityDto, level: String) {
        if (level == item.level) return
        if (item.criterionKey in _state.value.updating) return
        _state.update {
            it.copy(
                updating = it.updating + item.criterionKey,
                error = null,
                message = null
            )
        }
        viewModelScope.launch {
            FitApi.setPriority(item.criterionKey, level)
                .onSuccess {
                    _state.update { current ->
                        current.copy(
                            updating = current.updating - item.criterionKey,
                            items = current.items.map { existing ->
                                if (existing.criterionKey == item.criterionKey) {
                                    existing.copy(
                                        level = level,
                                        custom = level != existing.default
                                    )
                                } else existing
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            updating = it.updating - item.criterionKey,
                            error = err.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudo guardar la prioridad."
                        )
                    }
                }
        }
    }

    /** Restablece las prioridades de serie segun las necesidades del perfil. */
    fun reset() {
        if (_state.value.resetting) return
        _state.update { it.copy(resetting = true, error = null, message = null) }
        viewModelScope.launch {
            FitApi.reset()
                .onSuccess {
                    _state.update { it.copy(resetting = false) }
                    load()
                    _state.update { it.copy(message = "Prioridades restablecidas.") }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            resetting = false,
                            error = err.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudieron restablecer las prioridades."
                        )
                    }
                }
        }
    }

    fun clearError() = _state.update { if (it.error != null) it.copy(error = null) else it }
}
