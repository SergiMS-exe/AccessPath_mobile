package org.s3m4su.accesspath.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.PlaceCategory
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState
import org.s3m4su.accesspath.location.Location
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.place.ContributeEntry

/**
 * Estado del stack de navegacion (el ultimo elemento es la pantalla activa).
 * Aislado de Compose UI para poder probarlo sin montar pantallas.
 */
@Stable
class AppNavigationState(initialScreen: AppScreen) {

    private var screens by mutableStateOf(listOf(initialScreen))

    /** Constructor interno para restaurar el stack guardado por rememberSaveable. */
    internal constructor(stack: List<AppScreen>) : this(stack.first()) {
        require(stack.isNotEmpty()) { "El stack necesita al menos una pantalla" }
        screens = stack
    }

    val stack: List<AppScreen> get() = screens
    val current: AppScreen get() = screens.last()
    val canPop: Boolean get() = screens.size > 1

    /** Apila una pantalla nueva encima de la actual. */
    fun push(screen: AppScreen) {
        screens = screens + screen
    }

    /** Retrocede una pantalla. Si es la raiz no hace nada. */
    fun pop() {
        if (canPop) {
            screens = screens.dropLast(1)
        }
    }

    /** Reemplaza todo el stack (util para flujos de auth y destinos raiz). */
    fun resetTo(vararg screens: AppScreen) {
        require(screens.isNotEmpty()) { "El stack necesita al menos una pantalla" }
        this.screens = screens.toList()
    }

    fun onAuthenticated() {
        resetTo(AppScreen.Landing)
    }

    fun onLoggedOut() {
        resetTo(AppScreen.Auth)
    }

    /**
     * Destinos de nivel superior del drawer: se sustituye el destino actual
     * (sin apilar pantallas) para saltar entre Inicio, Guardados y
     * Configuracion sin tener que volver atras pasando por Inicio.
     */
    fun onDrawerItemSelected(item: DrawerMenuItem) {
        when (item) {
            DrawerMenuItem.HOME -> resetTo(AppScreen.Landing)
            DrawerMenuItem.SAVED_PLACES -> resetTo(AppScreen.Landing, AppScreen.SavedPlaces)
            DrawerMenuItem.SETTINGS -> resetTo(AppScreen.Landing, AppScreen.Settings)
            DrawerMenuItem.MY_REVIEWS -> Unit
        }
    }
}

/**
 * Crea el estado inicial segun la sesion ya restaurada desde Settings,
 * evitando pedir login innecesariamente al volver a la app. Se guarda con
 * rememberSaveable para sobrevivir muerte de proceso/rotacion.
 */
@Composable
fun rememberAppNavigationState(): AppNavigationState =
    rememberSaveable(saver = AppNavigationStateSaver) {
        val initial = if (AuthRepository.state.value is AuthState.Authenticated) {
            AppScreen.Landing
        } else {
            AppScreen.Auth
        }
        AppNavigationState(initial)
    }

// --- Persistencia del stack (rememberSaveable) -----------------------------

@Serializable
private data class NavPlaceSnapshot(
    val id: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val category: String = "OTHER",
    val description: String? = null,
    val overallState: String = "NO_DATA"
)

@Serializable
private data class NavScreenSnapshot(
    val kind: String,
    val place: NavPlaceSnapshot? = null,
    val entry: String? = null,
    val lat: Double? = null,
    val lng: Double? = null
)

private val navJson = Json { ignoreUnknownKeys = true }

private fun Place.toNavSnapshot() = NavPlaceSnapshot(
    id = id,
    name = name,
    address = address,
    latitude = latitude,
    longitude = longitude,
    category = category.name,
    description = description,
    overallState = overallState.name
)

private fun NavPlaceSnapshot.toPlace(): Place = Place(
    id = id,
    name = name,
    address = address,
    latitude = latitude,
    longitude = longitude,
    category = PlaceCategory.entries.firstOrNull { it.name == category } ?: PlaceCategory.OTHER,
    description = description,
    overallState = AccessibilityState.entries.firstOrNull { it.name == overallState }
        ?: AccessibilityState.NO_DATA
)

private fun AppScreen.toNavSnapshot(): NavScreenSnapshot = when (this) {
    AppScreen.Auth -> NavScreenSnapshot("auth")
    AppScreen.Landing -> NavScreenSnapshot("landing")
    AppScreen.Profile -> NavScreenSnapshot("profile")
    AppScreen.Priorities -> NavScreenSnapshot("priorities")
    AppScreen.Settings -> NavScreenSnapshot("settings")
    AppScreen.SavedPlaces -> NavScreenSnapshot("saved")
    is AppScreen.NearbyPlaces -> NavScreenSnapshot(
        kind = "nearby",
        lat = center.latitude,
        lng = center.longitude
    )
    is AppScreen.Detail -> NavScreenSnapshot(kind = "detail", place = place.toNavSnapshot())
    is AppScreen.Contribute -> NavScreenSnapshot(
        kind = "contribute",
        place = place.toNavSnapshot(),
        entry = entry.name
    )
}

private fun NavScreenSnapshot.toAppScreen(): AppScreen? = when (kind) {
    "auth" -> AppScreen.Auth
    "landing" -> AppScreen.Landing
    "profile" -> AppScreen.Profile
    "priorities" -> AppScreen.Priorities
    "settings" -> AppScreen.Settings
    "saved" -> AppScreen.SavedPlaces
    "nearby" -> if (lat != null && lng != null) {
        AppScreen.NearbyPlaces(Location(latitude = lat, longitude = lng))
    } else AppScreen.Landing
    "detail" -> place?.let { AppScreen.Detail(it.toPlace()) } ?: AppScreen.Landing
    "contribute" -> place?.let {
        val parsedEntry = ContributeEntry.entries.firstOrNull { e -> e.name == entry }
            ?: ContributeEntry.Rating
        AppScreen.Contribute(it.toPlace(), parsedEntry)
    } ?: AppScreen.Landing
    else -> null
}

private val AppNavigationStateSaver: Saver<AppNavigationState, String> = Saver(
    save = { state -> navJson.encodeToString(state.stack.map { it.toNavSnapshot() }) },
    restore = { raw ->
        runCatching {
            navJson.decodeFromString<List<NavScreenSnapshot>>(raw)
                .mapNotNull { it.toAppScreen() }
        }.getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?.let { AppNavigationState(it) }
    }
)

/**
 * Si el usuario cierra sesion, resetea el stack a Auth. Se hace como efecto
 * para no mutar estado durante la composicion.
 */
@Composable
fun SyncNavigationWithAuth(nav: AppNavigationState) {
    val authState by AuthRepository.state.collectAsState()
    LaunchedEffect(authState) {
        if (authState is AuthState.Unauthenticated && nav.current != AppScreen.Auth) {
            nav.onLoggedOut()
        }
    }
}
