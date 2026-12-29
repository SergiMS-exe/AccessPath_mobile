package org.s3m4su.accesspath.data.accessibility

import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.FitItemDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AccessibilitySummaryTest {

    private val labels = mapOf(
        AccessibilityState.GREEN to "Accesible",
        AccessibilityState.YELLOW to "Con salvedades",
        AccessibilityState.RED to "No accesible",
        AccessibilityState.NO_DATA to "Sin datos"
    )

    private fun criterion(
        id: Long,
        shortLabel: String,
        state: AccessibilityState,
        shortAnswer: String? = "Justo",
        dependsOn: Long? = null,
        nYes: Int = 1,
        nNo: Int = 0
    ) = CriterionScore(
        criterionId = id,
        key = "k$id",
        prompt = "¿$shortLabel?",
        isBlocking = false,
        profileTags = emptyList(),
        state = state,
        conflict = false,
        nYes = nYes,
        nNo = nNo,
        nUnsure = 0,
        qualityP50 = null,
        confidence = Confidence(level = "low", nDefined = 1, nUnsure = 0, photoRatio = 0.0),
        shortLabel = shortLabel,
        answer = if (state == AccessibilityState.NO_DATA || shortAnswer == null) {
            null
        } else {
            CriterionAnswer(label = "Respuesta larga", shortLabel = shortAnswer)
        },
        dependsOnCriterionId = dependsOn
    )

    private fun dimension(
        criteria: List<CriterionScore>,
        id: Long = 1
    ) = DimensionScore(
        dimensionId = id,
        key = "d$id",
        name = "Aseos adaptados",
        state = AccessibilityState.GREEN,
        conflict = false,
        criteria = criteria,
        nContributions = 1
    )

    private fun item(id: Long) = FitItemDto(
        criterionKey = "k$id",
        prompt = "¿?",
        level = "preferible",
        state = "yellow",
        nDefined = 1
    )

    private fun fit(
        met: List<FitItemDto> = emptyList(),
        failed: List<FitItemDto> = emptyList(),
        reservations: List<FitItemDto> = emptyList(),
        unconfirmed: List<FitItemDto> = emptyList()
    ) = FitDto(
        available = true,
        met = met,
        failed = failed,
        reservations = reservations,
        unconfirmed = unconfirmed,
        confirmations = 1
    )

    @Test
    fun `la cabecera avisa del peor criterio aunque la dimension sea verde`() {
        val d = dimension(
            listOf(
                criterion(1, "Aseo adaptado", AccessibilityState.GREEN),
                criterion(2, "Giro con silla", AccessibilityState.YELLOW)
            )
        )
        assertEquals(
            SummaryLine(AccessibilityState.YELLOW, "Con salvedades: giro con silla"),
            sectionSummary(d, labels)
        )
    }

    @Test
    fun `no repite nombres si toda la seccion esta igual`() {
        val d = dimension(
            listOf(
                criterion(1, "Entrada", AccessibilityState.GREEN),
                criterion(2, "Puerta", AccessibilityState.GREEN)
            )
        )
        assertEquals("Accesible", sectionSummary(d, labels).text)
    }

    @Test
    fun `oculta los criterios que no aplican, no los que faltan por contestar`() {
        val sinAseo = criterion(1, "Aseo adaptado", AccessibilityState.RED, nYes = 0, nNo = 3)
        val barras = criterion(2, "Barras de apoyo", AccessibilityState.NO_DATA, dependsOn = 1)
        assertEquals(listOf(sinAseo), visibleCriteria(dimension(listOf(sinAseo, barras))))

        val conAseo = criterion(1, "Aseo adaptado", AccessibilityState.GREEN)
        assertEquals(2, visibleCriteria(dimension(listOf(conAseo, barras))).size)
    }

    @Test
    fun `agrupa lo que encaja y detalla la salvedad con su respuesta`() {
        val dims = listOf(
            dimension(
                listOf(
                    criterion(1, "Entrada", AccessibilityState.GREEN),
                    criterion(2, "Puerta", AccessibilityState.GREEN),
                    criterion(3, "Giro con silla", AccessibilityState.YELLOW)
                )
            )
        )
        assertEquals(
            listOf(
                SummaryLine(AccessibilityState.GREEN, "Entrada y puerta"),
                SummaryLine(AccessibilityState.YELLOW, "Giro con silla, justo")
            ),
            fitLines(fit(met = listOf(item(1), item(2)), reservations = listOf(item(3))), dims)
        )
    }

    @Test
    fun `si algo falla, va primero`() {
        val dims = listOf(
            dimension(
                listOf(
                    criterion(1, "Entrada", AccessibilityState.RED),
                    criterion(2, "Puerta", AccessibilityState.GREEN)
                )
            )
        )
        val lines = fitLines(fit(met = listOf(item(2)), failed = listOf(item(1))), dims)
        assertEquals(
            listOf(AccessibilityState.RED, AccessibilityState.GREEN),
            lines.map { it.state }
        )
    }

    @Test
    fun `abre solo las secciones con una pega que afecta a la persona`() {
        val dims = listOf(
            dimension(listOf(criterion(1, "Entrada", AccessibilityState.GREEN)), id = 1),
            dimension(listOf(criterion(2, "Giro con silla", AccessibilityState.YELLOW)), id = 2),
            dimension(listOf(criterion(3, "Gente", AccessibilityState.YELLOW)), id = 3)
        )
        assertEquals(setOf(2L), sectionsToOpen(fit(reservations = listOf(item(2))), dims))
        assertTrue(sectionsToOpen(null, dims).isEmpty())
    }

    @Test
    fun `une nombres en espanol`() {
        assertEquals("entrada, puerta y aseo", joinNames(listOf("Entrada", "Puerta", "Aseo")))
        assertEquals("aseo e interior", joinNames(listOf("Aseo", "Interior")))
    }

    @Test
    fun `criterionName y criterionAnswer caen a prompt y label con servidor antiguo`() {
        val old = criterion(1, "Entrada", AccessibilityState.GREEN).copy(
            shortLabel = "",
            answer = CriterionAnswer(label = "Sin escalon", shortLabel = "")
        )
        assertEquals("¿Entrada?", criterionName(old))
        assertEquals("Sin escalon", criterionAnswer(old))
        assertEquals(null, criterionAnswer(criterion(2, "Entrada", AccessibilityState.NO_DATA)))
    }

    @Test
    fun `fitLabelText detalla los motivos con texto corto`() {
        val fitDto = fit(
            reservations = listOf(
                FitItemDto(
                    criterionKey = "aseos.existe",
                    prompt = "¿Hay aseo?",
                    level = "preferible",
                    state = "yellow",
                    nDefined = 1,
                    shortLabel = "Aseo"
                )
            )
        ).copy(result = "con_reservas", label = "Encaja con salvedades")
        assertEquals("Encaja con salvedades: aseo", fitLabelText(fitDto))
        assertEquals("Encaja con salvedades", fitResultLabel("con_reservas"))
        assertEquals(AccessibilityState.YELLOW, fitResultState("con_reservas"))
    }
}
