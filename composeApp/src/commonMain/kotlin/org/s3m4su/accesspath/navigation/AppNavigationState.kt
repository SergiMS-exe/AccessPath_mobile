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
import org.s3m4su.accesspath.data.reviews.MyReviewsStore
import org.s3m4su.accesspath.location.Location
import org.s3m4su.accesspath.map.MapBounds
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.defaultLocation
import org.s3m4su.accesspath.ui.landing.PlaceFilter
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

    /**
     * Ultimo centro conocido del mapa: "Lugares" lista lo que hay a su
     * alrededor. No se persiste; el mapa lo vuelve a comunicar al abrirse.
     */
    var mapCenter: Location by mutableStateOf(defaultLocation)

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
     * (sin apilar pantallas) para saltar entre ellos. El mapa queda siempre
     * debajo, asi que "atras" vuelve a el.
     */
    fun onDrawerItemSelected(item: DrawerMenuItem) {
        when (item) {
            DrawerMenuItem.EXPLORE -> resetTo(AppScreen.Landing)
            DrawerMenuItem.SAVED_PLACES -> resetTo(AppScreen.Landing, AppScreen.SavedPlaces)
            DrawerMenuItem.MY_REVIEWS -> resetTo(AppScreen.Landing, AppScreen.MyReviews)
            DrawerMenuItem.SETTINGS -> resetTo(AppScreen.Landing, AppScreen.Settings)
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
private data class NavBoundsSnapshot(
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double
)

@Serializable
private data class NavFilterSnapshot(
    val query: String = "",
    val categories: List<String> = emptyList(),
    val states: List<String> = emptyList(),
    val criteria: List<String> = emptyList(),
    val includePartial: Boolean = false,
    val confirmedOnly: Boolean = false,
    val onlyFit: Boolean = false
)

@Serializable
private data class NavScreenSnapshot(
    val kind: String,
    val place: NavPlaceSnapshot? = null,
    val entry: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val bounds: NavBoundsSnapshot? = null,
    val filter: NavFilterSnapshot? = null
)

private val navJson = Json { ignoreUnknownKeys = true }

private fun PlaceFilter.toNavSnapshot() = NavFilterSnapshot(
    query = query,
    categories = categories.map { it.name },
    states = states.map { it.name },
    criteria = criteria.toList(),
    includePartial = includePartial,
    confirmedOnly = confirmedOnly,
    onlyFit = onlyFit
)

private fun NavFilterSnapshot.toPlaceFilter() = PlaceFilter(
    query = query,
    categories = categories.mapNotNull { name ->
        PlaceCategory.entries.firstOrNull { it.name == name }
    }.toSet(),
    states = states.mapNotNull { name ->
        AccessibilityState.entries.firstOrNull { it.name == name }
    }.toSet(),
    criteria = criteria.toSet(),
    includePartial = includePartial,
    confirmedOnly = confirmedOnly,
    onlyFit = onlyFit
)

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
    AppScreen.Home -> NavScreenSnapshot("home")
    AppScreen.MyReviews -> NavScreenSnapshot("reviews")
    is AppScreen.NearbyPlaces -> NavScreenSnapshot(
        kind = "nearby",
        lat = center.latitude,
        lng = center.longitude,
        bounds = bounds?.let {
            NavBoundsSnapshot(it.minLat, it.maxLat, it.minLng, it.maxLng)
        },
        filter = filter.toNavSnapshot()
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
    "home" -> AppScreen.Home
    "reviews" -> AppScreen.MyReviews
    "nearby" -> if (lat != null && lng != null) {
        AppScreen.NearbyPlaces(
            center = Location(latitude = lat, longitude = lng),
            bounds = bounds?.let { MapBounds(it.minLat, it.maxLat, it.minLng, it.maxLng) },
            filter = filter?.toPlaceFilter() ?: PlaceFilter()
        )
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
 * Si el usuario cierra sesion, resetea el stack a Auth. Tambien carga el
 * historial de valoraciones de la cuenta activa. Se hace como efecto para no
 * mutar estado durante la composicion.
 */
@Composable
fun SyncNavigationWithAuth(nav: AppNavigationState) {
    val authState by AuthRepository.state.collectAsState()
    LaunchedEffect(authState) {
        MyReviewsStore.refresh()
        if (authState is AuthState.Unauthenticated && nav.current != AppScreen.Auth) {
            nav.onLoggedOut()
        }
    }
}
