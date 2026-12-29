package org.s3m4su.accesspath.data.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FitItemDto(
    @SerialName("criterion_key") val criterionKey: String,
    val prompt: String = "",
    val level: String = "",
    val state: String = "no_data",
    @SerialName("n_defined") val nDefined: Int = 0,
    @SerialName("short_label") val shortLabel: String = ""
)

/** Resultado de "Apto para mi": lo calcula el servidor (encaja, con_reservas, no_encaja, faltan_datos). */
@Serializable
data class FitDto(
    @SerialName("place_id") val placeId: Long? = null,
    val available: Boolean = false,
    val reason: String? = null,
    val result: String? = null,
    val label: String? = null,
    val met: List<FitItemDto> = emptyList(),
    val failed: List<FitItemDto> = emptyList(),
    val reservations: List<FitItemDto> = emptyList(),
    val unconfirmed: List<FitItemDto> = emptyList(),
    @SerialName("not_applicable") val notApplicable: List<FitItemDto> = emptyList(),
    val confirmations: Int = 0,
    @SerialName("last_data_at") val lastDataAt: String? = null,
    val disclaimer: String? = null
)

@Serializable
data class PriorityDto(
    @SerialName("criterion_key") val criterionKey: String,
    val prompt: String = "",
    val level: String,
    val default: String = "",
    val custom: Boolean = false
)

@Serializable
private data class PrioritiesEnvelope(val items: List<PriorityDto> = emptyList())

@Serializable
private data class SetPriorityBody(
    @SerialName("criterion_key") val criterionKey: String,
    val level: String
)

/** Niveles de prioridad admitidos por el servidor. */
enum class PriorityLevel(val key: String, val label: String) {
    ESSENTIAL("imprescindible", "Imprescindible"),
    PREFERRED("preferible", "Preferible"),
    NOT_AFFECTS("no_afecta", "No me afecta");

    companion object {
        fun fromKey(key: String): PriorityLevel? = entries.firstOrNull { it.key == key }
    }
}

/** Rutas autenticadas y sin cache. Las necesidades las lee el servidor del perfil. */
object FitApi {
    @Volatile internal var forPlaceOverride: (suspend (Long) -> Result<FitDto>)? = null
    @Volatile internal var forPlacesOverride: (suspend (List<Long>) -> Result<List<FitDto>>)? = null
    @Volatile internal var prioritiesOverride: (suspend () -> Result<List<PriorityDto>>)? = null
    @Volatile internal var setPriorityOverride: (suspend (String, String) -> Result<Unit>)? = null
    @Volatile internal var resetOverride: (suspend () -> Result<Unit>)? = null

    suspend fun forPlace(placeId: Long, client: HttpClient = httpClient): Result<FitDto> {
        forPlaceOverride?.let { return it(placeId) }
        return apiCatching {
            client.get("$API_BASE_URL/api/v1/me/places/$placeId/fit")
                .body<ApiResponse<FitDto>>().requireData("No se pudo calcular")
        }
    }

    suspend fun forPlaces(placeIds: List<Long>, client: HttpClient = httpClient): Result<List<FitDto>> {
        forPlacesOverride?.let { return it(placeIds) }
        return apiCatching {
            client.get("$API_BASE_URL/api/v1/me/fit") {
                parameter("place_ids", placeIds.joinToString(","))
            }.body<ApiResponse<List<FitDto>>>().data.orEmpty()
        }
    }

    suspend fun priorities(client: HttpClient = httpClient): Result<List<PriorityDto>> {
        prioritiesOverride?.let { return it() }
        return apiCatching {
            client.get("$API_BASE_URL/api/v1/me/profile/priorities")
                .body<ApiResponse<PrioritiesEnvelope>>().data?.items.orEmpty()
        }
    }

    suspend fun setPriority(criterionKey: String, level: String, client: HttpClient = httpClient): Result<Unit> {
        setPriorityOverride?.let { return it(criterionKey, level) }
        return apiCatching {
            client.put("$API_BASE_URL/api/v1/me/profile/priorities") {
                setBody(SetPriorityBody(criterionKey, level))
            }
            Unit
        }
    }

    suspend fun reset(client: HttpClient = httpClient): Result<Unit> {
        resetOverride?.let { return it() }
        return apiCatching {
            client.delete("$API_BASE_URL/api/v1/me/profile/priorities")
            Unit
        }
    }
}
