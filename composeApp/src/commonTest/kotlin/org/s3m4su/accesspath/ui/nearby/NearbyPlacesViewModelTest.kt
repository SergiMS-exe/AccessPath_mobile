package org.s3m4su.accesspath.ui.nearby

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.s3m4su.accesspath.data.NearbyPlace
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.test.Fixtures
import org.s3m4su.accesspath.test.TestResets
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class NearbyPlacesViewModelTest {

    @BeforeTest fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        TestResets.all()
    }
    @AfterTest fun teardown() {
        Dispatchers.resetMain()
        TestResets.all()
    }

    private fun nearby(place: Place, distanceKm: Double) =
        NearbyPlace(place = place, distanceKm = distanceKm)

    @Test
    fun `initial state is empty and not loading`() = runTest {
        val vm = NearbyPlacesViewModel()
        assertFalse(vm.state.value.loading)
        assertTrue(vm.state.value.places.isEmpty())
        assertNull(vm.state.value.error)
    }

    @Test
    fun `load success stores the nearby places and clears loading`() = runTest {
        val places = listOf(
            nearby(Fixtures.place(id = "1", name = "Cafe Central"), 0.35),
            nearby(Fixtures.place(id = "2", name = "Museo"), 1.2)
        )
        PlaceApi.nearbyOverride = { _, _, _ -> Result.success(places) }

        val vm = NearbyPlacesViewModel()
        vm.load(40.4168, -3.7038, radiusKm = 5.0)

        assertFalse(vm.state.value.loading)
        assertEquals(places, vm.state.value.places)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `load sends the coordinates and the radius to the api`() = runTest {
        var lat = 0.0
        var lng = 0.0
        var radius = 0.0
        PlaceApi.nearbyOverride = { la, lo, r ->
            lat = la
            lng = lo
            radius = r
            Result.success(emptyList())
        }

        val vm = NearbyPlacesViewModel()
        vm.load(43.3619, -5.8494)

        assertEquals(43.3619, lat)
        assertEquals(-5.8494, lng)
        // Radio por defecto: 5 km.
        assertEquals(5.0, radius)
    }

    @Test
    fun `load failure stores an error and clears loading`() = runTest {
        PlaceApi.nearbyOverride = { _, _, _ -> Result.failure(RuntimeException("red caida")) }

        val vm = NearbyPlacesViewModel()
        vm.load(40.4168, -3.7038)

        assertFalse(vm.state.value.loading)
        assertNotNull(vm.state.value.error)
        assertTrue(vm.state.value.places.isEmpty())
    }

    @Test
    fun `empty list is not an error`() = runTest {
        PlaceApi.nearbyOverride = { _, _, _ -> Result.success(emptyList()) }

        val vm = NearbyPlacesViewModel()
        vm.load(40.4168, -3.7038)

        assertFalse(vm.state.value.loading)
        assertTrue(vm.state.value.places.isEmpty())
        assertNull(vm.state.value.error)
    }

    @Test
    fun `retry repeats the last request and can recover`() = runTest {
        var calls = 0
        val place = nearby(Fixtures.place(id = "1"), 0.4)
        PlaceApi.nearbyOverride = { _, _, _ ->
            calls++
            if (calls == 1) Result.failure(RuntimeException("red caida"))
            else Result.success(listOf(place))
        }

        val vm = NearbyPlacesViewModel()
        vm.load(40.4168, -3.7038, radiusKm = 3.0)
        assertNotNull(vm.state.value.error)

        vm.retry()

        assertNull(vm.state.value.error)
        assertEquals(listOf(place), vm.state.value.places)
        assertEquals(2, calls)
    }
}
