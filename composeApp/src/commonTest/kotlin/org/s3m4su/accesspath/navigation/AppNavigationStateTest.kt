package org.s3m4su.accesspath.navigation

import org.s3m4su.accesspath.location.Location
import org.s3m4su.accesspath.test.Fixtures
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.defaultLocation
import org.s3m4su.accesspath.ui.place.ContributeEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppNavigationStateTest {

    @Test
    fun `arranca en la pantalla inicial y no permite pop en la raiz`() {
        val nav = AppNavigationState(AppScreen.Landing)

        assertEquals(listOf(AppScreen.Landing), nav.stack)
        assertEquals(AppScreen.Landing, nav.current)
        assertFalse(nav.canPop)

        nav.pop()
        assertEquals(AppScreen.Landing, nav.current)
    }

    @Test
    fun `push y pop mantienen el orden del stack`() {
        val place = Fixtures.place()
        val nav = AppNavigationState(AppScreen.Landing)

        nav.push(AppScreen.Detail(place))
        nav.push(AppScreen.Contribute(place, ContributeEntry.Photo))
        assertTrue(nav.canPop)
        assertEquals(AppScreen.Contribute(place, ContributeEntry.Photo), nav.current)

        nav.pop()
        assertEquals(AppScreen.Detail(place), nav.current)

        nav.pop()
        assertEquals(AppScreen.Landing, nav.current)
        assertFalse(nav.canPop)
    }

    @Test
    fun `resetTo exige al menos una pantalla`() {
        val nav = AppNavigationState(AppScreen.Landing)

        assertFailsWith<IllegalArgumentException> { nav.resetTo() }
    }

    @Test
    fun `login y logout resetean el stack`() {
        val nav = AppNavigationState(AppScreen.Auth)

        nav.onAuthenticated()
        assertEquals(listOf(AppScreen.Landing), nav.stack)

        nav.onLoggedOut()
        assertEquals(listOf(AppScreen.Auth), nav.stack)
    }

    @Test
    fun `los destinos del drawer sustituyen el stack sin apilar`() {
        val nav = AppNavigationState(AppScreen.Landing)
        nav.push(AppScreen.Detail(Fixtures.place()))

        nav.onDrawerItemSelected(DrawerMenuItem.SAVED_PLACES)
        assertEquals(listOf(AppScreen.Landing, AppScreen.SavedPlaces), nav.stack)

        nav.onDrawerItemSelected(DrawerMenuItem.SETTINGS)
        assertEquals(listOf(AppScreen.Landing, AppScreen.Settings), nav.stack)

        nav.onDrawerItemSelected(DrawerMenuItem.HOME)
        assertEquals(listOf(AppScreen.Landing, AppScreen.Home), nav.stack)

        nav.onDrawerItemSelected(DrawerMenuItem.MY_REVIEWS)
        assertEquals(listOf(AppScreen.Landing, AppScreen.MyReviews), nav.stack)

        nav.onDrawerItemSelected(DrawerMenuItem.MAP)
        assertEquals(listOf(AppScreen.Landing), nav.stack)
    }

    @Test
    fun `lugares se abre alrededor del ultimo centro del mapa`() {
        val nav = AppNavigationState(AppScreen.Landing)

        nav.onDrawerItemSelected(DrawerMenuItem.PLACES)
        assertEquals(listOf(AppScreen.Landing, AppScreen.NearbyPlaces(defaultLocation)), nav.stack)

        nav.mapCenter = Location(40.4, -3.7)
        nav.onDrawerItemSelected(DrawerMenuItem.PLACES)
        assertEquals(
            listOf(AppScreen.Landing, AppScreen.NearbyPlaces(Location(40.4, -3.7))),
            nav.stack
        )
    }

    @Test
    fun `clasifica correctamente las pantallas modales`() {
        val place = Fixtures.place()

        assertTrue(AppScreen.Detail(place).isModal)
        assertTrue(AppScreen.Contribute(place).isModal)
        assertTrue(AppScreen.Profile.isModal)
        assertTrue(AppScreen.Priorities.isModal)
        assertTrue(AppScreen.Settings.isModal)
        assertTrue(AppScreen.SavedPlaces.isModal)
        assertTrue(AppScreen.Home.isModal)
        assertTrue(AppScreen.MyReviews.isModal)

        assertFalse(AppScreen.Auth.isModal)
        assertFalse(AppScreen.Landing.isModal)
        assertFalse(AppScreen.NearbyPlaces(Location(43.4, -5.8)).isModal)
    }
}
