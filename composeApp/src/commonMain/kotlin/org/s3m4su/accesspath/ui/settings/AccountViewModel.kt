package org.s3m4su.accesspath.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.api.AccountApi
import org.s3m4su.accesspath.data.api.BlockedUserDto
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.reviews.MyReviewsStore
import org.s3m4su.accesspath.ui.auth.MIN_PASSWORD_LENGTH

/** Estado de las acciones de cuenta en Ajustes. */
data class AccountUiState(
    val busy: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    /** JSON listo para compartir tras pedir la exportacion. */
    val exportReady: String? = null,
    val blockedUsers: List<BlockedUserDto> = emptyList(),
    val blockedLoading: Boolean = false,
    val unblockingIds: Set<Long> = emptySet()
)

class AccountViewModel : ViewModel() {

    private val _state = MutableStateFlow(AccountUiState())
    val state: StateFlow<AccountUiState> = _state.asStateFlow()

    fun clearMessages() = _state.update { it.copy(message = null, error = null) }

    /** Carga la lista de usuarios bloqueados (GET /me/blocks). */
    fun loadBlocked() {
        if (_state.value.blockedLoading) return
        _state.update { it.copy(blockedLoading = true, error = null, message = null) }
        viewModelScope.launch {
            AccountApi.listBlocks().fold(
                onSuccess = { users ->
                    _state.update { it.copy(blockedLoading = false, blockedUsers = users) }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            blockedLoading = false,
                            error = err.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudieron cargar los usuarios bloqueados."
                        )
                    }
                }
            )
        }
    }

    /** Desbloquea a un usuario y lo quita de la lista al confirmar. */
    fun unblock(userId: Long) {
        if (userId in _state.value.unblockingIds) return
        _state.update {
            it.copy(
                unblockingIds = it.unblockingIds + userId,
                error = null,
                message = null
            )
        }
        viewModelScope.launch {
            AccountApi.unblock(userId).fold(
                onSuccess = {
                    _state.update { current ->
                        current.copy(
                            unblockingIds = current.unblockingIds - userId,
                            blockedUsers = current.blockedUsers.filterNot { it.userId == userId },
                            message = "Usuario desbloqueado."
                        )
                    }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            unblockingIds = it.unblockingIds - userId,
                            error = err.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudo desbloquear al usuario."
                        )
                    }
                }
            )
        }
    }

    fun consumeExport() = _state.update { it.copy(exportReady = null) }

    /** Elimina la cuenta tras confirmar la contrasena; limpia la sesion local. */
    fun deleteAccount(password: String) {
        if (_state.value.busy) return
        if (password.isEmpty()) {
            _state.update { it.copy(error = "Escribe tu contraseña para confirmar") }
            return
        }
        _state.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            AccountApi.deleteAccount(password).fold(
                onSuccess = {
                    // Antes de cerrar la sesion: el historial se guarda por usuario.
                    // Un fallo del almacen local no debe impedir el cierre.
                    runCatching { MyReviewsStore.clear() }
                    AuthRepository.clearLocalSession()
                    _state.update { it.copy(busy = false) }
                },
                onFailure = { err ->
                    _state.update { it.copy(busy = false, error = err.message ?: "No se pudo borrar la cuenta") }
                }
            )
        }
    }

    fun requestExport() {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            AccountApi.exportData().fold(
                onSuccess = { json -> _state.update { it.copy(busy = false, exportReady = json) } },
                onFailure = { err ->
                    _state.update { it.copy(busy = false, error = err.message ?: "No se pudieron exportar los datos") }
                }
            )
        }
    }

    fun changePassword(current: String, next: String, confirm: String) {
        if (_state.value.busy) return
        val problem = when {
            current.isEmpty() -> "Escribe tu contraseña actual"
            next.length < MIN_PASSWORD_LENGTH -> "La contraseña nueva debe tener al menos $MIN_PASSWORD_LENGTH caracteres"
            next != confirm -> "Las contraseñas nuevas no coinciden"
            else -> null
        }
        if (problem != null) {
            _state.update { it.copy(error = problem, message = null) }
            return
        }
        _state.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            AuthRepository.changePassword(current, next).fold(
                onSuccess = {
                    _state.update { it.copy(busy = false, message = "Contraseña cambiada. Se han cerrado tus sesiones en otros dispositivos.") }
                },
                onFailure = { err ->
                    _state.update { it.copy(busy = false, error = err.message ?: "No se pudo cambiar la contraseña") }
                }
            )
        }
    }

    fun logoutAll() {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            AuthRepository.logoutAll().onFailure { err ->
                _state.update { it.copy(busy = false, error = err.message ?: "No se pudieron cerrar las sesiones") }
            }.onSuccess {
                _state.update { it.copy(busy = false) }
            }
        }
    }
}
