package org.s3m4su.accesspath.ui.settings

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.s3m4su.accesspath.data.api.AccountApi
import org.s3m4su.accesspath.data.api.BlockedUserDto
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState
import org.s3m4su.accesspath.data.auth.LoginResponse
import org.s3m4su.accesspath.data.reviews.MyReviewsStore
import org.s3m4su.accesspath.test.Fixtures
import org.s3m4su.accesspath.test.TestResets
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {

    @BeforeTest fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        TestResets.all()
    }

    @AfterTest fun teardown() {
        Dispatchers.resetMain()
        TestResets.all()
    }

    private suspend fun loginAs() {
        AuthRepository.loginOverride = { _, _ -> Result.success(LoginResponse("t", "r", Fixtures.testUser)) }
        AuthRepository.login("a@b.com", "x")
    }

    @Test
    fun `delete account requires the password`() = runTest {
        var called = false
        AccountApi.deleteOverride = { called = true; Result.success(Unit) }
        val vm = AccountViewModel()
        vm.deleteAccount("")
        assertNotNull(vm.state.value.error)
        assertEquals(false, called)
    }

    @Test
    fun `delete account success clears the local session`() = runTest {
        loginAs()
        var sent: String? = null
        AccountApi.deleteOverride = { sent = it; Result.success(Unit) }
        val vm = AccountViewModel()
        vm.deleteAccount("mi-clave-segura")
        assertEquals("mi-clave-segura", sent)
        assertEquals(AuthState.Unauthenticated, AuthRepository.state.value)
        assertNull(AuthRepository.refreshToken)
    }

    @Test
    fun `delete account vacia el historial de valoraciones de esa cuenta`() = runTest {
        loginAs()
        MyReviewsStore.record(Fixtures.place(id = "1"))
        AccountApi.deleteOverride = { Result.success(Unit) }
        AccountViewModel().deleteAccount("mi-clave-segura")
        assertTrue(MyReviewsStore.items.value.isEmpty())

        // Tampoco queda guardado: si volviera a entrar, no apareceria.
        loginAs()
        MyReviewsStore.refresh()
        assertTrue(MyReviewsStore.items.value.isEmpty())
    }

    @Test
    fun `delete account failure keeps the session and shows the error`() = runTest {
        loginAs()
        MyReviewsStore.record(Fixtures.place(id = "1"))
        AccountApi.deleteOverride = { Result.failure(RuntimeException("credenciales invalidas")) }
        val vm = AccountViewModel()
        vm.deleteAccount("mala")
        assertTrue(AuthRepository.state.value is AuthState.Authenticated)
        assertEquals("credenciales invalidas", vm.state.value.error)
        assertEquals(1, MyReviewsStore.items.value.size)
        assertEquals(false, vm.state.value.busy)
    }

    @Test
    fun `export exposes the json to share and then consumes it`() = runTest {
        AccountApi.exportOverride = { Result.success("""{"user":{}}""") }
        val vm = AccountViewModel()
        vm.requestExport()
        assertEquals("""{"user":{}}""", vm.state.value.exportReady)
        vm.consumeExport()
        assertNull(vm.state.value.exportReady)
    }

    @Test
    fun `change password validates length and confirmation locally`() = runTest {
        val vm = AccountViewModel()
        vm.changePassword("actual", "corta", "corta")
        assertEquals("La contraseña nueva debe tener al menos 10 caracteres", vm.state.value.error)
        vm.changePassword("actual", "una-clave-larga", "otra-distinta")
        assertEquals("Las contraseñas nuevas no coinciden", vm.state.value.error)
        vm.changePassword("", "una-clave-larga", "una-clave-larga")
        assertEquals("Escribe tu contraseña actual", vm.state.value.error)
    }

    @Test
    fun `blocked users load and unblock removes the user`() = runTest {
        AccountApi.listBlocksOverride = {
            Result.success(listOf(BlockedUserDto(userId = 5, username = "marta", createdAt = "2026-09-01T10:00:00Z")))
        }
        var unblocked: Long? = null
        AccountApi.unblockOverride = { id ->
            unblocked = id
            Result.success(Unit)
        }
        val vm = AccountViewModel()
        vm.loadBlocked()
        assertEquals(1, vm.state.value.blockedUsers.size)
        assertEquals("marta", vm.state.value.blockedUsers.first().username)

        vm.unblock(5)
        assertEquals(5L, unblocked)
        assertTrue(vm.state.value.blockedUsers.isEmpty())
        assertEquals("Usuario desbloqueado.", vm.state.value.message)
    }

    @Test
    fun `blocked users failure keeps the previous list and shows an error`() = runTest {
        AccountApi.listBlocksOverride = { Result.failure(RuntimeException("sin red")) }
        val vm = AccountViewModel()
        vm.loadBlocked()
        assertEquals("sin red", vm.state.value.error)
        assertTrue(vm.state.value.blockedUsers.isEmpty())
        assertEquals(false, vm.state.value.blockedLoading)
    }
}
