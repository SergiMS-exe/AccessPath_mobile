package org.s3m4su.accesspath.ui.landing

import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.PlaceCategory
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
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
    val confirmedOnly: Boolean = false
) {
    /** Numero de filtros activos sin contar la busqueda por texto (para el badge). */
    val activeCount: Int
        get() = (if (categories.isNotEmpty()) 1 else 0) +
            (if (states.isNotEmpty()) 1 else 0) +
            criteria.size +
            (if (confirmedOnly && criteria.isNotEmpty()) 1 else 0)

    /** Filtros que viajan al servidor. Nunca incluye necesidades del perfil. */
    fun toServerFilters(): PlaceFilters = PlaceFilters(
        criteria = criteria,
        includePartial = includePartial,
        confirmedOnly = confirmedOnly,
        categories = categories.map { it.apiKey }.toSet()
    )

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

fun List<Place>.applyFilter(filter: PlaceFilter): List<Place> =
    filter(filter::matches)
