package org.s3m4su.accesspath.ui.saved

import app.cash.turbine.test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
class SavedPlacesViewModelTest {

    @BeforeTest fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        TestResets.all()
    }
    @AfterTest fun teardown() {
        Dispatchers.resetMain()
        TestResets.all()
    }

    @Test
    fun `load success stores the saved places and clears loading`() = runTest {
        val places = listOf(
            Fixtures.place(id = "1", name = "Cafe Central"),
            Fixtures.place(id = "2", name = "Museo")
        )
        PlaceApi.savedPlacesOverride = { Result.success(places) }

        val vm = SavedPlacesViewModel()
        vm.load()

        assertFalse(vm.state.value.loading)
        assertEquals(places, vm.state.value.places)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `load failure stores an error and clears loading`() = runTest {
        PlaceApi.savedPlacesOverride = { Result.failure(RuntimeException("red caida")) }

        val vm = SavedPlacesViewModel()
        vm.load()

        assertFalse(vm.state.value.loading)
        assertNotNull(vm.state.value.error)
        assertTrue(vm.state.value.places.isEmpty())
    }

    @Test
    fun `empty list is not an error`() = runTest {
        PlaceApi.savedPlacesOverride = { Result.success(emptyList()) }

        val vm = SavedPlacesViewModel()

        assertFalse(vm.state.value.loading)
        assertTrue(vm.state.value.places.isEmpty())
        assertNull(vm.state.value.error)
    }

    @Test
    fun `load after a failure recovers and clears the error`() = runTest {
        val place = Fixtures.place(id = "1")
        var calls = 0
        PlaceApi.savedPlacesOverride = {
            calls++
            if (calls == 1) Result.failure(RuntimeException("red caida"))
            else Result.success(listOf(place))
        }

        val vm = SavedPlacesViewModel()
        assertNotNull(vm.state.value.error)

        vm.load()

        assertNull(vm.state.value.error)
        assertEquals(listOf(place), vm.state.value.places)
        assertEquals(2, calls)
    }

    @Test
    fun `unsave removes the place optimistically and calls the api`() = runTest {
        val place = Fixtures.place(id = "7", name = "Cafe Central")
        var calledId: Long? = null
        val vm = SavedPlacesViewModel(
            fetchSavedPlaces = { Result.success(listOf(place)) },
            unsavePlaceCall = { id ->
                calledId = id
                Result.success(Unit)
            }
        )

        vm.unsave(place)

        assertEquals(7L, calledId)
        assertTrue(vm.state.value.places.isEmpty())
        assertNull(vm.state.value.error)
    }

    @Test
    fun `unsave failure restores the previous list and stores the error`() = runTest {
        val place = Fixtures.place(id = "7")
        val vm = SavedPlacesViewModel(
            fetchSavedPlaces = { Result.success(listOf(place)) },
            unsavePlaceCall = { Result.failure(RuntimeException("no se pudo quitar")) }
        )

        vm.unsave(place)

        assertEquals(listOf(place), vm.state.value.places)
        assertNotNull(vm.state.value.error)
    }

    @Test
    fun `save adds the place optimistically and calls the api`() = runTest {
        val place = Fixtures.place(id = "9", name = "Museo")
        var calledId: Long? = null
        val vm = SavedPlacesViewModel(
            fetchSavedPlaces = { Result.success(emptyList()) },
            savePlaceCall = { id ->
                calledId = id
                Result.success(Unit)
            }
        )

        vm.save(place)

        assertEquals(9L, calledId)
        assertEquals(listOf(place), vm.state.value.places)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `save failure restores the previous list and stores the error`() = runTest {
        val place = Fixtures.place(id = "9")
        val vm = SavedPlacesViewModel(
            fetchSavedPlaces = { Result.success(emptyList()) },
            savePlaceCall = { Result.failure(RuntimeException("no se pudo guardar")) }
        )

        vm.save(place)

        assertTrue(vm.state.value.places.isEmpty())
        assertNotNull(vm.state.value.error)
    }

    @Test
    fun `save does not duplicate a place already in the list`() = runTest {
        val place = Fixtures.place(id = "9")
        val vm = SavedPlacesViewModel(
            fetchSavedPlaces = { Result.success(listOf(place)) },
            savePlaceCall = { Result.success(Unit) }
        )

        vm.save(place)

        assertEquals(1, vm.state.value.places.size)
    }

    @Test
    fun `unsave with a non numeric id stores an error and keeps the list`() = runTest {
        val place = Place(
            id = "no-es-un-id",
            name = "Cafe Central",
            address = "Av. Principal 123, Madrid",
            latitude = 40.4168,
            longitude = -3.7038
        )
        val vm = SavedPlacesViewModel(
            fetchSavedPlaces = { Result.success(listOf(place)) },
            unsavePlaceCall = { Result.success(Unit) }
        )

        vm.unsave(place)

        assertEquals(listOf(place), vm.state.value.places)
        assertNotNull(vm.state.value.error)
    }

    @Test
    fun `state emits distinct values via flow`() = runTest {
        val place = Fixtures.place(id = "1")
        val vm = SavedPlacesViewModel(
            fetchSavedPlaces = { Result.success(listOf(place)) },
            unsavePlaceCall = { Result.success(Unit) }
        )

        vm.state.test {
            // La carga del init ya se ha hecho: el primer valor emitido es el
            // estado actual con los sitios guardados.
            assertEquals(listOf(place), awaitItem().places)
            vm.unsave(place)
            assertEquals(emptyList<Place>(), awaitItem().places)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `load enriquece con apto para mi cuando hay sesion`() = runTest {
        AuthRepository.loginOverride = { _, _ ->
            Result.success(org.s3m4su.accesspath.data.auth.LoginResponse("t", "r", Fixtures.testUser))
        }
        AuthRepository.login("a@b.com", "x")
        PlaceApi.savedPlacesOverride = { Result.success(listOf(Fixtures.place(id = "3"))) }
        FitApi.forPlacesOverride = { ids ->
            Result.success(ids.map { FitDto(placeId = it, available = true, result = "con_reservas", label = "Con reservas") })
        }
        val vm = SavedPlacesViewModel()
        assertEquals("con_reservas", vm.state.value.fitByPlaceId[3L]?.result)
    }
}
