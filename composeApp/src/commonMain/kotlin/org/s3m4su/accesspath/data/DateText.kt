package org.s3m4su.accesspath.data

private val MONTHS_ES = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
)

private val ISO_DATE = Regex("""^\d{4}-(\d{2})-(\d{2})""")

/**
 * Dia y mes en espanol a partir de una fecha ISO: "2026-12-12T10:00:00Z" ->
 * "12 de diciembre". Null si no hay fecha o no se entiende.
 */
fun dayMonthEs(raw: String?): String? {
    val match = ISO_DATE.find(raw?.trim().orEmpty()) ?: return null
    val month = MONTHS_ES.getOrNull(match.groupValues[1].toInt() - 1) ?: return null
    val day = match.groupValues[2].toInt()
    if (day !in 1..31) return null
    return "$day de $month"
}
