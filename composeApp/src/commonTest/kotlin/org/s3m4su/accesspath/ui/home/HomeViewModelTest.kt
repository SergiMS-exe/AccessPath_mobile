package org.s3m4su.accesspath.ui.home

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.s3m4su.accesspath.data.accessibility.UserProfile
import org.s3m4su.accesspath.data.api.FitApi
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.data.api.ProfileApi
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.LoginResponse
import org.s3m4su.accesspath.test.Fixtures
import org.s3m4su.accesspath.test.TestResets
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @BeforeTest fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        TestResets.all()
        ProfileApi.getOverride = { Result.success(UserProfile(needs = listOf("silla"))) }
        PlaceApi.savedPlacesOverride = {
            Result.success((1..5).map { Fixtures.place(id = it.toString()) })
        }
    }

    @AfterTest fun teardown() {
        Dispatchers.resetMain()
        TestResets.all()
    }

    @Test
    fun `needSummary redacta lo que busca la persona`() {
        assertEquals(
            "Elige tus necesidades para buscar sitios pensados para ti",
            needSummary(emptyList())
        )
        assertEquals("Buscamos sitios para baja visión", needSummary(listOf("baja_vision")))
        assertEquals(
            "Buscamos sitios para silla de ruedas y movilidad reducida",
            needSummary(listOf("silla", "movilidad_reducida"))
        )
    }

    @Test
    fun `refresh carga el perfil y los tres primeros guardados`() = runTest {
        val vm = HomeViewModel()
        vm.refresh()

        assertEquals(listOf("silla"), vm.state.value.needs)
        assertEquals(listOf("1", "2", "3"), vm.state.value.saved.map { it.id })
        assertFalse(vm.state.value.savedLoading)
        assertNull(vm.state.value.savedError)
    }

    @Test
    fun `un fallo se cuenta y se puede reintentar`() = runTest {
        ProfileApi.getOverride = { Result.failure(RuntimeException("x")) }
        PlaceApi.savedPlacesOverride = { Result.failure(RuntimeException("red caida")) }
        val vm = HomeViewModel()
        vm.refresh()
        assertTrue(vm.state.value.profileFailed)
        assertEquals("red caida", vm.state.value.savedError)

        ProfileApi.getOverride = { Result.success(UserProfile()) }
        PlaceApi.savedPlacesOverride = { Result.success(emptyList()) }
        vm.loadProfile()
        vm.loadSaved()
        assertFalse(vm.state.value.profileFailed)
        assertEquals(emptyList<String>(), vm.state.value.needs)
        assertNull(vm.state.value.savedError)
    }

    @Test
    fun `con sesion pide si encajan solo los sitios que se muestran`() = runTest {
        AuthRepository.loginOverride = { _, _ ->
            Result.success(LoginResponse("t", "r", Fixtures.testUser))
        }
        AuthRepository.login("a@b.com", "x")
        var asked: List<Long> = emptyList()
        FitApi.forPlacesOverride = { ids ->
            asked = ids
            Result.success(ids.map { FitDto(placeId = it, available = true, result = "encaja") })
        }
        val vm = HomeViewModel()
        vm.refresh()

        assertEquals(listOf(1L, 2L, 3L), asked)
        assertEquals("encaja", vm.state.value.fitByPlaceId[1L]?.result)
    }

    @Test
    fun `al cambiar de cuenta no quedan datos de la anterior`() = runTest {
        val vm = HomeViewModel()
        vm.refresh()

        AuthRepository.loginOverride = { _, _ ->
            Result.success(LoginResponse("t", "r", Fixtures.testUser))
        }
        AuthRepository.login("a@b.com", "x")
        ProfileApi.getOverride = { Result.failure(RuntimeException("x")) }
        PlaceApi.savedPlacesOverride = { Result.failure(RuntimeException("x")) }
        vm.refresh()

        assertNull(vm.state.value.needs)
        assertTrue(vm.state.value.saved.isEmpty())
    }
}
