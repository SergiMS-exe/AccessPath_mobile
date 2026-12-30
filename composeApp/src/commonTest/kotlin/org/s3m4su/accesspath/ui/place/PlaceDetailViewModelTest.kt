package org.s3m4su.accesspath.ui.place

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
import org.s3m4su.accesspath.test.Fixtures
import org.s3m4su.accesspath.test.TestResets
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class PlaceDetailViewModelTest {

    @BeforeTest fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        TestResets.all()
    }
    @AfterTest fun teardown() {
        Dispatchers.resetMain()
        TestResets.all()
    }

    @Test
    fun `initial state has loading=true and no detail`() = runTest {
        val vm = PlaceDetailViewModel()
        assertEquals(true, vm.state.value.loading)
        assertNull(vm.state.value.detail)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `load success stores data and clears loading`() = runTest {
        val detail = Fixtures.placeDetail()
        PlaceApi.detailOverride = { Result.success(detail) }
        ProfileApi.getOverride = { Result.success(UserProfile()) }

        val vm = PlaceDetailViewModel()
        vm.load(1L)

        assertEquals(false, vm.state.value.loading)
        assertEquals(detail, vm.state.value.detail)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `load failure stores generic error message and keeps loading=false`() = runTest {
        PlaceApi.detailOverride = { Result.failure(RuntimeException("red caida")) }
        ProfileApi.getOverride = { Result.success(UserProfile()) }

        val vm = PlaceDetailViewModel()
        vm.load(1L)

        assertEquals(false, vm.state.value.loading)
        assertNotNull(vm.state.value.error)
        assertNull(vm.state.value.detail)
    }

    @Test
    fun `load with profile failure still loads detail`() = runTest {
        val detail = Fixtures.placeDetail()
        PlaceApi.detailOverride = { Result.success(detail) }
        ProfileApi.getOverride = { Result.failure(RuntimeException("sin perfil")) }

        val vm = PlaceDetailViewModel()
        vm.load(1L)

        assertEquals(detail, vm.state.value.detail)
        assertEquals(emptySet(), vm.state.value.userNeeds)
    }

    @Test
    fun `load with profile populates userNeeds`() = runTest {
        PlaceApi.detailOverride = { Result.success(Fixtures.placeDetail()) }
        ProfileApi.getOverride = { Result.success(UserProfile(needs = listOf("silla", "ceguera"), hasConsent = true)) }

        val vm = PlaceDetailViewModel()
        vm.load(1L)

        assertEquals(setOf("silla", "ceguera"), vm.state.value.userNeeds)
    }

    @Test
    fun `load triggers loading state at the start`() = runTest {
        PlaceApi.detailOverride = { Result.success(Fixtures.placeDetail()) }
        ProfileApi.getOverride = { Result.success(UserProfile()) }
        val vm = PlaceDetailViewModel()
        vm.load(1L)
        assertEquals(false, vm.state.value.loading)
    }

    @Test
    fun `second load overwrites previous state`() = runTest {
        val first = Fixtures.placeDetail(id = 1, name = "Cafe A")
        val second = Fixtures.placeDetail(id = 2, name = "Cafe B")
        var callCount = 0
        PlaceApi.detailOverride = {
            callCount++
            Result.success(if (callCount == 1) first else second)
        }
        ProfileApi.getOverride = { Result.success(UserProfile()) }

        val vm = PlaceDetailViewModel()
        vm.load(1L)
        vm.load(2L)
        assertEquals(second, vm.state.value.detail)
        assertEquals(2, callCount)
    }

    @Test
    fun `load con sesion guarda el resultado de apto para mi`() = runTest {
        AuthRepository.loginOverride = { _, _ ->
            Result.success(org.s3m4su.accesspath.data.auth.LoginResponse("t", "r", Fixtures.testUser))
        }
        AuthRepository.login("a@b.com", "x")
        PlaceApi.detailOverride = { Result.success(Fixtures.placeDetail()) }
        ProfileApi.getOverride = { Result.success(UserProfile(needs = listOf("silla"), hasConsent = true)) }
        FitApi.forPlaceOverride = { id ->
            Result.success(FitDto(placeId = id, available = true, result = "faltan_datos", label = "Faltan datos"))
        }
        PlaceApi.savedPlacesOverride = { Result.success(emptyList()) }
        val vm = PlaceDetailViewModel()
        vm.load(1L)
        assertEquals("faltan_datos", vm.state.value.fit?.result)
    }

    private suspend fun loginAndStubLoad() {
        AuthRepository.loginOverride = { _, _ ->
            Result.success(org.s3m4su.accesspath.data.auth.LoginResponse("t", "r", Fixtures.testUser))
        }
        AuthRepository.login("a@b.com", "x")
        PlaceApi.detailOverride = { Result.success(Fixtures.placeDetail()) }
        ProfileApi.getOverride = { Result.success(UserProfile()) }
        FitApi.forPlaceOverride = { id -> Result.success(FitDto(placeId = id)) }
        PlaceApi.savedPlacesOverride = { Result.success(listOf(Fixtures.place(id = "1"))) }
    }

    @Test
    fun `con sesion se sabe si el sitio esta guardado y se puede quitar`() = runTest {
        loginAndStubLoad()
        var removed: Long? = null
        val vm = PlaceDetailViewModel(
            unsavePlaceCall = { id ->
                removed = id
                Result.success(Unit)
            }
        )
        vm.load(1L)
        assertEquals(true, vm.state.value.isSaved)

        vm.toggleSaved()

        assertEquals(1L, removed)
        assertEquals(false, vm.state.value.isSaved)
        assertNull(vm.state.value.savedError)
    }

    @Test
    fun `si falla quitar de guardados se vuelve atras y se avisa`() = runTest {
        loginAndStubLoad()
        val vm = PlaceDetailViewModel(
            unsavePlaceCall = { Result.failure(RuntimeException("sin red")) }
        )
        vm.load(1L)
        vm.toggleSaved()

        assertEquals(true, vm.state.value.isSaved)
        assertNotNull(vm.state.value.savedError)
    }

    @Test
    fun `sin sesion no se ofrece guardar`() = runTest {
        PlaceApi.detailOverride = { Result.success(Fixtures.placeDetail()) }
        ProfileApi.getOverride = { Result.success(UserProfile()) }
        PlaceApi.savedPlacesOverride = { error("no deberia llamarse sin sesion") }
        val vm = PlaceDetailViewModel()
        vm.load(1L)
        assertNull(vm.state.value.isSaved)
    }

    @Test
    fun `sin sesion no se pide apto para mi`() = runTest {
        PlaceApi.detailOverride = { Result.success(Fixtures.placeDetail()) }
        ProfileApi.getOverride = { Result.success(UserProfile()) }
        FitApi.forPlaceOverride = { error("no deberia llamarse sin sesion") }
        val vm = PlaceDetailViewModel()
        vm.load(1L)
        assertNull(vm.state.value.fit)
    }
}