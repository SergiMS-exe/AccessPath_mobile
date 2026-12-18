package org.s3m4su.accesspath.data.auth

import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.s3m4su.accesspath.data.api.AuthApi

private const val KEY_TOKEN = "auth_token"
private const val KEY_REFRESH_TOKEN = "auth_refresh_token"
private const val KEY_USER = "auth_user"

sealed interface AuthState {
    data object Unauthenticated : AuthState
    data class Authenticated(val token: String, val user: AuthUser) : AuthState
}

object AuthRepository {

    @Volatile internal var settingsOverride: Settings? = null
    @Volatile internal var loginOverride: (suspend (String, String) -> Result<LoginResponse>)? = null
    @Volatile internal var registerOverride: (suspend (String, String, String) -> Result<LoginResponse>)? = null

    private val settings: Settings get() = settingsOverride ?: Settings()

    // Lazy con sincronizacion por defecto: el primer acceso crea el StateFlow
    // de forma thread-safe. Se hace lazy para que el primer acceso ocurra
    // DESPUES de que `reset(settings)` haya podido inyectar settingsOverride
    // (en JVM sin Context, Settings() falla si se llama en static init).
    @Volatile
    private var stateLazy: Lazy<MutableStateFlow<AuthState>> =
        lazy { MutableStateFlow(loadInitial()) }

    private fun state0(): MutableStateFlow<AuthState> = stateLazy.value
    val state: StateFlow<AuthState> get() = state0().asStateFlow()

    val token: String?
        get() = (state0().value as? AuthState.Authenticated)?.token

    val refreshToken: String?
        get() = settings.getStringOrNull(KEY_REFRESH_TOKEN)

    suspend fun login(email: String, password: String): Result<Unit> {
        val ov = loginOverride
        val r = if (ov != null) ov(email, password) else AuthApi.login(email, password)
        return r.map { persist(it) }
    }

    suspend fun register(username: String, email: String, password: String): Result<Unit> {
        val ov = registerOverride
        val r = if (ov != null) ov(username, email, password) else AuthApi.register(username, email, password)
        return r.map { persist(it) }
    }

    fun updateTokens(newToken: String, newRefreshToken: String) {
        val user = (state0().value as? AuthState.Authenticated)?.user ?: return
        settings.putString(KEY_TOKEN, newToken)
        settings.putString(KEY_REFRESH_TOKEN, newRefreshToken)
        state0().value = AuthState.Authenticated(newToken, user)
    }

    fun logout() {
        // Logout real: borramos tambien el refresh token para que no quede una
        // credencial de larga duracion en el dispositivo ni pueda reutilizarse
        // tras cerrar sesion.
        settings.remove(KEY_TOKEN)
        settings.remove(KEY_REFRESH_TOKEN)
        settings.remove(KEY_USER)
        state0().value = AuthState.Unauthenticated
    }

    private fun persist(response: LoginResponse) {
        settings.putString(KEY_TOKEN, response.token)
        settings.putString(KEY_REFRESH_TOKEN, response.refreshToken)
        settings.putString(KEY_USER, Json.encodeToString(response.user))
        state0().value = AuthState.Authenticated(response.token, response.user)
    }

    private fun clearSettings() {
        settings.remove(KEY_TOKEN)
        settings.remove(KEY_REFRESH_TOKEN)
        settings.remove(KEY_USER)
    }

    private fun loadInitial(): AuthState {
        val s = settings
        val token = s.getStringOrNull(KEY_TOKEN)
        val userJson = s.getStringOrNull(KEY_USER)
        return if (token != null && userJson != null) {
            try {
                AuthState.Authenticated(token, Json.decodeFromString<AuthUser>(userJson))
            } catch (_: Exception) {
                s.remove(KEY_TOKEN); s.remove(KEY_REFRESH_TOKEN); s.remove(KEY_USER)
                AuthState.Unauthenticated
            }
        } else {
            AuthState.Unauthenticated
        }
    }

    internal fun reset(newSettings: Settings? = null) {
        if (newSettings != null) settingsOverride = newSettings
        loginOverride = null
        registerOverride = null
        newSettings?.let { clearSettings() }
        stateLazy = lazy { MutableStateFlow(loadInitial()) }
    }
}

internal fun setLoginResultForTest(result: Result<LoginResponse>) {
    AuthRepository.loginOverride = { _, _ -> result }
}

internal fun setRegisterResultForTest(result: Result<LoginResponse>) {
    AuthRepository.registerOverride = { _, _, _ -> result }
}
