package org.s3m4su.accesspath.ui.nearby

import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.test.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaceSortTest {

    private val zoo = Fixtures.place(id = "1", name = "Zoo")
    private val arbol = Fixtures.place(id = "2", name = "\u00c1rbol")
    private val bar = Fixtures.place(id = "3", name = "bar")
    private val places = listOf(zoo, arbol, bar)
    private val distances = mapOf("1" to 0.1, "2" to 2.0)

    @Test
    fun `sorts by distance and leaves unknown distances last`() {
        assertEquals(listOf(zoo, arbol, bar), places.sortedFor(PlaceSort.DISTANCE, distances))
    }

    @Test
    fun `sorts by name ignoring case and accents`() {
        assertEquals(listOf(arbol, bar, zoo), places.sortedFor(PlaceSort.NAME, distances))
    }

    @Test
    fun `sorts by the state the person sees and then by distance`() {
        val sorted = places.sortedFor(PlaceSort.ACCESSIBILITY, distances) {
            if (it.id == "3") AccessibilityState.GREEN else AccessibilityState.RED
        }
        assertEquals(listOf(bar, zoo, arbol), sorted)
    }
}
