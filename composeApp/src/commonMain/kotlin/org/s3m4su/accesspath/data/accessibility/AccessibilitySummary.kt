package org.s3m4su.accesspath.data.accessibility

import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.FitItemDto

/**
 * Resumenes en texto de la accesibilidad de un lugar. Funciones puras: aqui
 * no se decide ningun color, solo se elige que contar y en que orden.
 *
 * Portado de Accessibility_web accessibility-summary.ts con las mismas reglas.
 */

data class SummaryLine(
    val state: AccessibilityState,
    val text: String
)

/** De lo que mas importa avisar a lo que menos. */
private val WORST_FIRST: List<AccessibilityState> = listOf(
    AccessibilityState.RED,
    AccessibilityState.YELLOW,
    AccessibilityState.NO_DATA,
    AccessibilityState.GREEN
)

/** Nombre corto del criterio; con un servidor antiguo, la pregunta completa. */
fun criterionName(criterion: CriterionScore): String =
    criterion.shortLabel.ifBlank { criterion.prompt }

/** Respuesta concreta ("Sin escalon"); si falta, null y se muestra el estado. */
fun criterionAnswer(criterion: CriterionScore): String? {
    if (criterion.state == AccessibilityState.NO_DATA) return null
    val answer = criterion.answer ?: return null
    return answer.shortLabel.ifBlank { answer.label }
}

/**
 * Criterios que tiene sentido ensenar. Si no hay aseo adaptado, "Barras de
 * apoyo" no es "Sin datos": es que no aplica. Se decide por exists (nYes/nNo),
 * nunca por el color.
 */
fun visibleCriteria(
    dimension: DimensionScore,
    consensus: Double = 0.4
): List<CriterionScore> {
    val byId = dimension.criteria.associateBy { it.criterionId }
    return dimension.criteria.filter { criterion ->
        if (criterion.state != AccessibilityState.NO_DATA || criterion.dependsOnCriterionId == null) {
            return@filter true
        }
        val parent = byId[criterion.dependsOnCriterionId]
        val defined = parent?.let { it.nYes + it.nNo } ?: 0
        parent == null || defined == 0 || parent.nYes.toDouble() / defined >= consensus
    }
}

/**
 * Cabecera de una seccion plegada: "Con salvedades: giro con silla". Mira
 * TODOS los criterios; no usar dimension.state, que solo resume los
 * imprescindibles y diria "Accesible" en Aseos aunque el giro vaya justo.
 */
fun sectionSummary(
    dimension: DimensionScore,
    labels: Map<AccessibilityState, String> = AccessibilityState.entries.associateWith { it.label }
): SummaryLine {
    val criteria = visibleCriteria(dimension)
    val state = WORST_FIRST.firstOrNull { candidate ->
        criteria.any { it.state == candidate }
    } ?: AccessibilityState.NO_DATA
    val names = criteria.filter { it.state == state }.map(::criterionName)
    val label = labels[state] ?: state.label
    if (state == AccessibilityState.GREEN || names.size == criteria.size) {
        return SummaryLine(state, label)
    }
    return SummaryLine(state, "$label: ${joinNames(names)}")
}

/** Lineas de la tarjeta de la ficha: como mucho una por estado. */
fun fitLines(
    fit: FitDto,
    dimensions: List<DimensionScore>
): List<SummaryLine> {
    val byKey = dimensions.flatMap { it.criteria }.associateBy { it.key }
    fun name(item: FitItemDto): String {
        val criterion = byKey[item.criterionKey]
        return if (criterion != null) criterionName(criterion) else item.prompt
    }
    fun withAnswer(item: FitItemDto): String {
        val criterion = byKey[item.criterionKey]
        val answer = criterion?.let(::criterionAnswer)
        return if (answer != null) "${name(item)}, ${lowerFirst(answer)}" else name(item)
    }
    val lines = mutableListOf<SummaryLine>()
    if (fit.failed.isNotEmpty()) {
        lines.add(SummaryLine(AccessibilityState.RED, fit.failed.joinToString(". ") { withAnswer(it) }))
    }
    if (fit.reservations.isNotEmpty()) {
        lines.add(SummaryLine(AccessibilityState.YELLOW, fit.reservations.joinToString(". ") { withAnswer(it) }))
    }
    if (fit.unconfirmed.isNotEmpty()) {
        lines.add(
            SummaryLine(
                AccessibilityState.NO_DATA,
                upperFirst(joinNames(fit.unconfirmed.map { name(it) }))
            )
        )
    }
    if (fit.met.isNotEmpty()) {
        lines.add(
            SummaryLine(
                AccessibilityState.GREEN,
                upperFirst(joinNames(fit.met.map { name(it) }))
            )
        )
    }
    // Si nada falla, primero lo bueno; si algo falla, eso va delante.
    return if (fit.failed.isNotEmpty()) lines else lines.reversed()
}

/** Lineas de los criterios imprescindibles cuando no hay perfil ni consentimiento. */
fun blockingLines(dimensions: List<DimensionScore>): List<SummaryLine> {
    val criteria = dimensions
        .flatMap { visibleCriteria(it) }
        .filter { it.isBlocking }
    val lines = mutableListOf<SummaryLine>()
    for (state in WORST_FIRST) {
        val group = criteria.filter { it.state == state }
        if (group.isEmpty()) continue
        val text = if (state == AccessibilityState.GREEN || state == AccessibilityState.NO_DATA) {
            upperFirst(joinNames(group.map(::criterionName)))
        } else {
            group.joinToString(". ") { detailText(it) }
        }
        lines.add(SummaryLine(state, text))
    }
    return if (criteria.any { it.state == AccessibilityState.RED }) lines else lines.reversed()
}

