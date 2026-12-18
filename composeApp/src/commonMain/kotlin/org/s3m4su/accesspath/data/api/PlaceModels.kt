package org.s3m4su.accesspath.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.PlaceCategory

@Serializable
data class ApiResponse<T>(
    val data: T? = null,
    val error: String? = null
)

@Serializable
data class AutocompleteItemDto(
    @SerialName("place_id")       val placeId: String,
    val description: String,
    @SerialName("main_text")      val mainText: String,
    @SerialName("secondary_text") val secondaryText: String,
    val source: String = "",
    @SerialName("external_id")    val externalId: String = "",
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val category: String? = null,
    @SerialName("distance_meters") val distanceMeters: Double? = null,
    // Si viene relleno, el sitio ya existe en la base local: se puede abrir
    // directamente sin importarlo.
    @SerialName("local_place_id")  val localPlaceId: Long? = null
)

// Ficha del catalogo externo (Overture) devuelta por /places/resolve-link.
@Serializable
data class CatalogItemDto(
    val source: String,
    @SerialName("external_id") val externalId: String,
    val name: String,
    val address: String? = null,
    val city: String? = null,
    val latitude: Double,
    val longitude: Double,
    val category: String? = null
)

// Datos que el backend puede prerellenar cuando el sitio no esta en el catalogo.
@Serializable
data class PlacePrefillDto(
    val name: String = "",
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val category: String? = null,
    @SerialName("google_ftid") val googleFtid: String? = null,
    @SerialName("source_url")  val sourceUrl: String? = null
)

@Serializable
data class ResolvedLinkDto(
    val matched: Boolean = false,
    val catalog: CatalogItemDto? = null,
    val prefill: PlacePrefillDto? = null,
    val message: String? = null
)

@Serializable
data class PlaceDto(
    val id: Long,
    val code: String,
    val name: String,
    val address: String? = null,
    val latitude: Double,
    val longitude: Double,
    val description: String? = null,
    val category: String? = null,
    @SerialName("created_by")      val createdBy: Long,
    @SerialName("created_at")      val createdAt: String,
    @SerialName("updated_at")      val updatedAt: String
)

/** Normaliza la categoria que pueda venir del backend a la UI. */
internal fun placeCategoryFromApi(raw: String?): PlaceCategory {
    val normalized = raw?.trim()?.lowercase() ?: return PlaceCategory.OTHER
    return when (normalized) {
        "restaurant", "restaurante", "food" -> PlaceCategory.RESTAURANT
        "cafe", "cafeteria", "coffee", "coffee_shop" -> PlaceCategory.CAFE
        "hotel", "lodging" -> PlaceCategory.HOTEL
        "museum", "museo" -> PlaceCategory.MUSEUM
        "theater", "theatre", "teatro" -> PlaceCategory.THEATER
        "library", "biblioteca" -> PlaceCategory.LIBRARY
        "shop", "store", "tienda" -> PlaceCategory.SHOP
        "mall", "shopping_mall" -> PlaceCategory.MALL
        "hospital" -> PlaceCategory.HOSPITAL
        "pharmacy", "farmacia" -> PlaceCategory.PHARMACY
        "park", "parque" -> PlaceCategory.PARK
        "transport", "transporte", "transit" -> PlaceCategory.TRANSPORT
        else -> PlaceCategory.entries.firstOrNull { it.name.equals(normalized, ignoreCase = true) }
            ?: PlaceCategory.OTHER
    }
}

// Convierte el DTO plano (importacion de catalogo / CRUD) al modelo de dominio.
// Un lugar recien importado no tiene contribuciones: estado NO_DATA (gris).
fun PlaceDto.toDomain(): Place = Place(
    id = id.toString(),
    name = name,
    address = address ?: "",
    latitude = latitude,
    longitude = longitude,
    category = placeCategoryFromApi(category),
    description = description
)

/** Sitio cercano con su distancia en km y su estado de accesibilidad. */
@Serializable
data class NearbyPlaceDto(
    val id: Long,
    val name: String,
    val address: String? = null,
    val latitude: Double,
    val longitude: Double,
    val description: String? = null,
    val category: String? = null,
    val distance: Double = 0.0,
    val dimensions: List<DimensionScoreDto> = emptyList(),
    @SerialName("overall_state") val overallState: String = "no_data"
)

fun NearbyPlaceDto.toDomain() = org.s3m4su.accesspath.data.NearbyPlace(
    place = org.s3m4su.accesspath.data.Place(
        id = id.toString(),
        name = name,
        address = address ?: "",
        latitude = latitude,
        longitude = longitude,
        category = placeCategoryFromApi(category),
        description = description,
        dimensions = dimensions.map { it.toDomain() },
        overallState = org.s3m4su.accesspath.data.accessibility.AccessibilityState.fromApi(overallState)
    ),
    distanceKm = distance
)
