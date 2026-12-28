package org.s3m4su.accesspath.data.api

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.parameter

/**
 * Filtros por criterio de accesibilidad. Un criterio cumple solo si esta en
 * verde (con [includePartial], verde o amarillo); sin datos nunca cumple. El
 * servidor los aplica en SQL antes de paginar. Un token es una clave de
 * criterio o varias unidas por "|" (O). "Apto para mi" y las necesidades NUNCA
 * se envian: el servidor las lee del perfil.
 */
data class PlaceFilters(
    val criteria: Set<String> = emptySet(),
    val includePartial: Boolean = false,
    val confirmedOnly: Boolean = false,
    val categories: Set<String> = emptySet()
) {
    val isActive: Boolean get() = criteria.isNotEmpty() || categories.isNotEmpty()

    internal fun applyTo(builder: HttpRequestBuilder) {
        if (criteria.isNotEmpty()) builder.parameter("criteria", criteria.sorted().joinToString(","))
        if (categories.isNotEmpty()) builder.parameter("category", categories.sorted().joinToString(","))
        if (includePartial) builder.parameter("include_partial", "true")
        if (confirmedOnly) builder.parameter("confirmed_only", "true")
    }

    companion object {
        val None = PlaceFilters()

        /** Filtros rapidos: etiqueta y token (misma lista que la web). */
        val QUICK: List<Pair<String, String>> = listOf(
            "Entrada accesible" to "acceso.entrada",
            "Aseo adaptado" to "aseos.existe",
            "Interior transitable en silla" to "movilidad_interior.circulacion",
            "Ascensor o sin desniveles" to "movilidad_interior.ascensor|movilidad_interior.desnivel",
            "Espacio tranquilo" to "sensorial_env.espacio_tranquilo",
            "Bucle magnético" to "auditiva.bucle",
            "Avisos visuales" to "auditiva.avisos_visuales",
            "Perro guía permitido" to "ceguera.perro_guia"
        )
    }
}
