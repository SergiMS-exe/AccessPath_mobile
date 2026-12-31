package org.s3m4su.accesspath.data.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.s3m4su.accesspath.data.NearbyPlace
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.PlaceDetail

/** Tamano de pagina para el listado paginado de sitios cercanos. */
const val NEARBY_PAGE_SIZE = 20

@Serializable
private data class ImportFromCatalogBody(
    val source: String,
    @SerialName("external_id") val externalId: String,
    @SerialName("place_id")    val placeId: Long? = null
)

@Serializable
private data class ResolveLinkBody(val url: String)

@Serializable
private data class CreateCommunityBody(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val category: String? = null,
    val description: String? = null,
    @SerialName("source_url")  val sourceUrl: String? = null,
    @SerialName("google_ftid") val googleFtid: String? = null
)

object PlaceApi {

    @Volatile internal var searchOverride: (suspend (String, String) -> Result<List<AutocompleteItemDto>>)? = null
    @Volatile internal var mapPinsOverride: (suspend (Double, Double, Double, Double) -> Result<List<Place>>)? = null
    // Override adicional que permite comprobar los filtros enviados al mapa.
    @Volatile internal var mapPinsWithFiltersOverride:
        (suspend (Double, Double, Double, Double, PlaceFilters) -> Result<List<Place>>)? = null
    @Volatile internal var detailOverride: (suspend (Long) -> Result<PlaceDetail>)? = null
    @Volatile internal var importFromCatalogOverride: (suspend (String, String, Long?) -> Result<PlaceDto>)? = null
    @Volatile internal var resolveLinkOverride: (suspend (String) -> Result<ResolvedLinkDto>)? = null
    @Volatile internal var createCommunityOverride:
        (suspend (String, String, Double, Double, String?, String?, String?, String?) -> Result<PlaceDto>)? = null
    @Volatile internal var savedPlacesOverride: (suspend () -> Result<List<Place>>)? = null
    @Volatile internal var nearbyOverride: (suspend (Double, Double, Double) -> Result<List<NearbyPlace>>)? = null
    // Override para tests de paginacion (lat, lng, radio, limit, offset).
    @Volatile internal var nearbyPageOverride:
        (suspend (Double, Double, Double, Int, Int) -> Result<List<NearbyPlace>>)? = null
    // Override adicional que permite comprobar los filtros de la paginacion.
    @Volatile internal var nearbyPageWithFiltersOverride:
        (suspend (Double, Double, Double, Int, Int, PlaceFilters) -> Result<List<NearbyPlace>>)? = null

    suspend fun search(
        query: String,
        sessionToken: String,
        client: HttpClient = httpClient
    ): Result<List<AutocompleteItemDto>> {
        searchOverride?.let { return it(query, sessionToken) }
        return apiCatching {
            val response: HttpResponse = client.get("$API_BASE_URL/api/v1/places/search") {
                parameter("q", query)
                parameter("session", sessionToken)
            }
            response.body<ApiResponse<List<AutocompleteItemDto>>>().data ?: emptyList()
        }
    }

    suspend fun mapPins(
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        client: HttpClient = httpClient,
        filters: PlaceFilters = PlaceFilters.None
    ): Result<List<Place>> {
        mapPinsOverride?.let { return it(minLat, maxLat, minLng, maxLng) }
        mapPinsWithFiltersOverride?.let {
            return it(minLat, maxLat, minLng, maxLng, filters)
        }
        return apiCatching {
            client.get("$API_BASE_URL/api/v1/places/map") {
                parameter("min_lat", minLat)
                parameter("max_lat", maxLat)
                parameter("min_lng", minLng)
                parameter("max_lng", maxLng)
                // El maximo del servidor: con los 100 por defecto los grupos contarian de menos.
                parameter("limit", 500)
                filters.applyTo(this)
            }.body<ApiResponse<List<PlaceMapItemDto>>>().data.orEmpty()
                .map { it.toDomain() }
        }
    }

    suspend fun detail(placeId: Long, client: HttpClient = httpClient): Result<PlaceDetail> {
        detailOverride?.let { return it(placeId) }
        return apiCatching {
            client.get("$API_BASE_URL/api/v1/places/$placeId")
                .body<ApiResponse<PlaceDetailDto>>()
                .requireData("No se pudo cargar el lugar")
                .toDomain()
        }
    }

    /** Importa una ficha del catalogo (Overture) sin llamar a Google. */
    suspend fun importFromCatalog(
        source: String = "",
        externalId: String = "",
        placeId: Long? = null,
        client: HttpClient = httpClient
    ): Result<PlaceDto> {
        importFromCatalogOverride?.let { return it(source, externalId, placeId) }
        return apiCatching {
            val response = client.post("$API_BASE_URL/api/v1/places/from-catalog") {
                setBody(ImportFromCatalogBody(source, externalId, placeId))
            }
            response.body<ApiResponse<PlaceDto>>().requireData("No se pudo añadir el lugar")
        }
    }

