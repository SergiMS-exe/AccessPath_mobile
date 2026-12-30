package org.s3m4su.accesspath.ui.landing

import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.PlaceCategory
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.data.accessibility.fitResultState
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.PlaceFilters

/**
 * Estado de filtrado de la pantalla principal. Combina la busqueda por texto,
 * el filtro por categorias, el estado de accesibilidad y los filtros por
 * criterio (que aplica el servidor en SQL mediante [toServerFilters]).
 * No hay filtro por "nota media": la accesibilidad nunca se colapsa a un numero.
 *
 * Es inmutable: la UI crea copias con [copy] al cambiar cualquier criterio.
 */
data class PlaceFilter(
    val query: String = "",
    val categories: Set<PlaceCategory> = emptySet(),
    val states: Set<AccessibilityState> = emptySet(),
    /** Tokens de criterio (`acceso.entrada`, `a.b|c.d`), mismo formato que la web. */
    val criteria: Set<String> = emptySet(),
    /** Admite tambien criterios en amarillo (parciales). */
    val includePartial: Boolean = false,
    /** Solo datos confirmados (minimo de respuestas y recientes). */
    val confirmedOnly: Boolean = false,
    /** Solo sitios que encajan con el perfil, tambien con salvedades. */
    val onlyFit: Boolean = false
) {
    /**
     * Numero de filtros puestos, sin contar la busqueda por texto: cada tipo,
     * cada estado y cada criterio cuentan por separado.
     */
    val activeCount: Int
        get() = categories.size +
            states.size +
            criteria.size +
            (if (onlyFit) 1 else 0) +
            (if (confirmedOnly && criteria.isNotEmpty()) 1 else 0)

    /** Quita todos los filtros y conserva el texto buscado. */
    fun cleared(): PlaceFilter = PlaceFilter(query = query)

    /** Filtros que viajan al servidor. Nunca incluye necesidades del perfil. */
    fun toServerFilters(): PlaceFilters = PlaceFilters(
        criteria = criteria,
        includePartial = includePartial,
        confirmedOnly = confirmedOnly,
        categories = categories.map { it.apiKey }.toSet()
    )

    /**
     * Comprueba texto, tipo y estado. [onlyFit] necesita el resultado de
     * "Apto para mi", asi que se aplica en [applyFilter].
     */
    fun matches(place: Place): Boolean {
        val q = query.trim()
        if (q.isNotEmpty() &&
            !place.name.contains(q, ignoreCase = true) &&
            !place.address.contains(q, ignoreCase = true)
        ) {
            return false
        }

        if (categories.isNotEmpty() && place.category !in categories) {
            return false
        }

        if (states.isNotEmpty() && place.overallState !in states) {
            return false
        }

        return true
    }
}

/** Resultados de "Apto para mi" que pasan el filtro [PlaceFilter.onlyFit]. */
private val FIT_RESULTS = setOf("encaja", "con_reservas")

fun List<Place>.applyFilter(
    filter: PlaceFilter,
    fitByPlaceId: Map<Long, FitDto> = emptyMap()
): List<Place> = filter { place ->
    filter.matches(place) && (!filter.onlyFit || place.fits(fitByPlaceId))
}

private fun Place.fits(fitByPlaceId: Map<Long, FitDto>): Boolean {
    val fit = id.toLongOrNull()?.let { fitByPlaceId[it] } ?: return false
    return fit.available && fit.result in FIT_RESULTS
}

/** Copia de los sitios con el estado que ve la persona: su "Apto para mi" si lo hay. */
fun List<Place>.withFitState(fitByPlaceId: Map<Long, FitDto>): List<Place> = map { place ->
    val fit = place.id.toLongOrNull()?.let { fitByPlaceId[it] }
    val personal = fit?.takeIf { it.available }?.let { fitResultState(it.result) }
    if (personal == null) place else place.copy(overallState = personal)
}
