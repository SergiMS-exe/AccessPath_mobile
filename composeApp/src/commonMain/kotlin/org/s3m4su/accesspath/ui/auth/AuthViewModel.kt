package org.s3m4su.accesspath.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.auth.AuthRepository

enum class AuthTab { LOGIN, REGISTER }

/**
 * Estado de la pantalla de autenticacion. Todos los campos del formulario viven
 * aqui para sobrevivir recomposiciones y poder ser testeados sin UI.
 */
data class AuthUiState(
    val tab: AuthTab = AuthTab.LOGIN,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val loginEmail: String = "",
    val loginPassword: String = "",
    val regUsername: String = "",
    val regEmail: String = "",
    val regPassword: String = "",
    val regPasswordConfirm: String = "",
    /** Declaracion de edad minima (14 anos). Nunca viene premarcada. */
    val regAgeConfirmed: Boolean = false,
    /** Aceptacion de terminos y politica de privacidad. Nunca premarcada. */
    val regTermsAccepted: Boolean = false,
    /** Mensaje neutro tras pedir la recuperacion de contrasena. */
    val infoMessage: String? = null
)

/** Longitud minima de contrasena para altas y cambios (el login no la exige). */
const val MIN_PASSWORD_LENGTH = 10

/** Eventos one-shot que la UI debe consumir para navegar o mostrar mensajes. */
sealed interface AuthEvent {
    data object Authenticated : AuthEvent
}

class AuthViewModel : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<AuthEvent>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<AuthEvent> = _events.asSharedFlow()

    // ---------- Tab ----------

    fun switchTab(tab: AuthTab) =
        _state.update { it.copy(tab = tab, errorMessage = null, infoMessage = null) }

    // ---------- Cambios en los campos ----------

    fun onLoginEmailChange(value: String) =
        _state.update { it.copy(loginEmail = value, errorMessage = null) }

    fun onLoginPasswordChange(value: String) =
        _state.update { it.copy(loginPassword = value, errorMessage = null) }

    fun onRegUsernameChange(value: String) =
        _state.update { it.copy(regUsername = value, errorMessage = null) }

    fun onRegEmailChange(value: String) =
        _state.update { it.copy(regEmail = value, errorMessage = null) }

    fun onRegPasswordChange(value: String) =
        _state.update { it.copy(regPassword = value, errorMessage = null) }

    fun onRegPasswordConfirmChange(value: String) =
        _state.update { it.copy(regPasswordConfirm = value, errorMessage = null) }

    fun onRegAgeConfirmedChange(value: Boolean) =
        _state.update { it.copy(regAgeConfirmed = value, errorMessage = null) }

    fun onRegTermsAcceptedChange(value: Boolean) =
        _state.update { it.copy(regTermsAccepted = value, errorMessage = null) }

    /**
     * Pide el correo de recuperacion. La respuesta es siempre la misma exista o
     * no la cuenta; el cambio de contrasena se completa en la web con el enlace
     * del correo.
     */
    fun forgotPassword() {
        val email = _state.value.loginEmail.trim()
        if (email.isEmpty() || !email.contains("@")) {
            _state.update { it.copy(errorMessage = "Escribe tu correo electrónico para recuperar la contraseña") }
            return
        }
        if (_state.value.isLoading) return
        _state.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            // El resultado no se distingue: ni fallos de red cambian el mensaje de exito
            // salvo que la peticion ni siquiera llegue (429, sin conexion).
            org.s3m4su.accesspath.data.api.AuthApi.forgotPassword(email).fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            infoMessage = "Si existe una cuenta con ese correo, recibirás un mensaje con instrucciones. " +
                                "Ábrelo y completa el cambio en la web."
                        )
                    }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(isLoading = false, errorMessage = err.message?.takeIf { m -> m.isNotBlank() } ?: "No se pudo enviar la solicitud")
                    }
                }
            )
        }
    }

    // ---------- Validacion local ----------

    private fun validate(current: AuthUiState): String? {
        val email = if (current.tab == AuthTab.LOGIN) current.loginEmail.trim() else current.regEmail.trim()
        val password = if (current.tab == AuthTab.LOGIN) current.loginPassword else current.regPassword
        if (email.isEmpty()) return "Introduce tu email"
        if (!email.contains("@") || email.startsWith("@") || email.endsWith("@")) {
            return "Introduce un email válido"
        }
        if (password.isEmpty()) return "Introduce tu contraseña"
        if (current.tab == AuthTab.REGISTER) {
            if (password.length < MIN_PASSWORD_LENGTH) {
                return "La contraseña debe tener al menos $MIN_PASSWORD_LENGTH caracteres"
            }
            if (password != current.regPasswordConfirm) return "Las contraseñas no coinciden"
            if (!current.regAgeConfirmed || !current.regTermsAccepted) {
                return "Confirma que tienes 14 años o más y que aceptas los términos y la política de privacidad"
            }
        }
        return null
    }

    // ---------- Submit ----------

    fun submit() {
        val current = _state.value
        // Evita dobles envios mientras hay una peticion en curso.
        if (current.isLoading) return

        val validationError = validate(current)
        if (validationError != null) {
            _state.update { it.copy(isLoading = false, errorMessage = validationError) }
            return
        }

        _state.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val result = if (current.tab == AuthTab.LOGIN) {
                AuthRepository.login(current.loginEmail.trim(), current.loginPassword)
            } else {
                AuthRepository.register(
                    current.regUsername.trim(),
                    current.regEmail.trim(),
                    current.regPassword,
                    ageConfirmed = current.regAgeConfirmed,
                    acceptTerms = current.regTermsAccepted
                )
            }
            result.fold(
                onSuccess = {
                    _state.update { it.copy(isLoading = false, errorMessage = null) }
                    _events.tryEmit(AuthEvent.Authenticated)
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "Error desconocido"
                        )
                    }
                }
            )
        }
    }
}