    /**
     * Importa (o recupera si ya existe) un lugar del catalogo y lo enriquece
     * con su detalle de accesibilidad para que el modal del mapa muestre el
     * semaforo correcto en lugar de NO_DATA.
     */
    suspend fun importPlace(
        source: String = "",
        externalId: String = "",
        placeId: Long? = null,
        client: HttpClient = httpClient
    ): Result<Place> {
        val imported = importFromCatalog(source, externalId, placeId, client)
        if (imported.isFailure) return Result.failure(imported.exceptionOrNull()!!)
        val dto = imported.getOrThrow()
        val base = dto.toDomain()
        val detail = detail(dto.id, client).getOrNull() ?: return Result.success(base)
        return Result.success(
            base.copy(
                address = detail.address.ifEmpty { base.address },
                description = detail.description ?: base.description,
                dimensions = detail.accessibility.dimensions,
                overallState = detail.accessibility.overallState
            )
        )
    }

    /**
     * Lee un enlace de Google Maps y busca el sitio en el catalogo.
     * No scrapea la ficha de Google: solo extrae nombre y coordenadas del enlace.
     */
    suspend fun resolveLink(
        url: String,
        client: HttpClient = httpClient
    ): Result<ResolvedLinkDto> {
        resolveLinkOverride?.let { return it(url) }
        return apiCatching {
            val response = client.post("$API_BASE_URL/api/v1/places/resolve-link") {
                setBody(ResolveLinkBody(url))
            }
            response.body<ApiResponse<ResolvedLinkDto>>().requireData("No se pudo leer el enlace")
        }
    }

    /**
     * Sitios guardados por el usuario (favoritos). El backend ya devuelve los
     * lugares con su estado de accesibilidad (misma forma que /places/map).
     */
    suspend fun savedPlaces(client: HttpClient = httpClient): Result<List<Place>> {
        savedPlacesOverride?.let { return it() }
        return apiCatching {
            client.get("$API_BASE_URL/api/v1/me/saved-places")
                .body<ApiResponse<List<PlaceMapItemDto>>>().data.orEmpty()
                .map { it.toDomain() }
        }
    }

    /** Guarda un sitio en los favoritos. Idempotente. */
    suspend fun savePlace(
        placeId: Long,
        client: HttpClient = httpClient
    ): Result<Unit> = apiCatching {
        client.put("$API_BASE_URL/api/v1/me/saved-places/$placeId")
        Unit
    }

    /** Quita un sitio de los favoritos. Idempotente. */
    suspend fun unsavePlace(
        placeId: Long,
        client: HttpClient = httpClient
    ): Result<Unit> = apiCatching {
        client.delete("$API_BASE_URL/api/v1/me/saved-places/$placeId")
        Unit
    }

    /**
     * Sitios cercanos YA VALORADOS (el backend filtra por published = true),
     * ordenados por distancia. [radiusKm] en kilometros.
     *
     * La lista se pagina con [limit] y [offset]; el backend acota ambos.
     */
    suspend fun nearby(
        latitude: Double,
        longitude: Double,
        radiusKm: Double = 5.0,
        limit: Int = NEARBY_PAGE_SIZE,
        offset: Int = 0,
        client: HttpClient = httpClient,
        filters: PlaceFilters = PlaceFilters.None
    ): Result<List<NearbyPlace>> {
        nearbyOverride?.let { return it(latitude, longitude, radiusKm) }
        nearbyPageWithFiltersOverride?.let {
            return it(latitude, longitude, radiusKm, limit, offset, filters)
        }
        nearbyPageOverride?.let { return it(latitude, longitude, radiusKm, limit, offset) }
        return apiCatching {
            client.get("$API_BASE_URL/api/v1/places/nearby") {
                parameter("lat", latitude)
                parameter("lng", longitude)
                parameter("radius", radiusKm)
                parameter("limit", limit)
                parameter("offset", offset)
                filters.applyTo(this)
            }.body<ApiResponse<List<NearbyPlaceDto>>>().data.orEmpty()
                .map { it.toDomain() }
        }
    }

    suspend fun createCommunity(
        name: String,
        address: String,
        latitude: Double,
        longitude: Double,
        category: String? = null,
        description: String? = null,
        sourceUrl: String? = null,
        googleFtid: String? = null,
        client: HttpClient = httpClient
    ): Result<PlaceDto> {
        createCommunityOverride?.let {
            return it(name, address, latitude, longitude, category, description, sourceUrl, googleFtid)
        }
        return apiCatching {
            val response = client.post("$API_BASE_URL/api/v1/places/community") {
                setBody(
                    CreateCommunityBody(
                        name = name,
                        address = address,
                        latitude = latitude,
                        longitude = longitude,
                        category = category,
                        description = description,
                        sourceUrl = sourceUrl,
                        googleFtid = googleFtid
                    )
                )
            }
            response.body<ApiResponse<PlaceDto>>().requireData("No se pudo crear el lugar")
        }
    }
}
