package org.s3m4su.accesspath.data.reviews

import com.russhwolf.settings.Settings
import io.ktor.util.date.GMTDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState

private const val KEY_PREFIX = "recent_reviews"
private const val MAX_ITEMS = 50

/** Sitio valorado desde este dispositivo. [reviewedAt] es una fecha ISO en UTC. */
@Serializable
data class RecentReview(
    val placeId: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val reviewedAt: String
)

/** Lo justo para abrir la ficha o el formulario; el resto lo carga la pantalla. */
fun RecentReview.toPlace(): Place = Place(
    id = placeId,
    name = name,
    address = address,
    latitude = latitude,
    longitude = longitude
)

/**
 * Historial local de "Mis valoraciones", igual que en la web: el backend no
 * tiene un endpoint que las liste. Se guarda por usuario en Settings, con un
 * maximo de [MAX_ITEMS] sitios y el mas reciente primero.
 */
object MyReviewsStore {

    internal var settingsOverride: Settings? = null

    /** Reloj sustituible en los tests. */
    internal var nowOverride: (() -> String)? = null

    private val json = Json { ignoreUnknownKeys = true }
    private val settings: Settings get() = settingsOverride ?: Settings()

    private val _items = MutableStateFlow<List<RecentReview>>(emptyList())
    val items: StateFlow<List<RecentReview>> = _items.asStateFlow()

    /** Relee el historial de la cuenta actual (al arrancar y al cambiar de sesion). */
    fun refresh() {
        _items.value = read()
    }

    /** Anota que se acaba de valorar [place]; si ya estaba, pasa a ser el primero. */
    fun record(place: Place) {
        val review = RecentReview(
            placeId = place.id,
            name = place.name,
            address = place.address,
            latitude = place.latitude,
            longitude = place.longitude,
            reviewedAt = nowOverride?.invoke() ?: nowIso()
        )
        val next = (listOf(review) + read().filterNot { it.placeId == place.id }).take(MAX_ITEMS)
        _items.value = next
        settings.putString(storageKey(), json.encodeToString(next))
    }

    /** Borra el historial de este dispositivo. Las valoraciones enviadas no se tocan. */
    fun clear() {
        _items.value = emptyList()
        settings.remove(storageKey())
    }

    private fun storageKey(): String {
        val user = (AuthRepository.state.value as? AuthState.Authenticated)?.user
        return if (user != null) "${KEY_PREFIX}_user_${user.id}" else KEY_PREFIX
    }

    private fun read(): List<RecentReview> {
        val raw = settings.getStringOrNull(storageKey()) ?: return emptyList()
        return try {
            json.decodeFromString<List<RecentReview>>(raw).filter { it.placeId.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun reset(newSettings: Settings) {
        settingsOverride = newSettings
        nowOverride = null
        _items.value = emptyList()
    }
}

private fun nowIso(): String {
    val now = GMTDate()
    fun two(value: Int) = value.toString().padStart(2, '0')
    return "${now.year}-${two(now.month.ordinal + 1)}-${two(now.dayOfMonth)}" +
        "T${two(now.hours)}:${two(now.minutes)}:${two(now.seconds)}Z"
}
