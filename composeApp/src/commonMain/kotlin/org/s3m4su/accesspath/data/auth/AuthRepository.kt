package org.s3m4su.accesspath.data.auth

import com.russhwolf.settings.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.s3m4su.accesspath.data.api.AuthApi
import org.s3m4su.accesspath.data.legal.LEGAL_VERSION

private const val KEY_TOKEN = "auth_token"
private const val KEY_REFRESH_TOKEN = "auth_refresh_token"
private const val KEY_USER = "auth_user"

sealed interface AuthState {
    data object Unauthenticated : AuthState
    data class Authenticated(val token: String, val user: AuthUser) : AuthState
}

/**
 * Sesion del usuario. Los tokens y el usuario se guardan en un
 * [SecureStorage] (Keystore en Android, Keychain en iOS). Las instalaciones
 * anteriores guardaban todo en `Settings` en claro: al arrancar se migra una
 * sola vez al almacen seguro y se borra la copia en claro, sin cerrar la sesion.
 */
object AuthRepository {

    @Volatile internal var settingsOverride: Settings? = null
    @Volatile internal var secureOverride: SecureStorage? = null
    @Volatile internal var loginOverride: (suspend (String, String) -> Result<LoginResponse>)? = null
    @Volatile internal var registerOverride: (suspend (String, String, String) -> Result<LoginResponse>)? = null

    /** Revocacion en servidor al cerrar sesion; en tests se sustituye por un no-op. */
    @Volatile internal var revokeOverride: (suspend (String) -> Unit)? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Almacen legado en claro: solo se lee para migrar y se limpia. */
    private val settings: Settings get() = settingsOverride ?: Settings()

    private val platformSecure: SecureStorage by lazy { createPlatformSecureStorage() }
    private val secure: SecureStorage get() = secureOverride ?: platformSecure

    // Lazy con sincronizacion por defecto: el primer acceso crea el StateFlow
    // de forma thread-safe. Se hace lazy para que el primer acceso ocurra
    // DESPUES de que `reset(settings)` haya podido inyectar overrides.
    @Volatile
    private var stateLazy: Lazy<MutableStateFlow<AuthState>> =
        lazy { MutableStateFlow(loadInitial()) }

    private fun state0(): MutableStateFlow<AuthState> = stateLazy.value
    val state: StateFlow<AuthState> get() = state0().asStateFlow()

    val token: String?
        get() = (state0().value as? AuthState.Authenticated)?.token

    val refreshToken: String?
        get() = secure.get(KEY_REFRESH_TOKEN)

    suspend fun login(email: String, password: String): Result<Unit> {
        val ov = loginOverride
        val r = if (ov != null) ov(email, password) else AuthApi.login(email, password)
        return r.map { persist(it) }
    }

    /**
     * Alta con respuesta neutra del servidor (/auth/signup, 202) y despues login
     * con las mismas credenciales. Si el correo ya tenia cuenta con otra
     * contrasena el login falla y se muestra un mensaje generico, sin confirmar
     * si la cuenta existe.
     */
    suspend fun register(
        username: String,
        email: String,
        password: String,
        ageConfirmed: Boolean = true,
        acceptTerms: Boolean = true
    ): Result<Unit> {
        val ov = registerOverride
        if (ov != null) return ov(username, email, password).map { persist(it) }

        AuthApi.signup(SignupRequest(username, email, password, ageConfirmed, acceptTerms, LEGAL_VERSION))
            .onFailure { return Result.failure(it) }
        return AuthApi.login(email, password).fold(
            onSuccess = { Result.success(persist(it)) },
            onFailure = {
                Result.failure(
                    IllegalStateException(
                        "No hemos podido completar el registro. Si ya tienes cuenta, inicia sesión o recupera tu contraseña."
                    )
                )
            }
        )
    }

    fun updateTokens(newToken: String, newRefreshToken: String) {
        val user = (state0().value as? AuthState.Authenticated)?.user ?: return
        secure.put(KEY_TOKEN, newToken)
        secure.put(KEY_REFRESH_TOKEN, newRefreshToken)
        state0().value = AuthState.Authenticated(newToken, user)
    }

