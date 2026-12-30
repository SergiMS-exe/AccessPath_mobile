package org.s3m4su.accesspath.ui.landing

import org.s3m4su.accesspath.data.PlaceCategory
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.test.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaceFilterTest {

    private fun p(
        id: String = "1",
        name: String = "Cafe",
        address: String = "Calle Mayor 1",
        category: PlaceCategory = PlaceCategory.CAFE,
        overall: AccessibilityState = AccessibilityState.GREEN
    ) = Fixtures.place(id = id, name = name, address = address, category = category, overallState = overall)

    @Test
    fun `empty filter accepts everything`() {
        val f = PlaceFilter()
        assertTrue(f.matches(p()))
        assertTrue(f.matches(p(overall = AccessibilityState.NO_DATA)))
    }

    @Test
    fun `query matches by name case-insensitive`() {
        val f = PlaceFilter(query = "cafe")
        assertTrue(f.matches(p(name = "Cafe Central")))
        assertTrue(f.matches(p(name = "CAFETERIA")))
        assertFalse(f.matches(p(name = "Restaurante")))
    }

    @Test
    fun `query matches by address`() {
        val f = PlaceFilter(query = "mayor")
        assertTrue(f.matches(p(address = "Calle Mayor 1")))
        assertFalse(f.matches(p(address = "Avenida Diagonal")))
    }

    @Test
    fun `query is trimmed`() {
        val f = PlaceFilter(query = "  cafe  ")
        assertTrue(f.matches(p(name = "Cafe Central")))
    }

    @Test
    fun `single category filters out others`() {
        val f = PlaceFilter(categories = setOf(PlaceCategory.MUSEUM))
        assertTrue(f.matches(p(category = PlaceCategory.MUSEUM)))
        assertFalse(f.matches(p(category = PlaceCategory.CAFE)))
    }

    @Test
    fun `multiple categories accept any`() {
        val f = PlaceFilter(categories = setOf(PlaceCategory.MUSEUM, PlaceCategory.LIBRARY))
        assertTrue(f.matches(p(category = PlaceCategory.MUSEUM)))
        assertTrue(f.matches(p(category = PlaceCategory.LIBRARY)))
        assertFalse(f.matches(p(category = PlaceCategory.CAFE)))
    }

    @Test
    fun `single accessibility state filters out others`() {
        val f = PlaceFilter(states = setOf(AccessibilityState.GREEN))
        assertTrue(f.matches(p(overall = AccessibilityState.GREEN)))
        assertFalse(f.matches(p(overall = AccessibilityState.YELLOW)))
        assertFalse(f.matches(p(overall = AccessibilityState.NO_DATA)))
    }

    @Test
    fun `multiple states accept any`() {
        val f = PlaceFilter(states = setOf(AccessibilityState.GREEN, AccessibilityState.YELLOW))
        assertTrue(f.matches(p(overall = AccessibilityState.GREEN)))
        assertTrue(f.matches(p(overall = AccessibilityState.YELLOW)))
        assertFalse(f.matches(p(overall = AccessibilityState.RED)))
    }

    @Test
    fun `combined query + category + state must all match`() {
        val f = PlaceFilter(
            query = "cafe",
            categories = setOf(PlaceCategory.CAFE),
            states = setOf(AccessibilityState.GREEN)
        )
        assertTrue(f.matches(p(name = "Cafe", category = PlaceCategory.CAFE, overall = AccessibilityState.GREEN)))
        assertFalse(f.matches(p(name = "Cafe", category = PlaceCategory.RESTAURANT, overall = AccessibilityState.GREEN)))
        assertFalse(f.matches(p(name = "Cafe", category = PlaceCategory.CAFE, overall = AccessibilityState.RED)))
        assertFalse(f.matches(p(name = "Bar", category = PlaceCategory.CAFE, overall = AccessibilityState.GREEN)))
    }

    @Test
    fun `applyFilter preserves order`() {
        val list = listOf(
            p(id = "1", name = "Cafe"),
            p(id = "2", name = "Museo"),
            p(id = "3", name = "Bar")
        )
        val f = PlaceFilter(query = "")
        assertEquals(list, list.applyFilter(f))
    }

    @Test
    fun `applyFilter returns empty when nothing matches`() {
        val list = listOf(p(name = "Cafe"), p(name = "Bar"))
        assertEquals(emptyList(), list.applyFilter(PlaceFilter(query = "Zzz")))
    }

    @Test
    fun `activeCount counts filters but not the query`() {
        assertEquals(0, PlaceFilter().activeCount)
        assertEquals(0, PlaceFilter(query = "x").activeCount)
        assertEquals(1, PlaceFilter(categories = setOf(PlaceCategory.MUSEUM)).activeCount)
        assertEquals(1, PlaceFilter(states = setOf(AccessibilityState.GREEN)).activeCount)
        assertEquals(2, PlaceFilter(
            categories = setOf(PlaceCategory.MUSEUM),
            states = setOf(AccessibilityState.GREEN)
        ).activeCount)
    }

    @Test
    fun `activeCount cuenta cada tipo y cada estado por separado`() {
        assertEquals(
            2,
            PlaceFilter(categories = setOf(PlaceCategory.MUSEUM, PlaceCategory.LIBRARY)).activeCount
        )
        assertEquals(
            3,
            PlaceFilter(
                states = setOf(
                    AccessibilityState.GREEN,
                    AccessibilityState.YELLOW,
                    AccessibilityState.NO_DATA
                )
            ).activeCount
        )
    }

    @Test
    fun `activeCount suma onlyFit y todo lo demas`() {
        assertEquals(1, PlaceFilter(onlyFit = true).activeCount)
        assertEquals(
            7,
            PlaceFilter(
                categories = setOf(PlaceCategory.MUSEUM, PlaceCategory.LIBRARY),
                states = setOf(AccessibilityState.GREEN),
                criteria = setOf("acceso.entrada", "aseos.existe"),
                onlyFit = true,
                confirmedOnly = true
            ).activeCount
        )
    }

    @Test
    fun `los pines usan el resultado personal y si no el estado general`() {
        val list = listOf("1", "2", "3").map { p(id = it, overall = AccessibilityState.GREEN) }
        val fits = mapOf(
            1L to FitDto(placeId = 1, available = true, result = "no_encaja"),
            2L to FitDto(placeId = 2, available = false, result = "no_encaja")
        )
        assertEquals(
            listOf(AccessibilityState.RED, AccessibilityState.GREEN, AccessibilityState.GREEN),
            list.withFitState(fits).map { it.overallState }
        )
    }

    @Test
    fun `confirmedOnly solo cuenta si hay criterios`() {
        assertEquals(0, PlaceFilter(confirmedOnly = true).activeCount)
        assertEquals(
            2,
            PlaceFilter(criteria = setOf("acceso.entrada"), confirmedOnly = true).activeCount
        )
    }

    @Test
    fun `onlyFit deja pasar solo lo que encaja o encaja con reservas`() {
        val list = (1..6).map { p(id = it.toString()) }
        val fits = mapOf(
            1L to FitDto(placeId = 1, available = true, result = "encaja"),
            2L to FitDto(placeId = 2, available = true, result = "con_reservas"),
            3L to FitDto(placeId = 3, available = true, result = "no_encaja"),
            4L to FitDto(placeId = 4, available = true, result = "faltan_datos"),
            5L to FitDto(placeId = 5, available = false)
        )

        assertEquals(
            listOf("1", "2"),
            list.applyFilter(PlaceFilter(onlyFit = true), fits).map { it.id }
        )
        assertEquals(list, list.applyFilter(PlaceFilter(), fits))
    }

    @Test
    fun `onlyFit sin resultados no deja pasar nada y se combina con el resto`() {
        val list = listOf(p(id = "1", name = "Cafe"), p(id = "2", name = "Museo"))
        assertEquals(emptyList(), list.applyFilter(PlaceFilter(onlyFit = true)))

        val fits = listOf(1L, 2L).associateWith {
            FitDto(placeId = it, available = true, result = "encaja")
        }
        assertEquals(
            listOf("2"),
            list.applyFilter(PlaceFilter(query = "museo", onlyFit = true), fits).map { it.id }
        )
    }

    @Test
    fun `activeCount incluye criterios y confirmados`() {
        assertEquals(1, PlaceFilter(criteria = setOf("acceso.entrada")).activeCount)
        assertEquals(
            3,
            PlaceFilter(criteria = setOf("acceso.entrada", "aseos.existe"), confirmedOnly = true).activeCount
        )
        assertEquals(1, PlaceFilter(criteria = setOf("acceso.entrada"), includePartial = true).activeCount)
    }

    @Test
    fun `toServerFilters traduce categorias y criterios sin necesidades`() {
        val server = PlaceFilter(
            categories = setOf(PlaceCategory.CAFE, PlaceCategory.MUSEUM),
            states = setOf(AccessibilityState.GREEN),
            criteria = setOf("acceso.entrada"),
            includePartial = true,
            confirmedOnly = true
        ).toServerFilters()
        assertEquals(setOf("cafe", "museum"), server.categories)
        assertEquals(setOf("acceso.entrada"), server.criteria)
        assertEquals(true, server.includePartial)
        assertEquals(true, server.confirmedOnly)
    }

    @Test
    fun `query substring match ignores surrounding whitespace in name`() {
        val f = PlaceFilter(query = "cafe")
        assertTrue(f.matches(p(name = "  cafe  ")))
        assertTrue(f.matches(p(name = "Mi Cafe Favorito")))
    }
}