private fun detailText(criterion: CriterionScore): String {
    val name = criterionName(criterion)
    val answer = criterionAnswer(criterion)
    return if (answer != null) "$name, ${lowerFirst(answer)}" else name
}

/** Secciones que se abren solas: las que tienen una pega que afecta a la persona. */
fun sectionsToOpen(
    fit: FitDto?,
    dimensions: List<DimensionScore>
): Set<Long> {
    if (fit == null || !fit.available) return emptySet()
    val keys = (fit.failed + fit.reservations).map { it.criterionKey }.toSet()
    return dimensions
        .filter { dimension -> dimension.criteria.any { it.key in keys } }
        .map { it.dimensionId }
        .toSet()
}

/** "entrada, puerta y aseo"; usa "e" delante de "i" ("aseo e interior"). */
fun joinNames(names: List<String>): String {
    val list = names.map(::lowerFirst)
    if (list.size < 2) {
        return list.firstOrNull() ?: ""
    }
    val last = list.last()
    val and = if (usesE(last)) "e" else "y"
    return "${list.dropLast(1).joinToString(", ")} $and $last"
}

private fun usesE(text: String): Boolean {
    val lower = text.lowercase()
    val afterH = if (lower.startsWith("h")) lower.drop(1) else lower
    if (!afterH.startsWith("i")) return false
    val next = afterH.getOrNull(1)
    return next == null || next !in "aeo"
}

private fun lowerFirst(text: String): String {
    if (text.isEmpty()) return text
    return text.take(1).lowercase() + text.drop(1)
}

private fun upperFirst(text: String): String {
    if (text.isEmpty()) return text
    return text.take(1).uppercase() + text.drop(1)
}

// =============================================================================
// Textos de "Apto para mi" usados por listas y fichas
// =============================================================================

/** Texto corto del criterio en un FitItem; si falta, la pregunta completa. */
fun fitItemLabel(item: FitItemDto): String =
    item.shortLabel.trim().ifBlank { item.prompt }

/** Motivos en minuscula ("aseo e interior"), util detras de dos puntos. */
fun fitReasonLabels(items: List<FitItemDto>, max: Int = 2): String {
    val labels = items
        .map(::fitItemLabel)
        .filter { it.isNotBlank() }
        .map(::lowerFirst)
    if (labels.isEmpty()) return ""
    if (labels.size > max) {
        val head = labels.take(max)
        val rest = labels.size - max
        return "${head.joinToString(", ")} y $rest más"
    }
    return joinNames(labels)
}

/** Motivo con mayuscula inicial ("Giro con silla y desniveles"). */
fun fitReasonText(items: List<FitItemDto>, max: Int = 2): String =
    upperFirst(fitReasonLabels(items, max))

/** Motivo de las pegas para las filas de los grupos con salvedades o fallos. */
fun fitResultReason(fit: FitDto?): String {
    if (fit == null || !fit.available || fit.result == null) return ""
    return when (fit.result) {
        "con_reservas" -> fitReasonText(fit.reservations)
        "no_encaja" -> fitReasonText(fit.failed)
        else -> ""
    }
}

/** Nombre de un resultado de fit con el texto de la web. */
fun fitResultLabel(result: String?): String = when (result) {
    "encaja" -> "Encaja contigo"
    "con_reservas" -> "Encaja con salvedades"
    "no_encaja" -> "No encaja"
    "faltan_datos" -> "Faltan datos"
    else -> "Sin resultado"
}

/** Estado del semaforo que representa un resultado de fit. */
fun fitResultState(result: String?): AccessibilityState? = when (result) {
    "encaja" -> AccessibilityState.GREEN
    "con_reservas" -> AccessibilityState.YELLOW
    "no_encaja" -> AccessibilityState.RED
    "faltan_datos" -> AccessibilityState.NO_DATA
    else -> null
}

/** Titulo visible del resultado ("Encaja con salvedades"), sin motivos. */
fun fitDisplayLabel(fit: FitDto?): String? {
    if (fit == null || !fit.available) return null
    val result = fit.result ?: return null
    val rawLabel = fit.label?.trim()?.takeIf { it.isNotEmpty() }
    return if (result == "con_reservas" && (rawLabel == null || rawLabel.equals("Con reservas", ignoreCase = true))) {
        fitResultLabel(result)
    } else {
        rawLabel ?: fitResultLabel(result)
    }
}

/** Texto completo del resultado: "Encaja con salvedades: aseo e interior". */
fun fitLabelText(fit: FitDto?): String? {
    if (fit == null || !fit.available) return null
    val result = fit.result ?: return null
    val base = fitDisplayLabel(fit) ?: fitResultLabel(result)
    if (result == "con_reservas") {
        val reasons = fitReasonLabels(fit.reservations)
        return if (reasons.isNotEmpty()) "$base: $reasons" else base
    }
    if (result == "no_encaja") {
        val reasons = fitReasonLabels(fit.failed)
        return if (reasons.isNotEmpty()) "$base: $reasons" else base
    }
    return base
}