    /**
     * Cierra la sesion: borra token, refresh token y usuario del dispositivo y
     * revoca la sesion en el servidor (mejor esfuerzo, sin bloquear la UI).
     */
    fun logout() {
        val refresh = secure.get(KEY_REFRESH_TOKEN)
        clearStored()
        state0().value = AuthState.Unauthenticated
        if (refresh != null) {
            scope.launch {
                val ov = revokeOverride
                if (ov != null) ov(refresh) else AuthApi.logout(refresh)
            }
        }
    }

    /** Cierra todas las sesiones en el servidor y despues la local. */
    suspend fun logoutAll(): Result<Unit> =
        AuthApi.logoutAll().onSuccess {
            clearStored()
            state0().value = AuthState.Unauthenticated
        }

    /** Cambia la contrasena y adopta la sesion nueva que devuelve el servidor. */
    suspend fun changePassword(current: String, next: String): Result<Unit> =
        AuthApi.changePassword(current, next).map { updateTokens(it.token, it.refreshToken) }

    /** Tras borrar la cuenta: limpia todo sin llamar al servidor. */
    fun clearLocalSession() {
        clearStored()
        state0().value = AuthState.Unauthenticated
    }

    private fun persist(response: LoginResponse) {
        secure.put(KEY_TOKEN, response.token)
        secure.put(KEY_REFRESH_TOKEN, response.refreshToken)
        secure.put(KEY_USER, Json.encodeToString(response.user))
        state0().value = AuthState.Authenticated(response.token, response.user)
    }

    private fun clearStored() {
        secure.remove(KEY_TOKEN)
        secure.remove(KEY_REFRESH_TOKEN)
        secure.remove(KEY_USER)
        clearLegacy()
    }

    private fun clearLegacy() {
        val s = settings
        s.remove(KEY_TOKEN)
        s.remove(KEY_REFRESH_TOKEN)
        s.remove(KEY_USER)
    }

    private fun loadInitial(): AuthState {
        migrateLegacyIfNeeded()
        val token = secure.get(KEY_TOKEN)
        val userJson = secure.get(KEY_USER)
        return if (token != null && userJson != null) {
            try {
                AuthState.Authenticated(token, Json.decodeFromString<AuthUser>(userJson))
            } catch (_: Exception) {
                clearStored()
                AuthState.Unauthenticated
            }
        } else {
            AuthState.Unauthenticated
        }
    }

    /**
     * Migra tokens y usuario del almacen en claro al seguro sin cerrar la
     * sesion. Solo actua si el seguro esta vacio; despues borra siempre la copia
     * en claro.
     */
    private fun migrateLegacyIfNeeded() {
        val s = settings
        val legacyToken = s.getStringOrNull(KEY_TOKEN)
        val legacyUser = s.getStringOrNull(KEY_USER)
        if (legacyToken != null && legacyUser != null && secure.get(KEY_TOKEN) == null) {
            secure.put(KEY_TOKEN, legacyToken)
            secure.put(KEY_USER, legacyUser)
            s.getStringOrNull(KEY_REFRESH_TOKEN)?.let { secure.put(KEY_REFRESH_TOKEN, it) }
        }
        clearLegacy()
    }

    internal fun reset(newSettings: Settings? = null, newSecure: SecureStorage? = null) {
        if (newSettings != null) settingsOverride = newSettings
        secureOverride = newSecure ?: if (newSettings != null) InMemorySecureStorage() else secureOverride
        loginOverride = null
        registerOverride = null
        revokeOverride = {}
        stateLazy = lazy { MutableStateFlow(loadInitial()) }
    }
}

internal fun setLoginResultForTest(result: Result<LoginResponse>) {
    AuthRepository.loginOverride = { _, _ -> result }
}

internal fun setRegisterResultForTest(result: Result<LoginResponse>) {
    AuthRepository.registerOverride = { _, _, _ -> result }
}
