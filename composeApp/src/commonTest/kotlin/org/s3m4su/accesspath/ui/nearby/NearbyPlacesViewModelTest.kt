package org.s3m4su.accesspath.ui.nearby

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.s3m4su.accesspath.data.NearbyPlace
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.api.FitApi
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.data.auth.AuthRepository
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

    @Test
    fun `load requests first page with limit and offset 0`() = runTest {
        var capturedLimit = -1
        var capturedOffset = -1
        PlaceApi.nearbyPageOverride = { _, _, _, limit, offset ->
            capturedLimit = limit
            capturedOffset = offset
            Result.success(emptyList())
        }

        val vm = NearbyPlacesViewModel()
        vm.load(40.4168, -3.7038)

        assertEquals(org.s3m4su.accesspath.data.api.NEARBY_PAGE_SIZE, capturedLimit)
        assertEquals(0, capturedOffset)
        assertTrue(vm.state.value.endReached)
    }

    @Test
    fun `loadMore appends next page and stops when a short page arrives`() = runTest {
        val firstPage = (1..org.s3m4su.accesspath.data.api.NEARBY_PAGE_SIZE).map { i ->
            nearby(Fixtures.place(id = "$i", name = "Sitio $i"), i * 0.1)
        }
        val secondPage = (1..5).map { i ->
            nearby(Fixtures.place(id = "${100 + i}", name = "Extra $i"), 2.0 + i * 0.1)
        }
        var calls = 0
        var lastOffset = -1
        PlaceApi.nearbyPageOverride = { _, _, _, limit, offset ->
            calls++
            lastOffset = offset
            assertTrue(limit == org.s3m4su.accesspath.data.api.NEARBY_PAGE_SIZE)
            Result.success(if (offset == 0) firstPage else secondPage)
        }

        val vm = NearbyPlacesViewModel()
        vm.load(40.4168, -3.7038)
        assertFalse(vm.state.value.endReached)
        assertEquals(firstPage.size, vm.state.value.places.size)

        vm.loadMore()

        assertEquals(org.s3m4su.accesspath.data.api.NEARBY_PAGE_SIZE, lastOffset)
        assertEquals(firstPage + secondPage, vm.state.value.places)
        assertTrue(vm.state.value.endReached)

        // Ya no se piden mas paginas tras alcanzar el final.
        vm.loadMore()
        assertEquals(2, calls)
    }

    @Test
    fun `loadMore failure keeps loaded places and retry recovers`() = runTest {
        val firstPage = (1..org.s3m4su.accesspath.data.api.NEARBY_PAGE_SIZE).map { i ->
            nearby(Fixtures.place(id = "$i"), 0.5)
        }
        val secondPage = listOf(nearby(Fixtures.place(id = "99"), 1.5))
        var calls = 0
        PlaceApi.nearbyPageOverride = { _, _, _, _, offset ->
            calls++
            if (calls == 2) Result.failure(RuntimeException("red caida"))
            else Result.success(if (offset == 0) firstPage else secondPage)
        }

        val vm = NearbyPlacesViewModel()
        vm.load(40.4168, -3.7038)
        vm.loadMore()

        assertEquals(firstPage, vm.state.value.places)
        assertNotNull(vm.state.value.error)

        // Sin reintento explicito no se repite automaticamente: llamar a loadMore
        // con error pendiente es no-op.
        vm.loadMore()
        assertEquals(2, calls)

        vm.retry()
        assertNull(vm.state.value.error)
        assertEquals(firstPage + secondPage, vm.state.value.places)
        assertEquals(3, calls)
    }

    @Test
    fun `loadMore deduplicates places already loaded`() = runTest {
        val firstPage = (1..org.s3m4su.accesspath.data.api.NEARBY_PAGE_SIZE).map { i ->
            nearby(Fixtures.place(id = "$i"), 0.5)
        }
        val repeated = firstPage.take(2) + nearby(Fixtures.place(id = "99"), 1.5)
        PlaceApi.nearbyPageOverride = { _, _, _, _, offset ->
            Result.success(if (offset == 0) firstPage else repeated)
        }

        val vm = NearbyPlacesViewModel()
        vm.load(40.4168, -3.7038)
        vm.loadMore()

        val ids = vm.state.value.places.map { it.place.id }
        assertEquals(ids.distinct(), ids)
        assertEquals(org.s3m4su.accesspath.data.api.NEARBY_PAGE_SIZE + 1, ids.size)
    }

    @Test
    fun `load envia los filtros por criterio y categoria al api`() = runTest {
        var captured: org.s3m4su.accesspath.data.api.PlaceFilters? = null
        PlaceApi.nearbyPageWithFiltersOverride = { _, _, _, _, _, filters ->
            captured = filters
            Result.success(emptyList())
        }
        val vm = NearbyPlacesViewModel()
        val filters = org.s3m4su.accesspath.data.api.PlaceFilters(
            criteria = setOf("acceso.entrada"),
            includePartial = true,
            confirmedOnly = true,
            categories = setOf("cafe")
        )
        vm.load(40.4, -3.7, radiusKm = 2.0, filters = filters)
        assertEquals(filters, captured)
    }

    @Test
    fun `loadArea pide los sitios visibles del mapa y los ordena por distancia`() = runTest {
        var capturedBounds: List<Double>? = null
        var capturedFilters: org.s3m4su.accesspath.data.api.PlaceFilters? = null
        val far = Fixtures.place(id = "1", name = "Lejos")
        val near = Fixtures.place(id = "2", name = "Cerca")
        PlaceApi.mapPinsWithFiltersOverride = { minLat, maxLat, minLng, maxLng, filters ->
            capturedBounds = listOf(minLat, maxLat, minLng, maxLng)
            capturedFilters = filters
            Result.success(listOf(far, near))
        }
        val filters = org.s3m4su.accesspath.data.api.PlaceFilters(
            criteria = setOf("acceso.entrada"),
            categories = setOf("cafe")
        )
        val vm = NearbyPlacesViewModel()
        val bounds = org.s3m4su.accesspath.map.MapBounds(43.0, 44.0, -6.0, -5.0)
        vm.loadArea(
            bounds = bounds,
            center = org.s3m4su.accesspath.location.Location(43.3619, -5.8494),
            filters = filters
        )

        assertEquals(listOf(43.0, 44.0, -6.0, -5.0), capturedBounds)
        assertEquals(filters, capturedFilters)
        assertFalse(vm.state.value.loading)
        assertTrue(vm.state.value.endReached)
        assertEquals(setOf("1", "2"), vm.state.value.places.map { it.place.id }.toSet())
        assertTrue(vm.state.value.places.zipWithNext().all { (a, b) -> a.distanceKm <= b.distanceKm })
    }

    @Test
    fun `load enriquece con apto para mi cuando hay sesion`() = runTest {
        AuthRepository.loginOverride = { _, _ ->
            Result.success(org.s3m4su.accesspath.data.auth.LoginResponse("t", "r", Fixtures.testUser))
        }
        AuthRepository.login("a@b.com", "x")
        PlaceApi.nearbyOverride = { _, _, _ ->
            Result.success(listOf(nearby(Fixtures.place(id = "1"), 0.5)))
        }
        FitApi.forPlacesOverride = { ids ->
            Result.success(ids.map { FitDto(placeId = it, available = true, result = "encaja", label = "Encaja contigo") })
        }
        val vm = NearbyPlacesViewModel()
        vm.load(40.4, -3.7)
        val fit = vm.state.value.fitByPlaceId[1L]
        assertEquals("encaja", fit?.result)
    }
}
