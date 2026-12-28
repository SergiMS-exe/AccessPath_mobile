package org.s3m4su.accesspath.data.auth

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.s3m4su.accesspath.test.FakeSettings
import org.s3m4su.accesspath.test.Fixtures
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthRepositoryTest {

    @BeforeTest fun setup() = AuthRepository.reset(FakeSettings())
    @AfterTest fun teardown() = AuthRepository.reset(FakeSettings())

    @Test
    fun `start state is Unauthenticated when Settings is empty`() = runTest {
        assertEquals(AuthState.Unauthenticated, AuthRepository.state.value)
        assertNull(AuthRepository.token)
        assertNull(AuthRepository.refreshToken)
    }

    @Test
    fun `start state is Authenticated when Settings has valid token and user`() = runTest {
        AuthRepository.settingsOverride = FakeSettings().apply {
            putString("auth_token", "abc")
            putString("auth_refresh_token", "xyz")
            putString("auth_user", """{"id":1,"code":"A","username":"ana","email":"a@b.com","created_at":"2026-01-01T00:00:00Z"}""")
        }
        AuthRepository.reset()
        val s = AuthRepository.state.value
        assertTrue(s is AuthState.Authenticated)
        assertEquals("abc", (s as AuthState.Authenticated).token)
        assertEquals("ana", s.user.username)
    }

    @Test
    fun `start state clears corrupted user JSON and falls back to Unauthenticated`() = runTest {
        AuthRepository.settingsOverride = FakeSettings().apply {
            putString("auth_token", "abc")
            putString("auth_user", "{ esto no es JSON valido }")
        }
        AuthRepository.reset()
        assertEquals(AuthState.Unauthenticated, AuthRepository.state.value)
    }

    @Test
    fun `login success persists tokens and emits Authenticated`() = runTest {
        AuthRepository.loginOverride = { _, _ ->
            Result.success(LoginResponse(token = "t", refreshToken = "r", user = Fixtures.testUser))
        }
        AuthRepository.state.test {
            assertEquals(AuthState.Unauthenticated, awaitItem())
            AuthRepository.login("a@b.com", "1234")
            val s = awaitItem()
            assertTrue(s is AuthState.Authenticated)
            assertEquals("ana", (s as AuthState.Authenticated).user.username)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `login failure does not change state`() = runTest {
        AuthRepository.loginOverride = { _, _ -> Result.failure(RuntimeException("bad")) }
        AuthRepository.login("a@b.com", "wrong")
        assertEquals(AuthState.Unauthenticated, AuthRepository.state.value)
        assertNull(AuthRepository.token)
    }

    @Test
    fun `tokens are stored in the secure storage and never in plain settings`() = runTest {
        AuthRepository.loginOverride = { _, _ ->
            Result.success(LoginResponse("t", "r", Fixtures.testUser))
        }
        AuthRepository.login("a@b.com", "1234")
        val settings = AuthRepository.settingsOverride as FakeSettings
        val secure = AuthRepository.secureOverride as InMemorySecureStorage
        assertEquals("t", secure.get("auth_token"))
        assertEquals("r", secure.get("auth_refresh_token"))
        assertTrue(!settings.hasKey("auth_token"))
        assertTrue(!settings.hasKey("auth_refresh_token"))
        assertTrue(!settings.hasKey("auth_user"))
    }

    @Test
    fun `legacy plain tokens are migrated without logging the user out`() = runTest {
        val legacy = FakeSettings().apply {
            putString("auth_token", "old-access")
            putString("auth_refresh_token", "old-refresh")
            putString("auth_user", """{"id":1,"code":"A","username":"ana","email":"a@b.com","created_at":"2026-01-01T00:00:00Z"}""")
        }
        val secure = InMemorySecureStorage()
        AuthRepository.settingsOverride = legacy
        AuthRepository.secureOverride = secure
        AuthRepository.reset()

        val s = AuthRepository.state.value
        assertTrue(s is AuthState.Authenticated)
        assertEquals("old-access", (s as AuthState.Authenticated).token)
        assertEquals("old-refresh", AuthRepository.refreshToken)
        assertEquals("old-access", secure.get("auth_token"))
        // La copia en claro desaparece.
        assertTrue(!legacy.hasKey("auth_token"))
        assertTrue(!legacy.hasKey("auth_refresh_token"))
        assertTrue(!legacy.hasKey("auth_user"))
    }

    @Test
    fun `logout clears every credential and revokes the session on the server`() = runTest {
        AuthRepository.loginOverride = { _, _ ->
            Result.success(LoginResponse("t", "r", Fixtures.testUser))
        }
        AuthRepository.login("a@b.com", "1234")
        val revoked = mutableListOf<String>()
        AuthRepository.revokeOverride = { revoked += it }
        val secure = AuthRepository.secureOverride as InMemorySecureStorage

        AuthRepository.logout()

        assertEquals(AuthState.Unauthenticated, AuthRepository.state.value)
        assertNull(secure.get("auth_token"))
        assertNull(secure.get("auth_refresh_token"))
        assertNull(secure.get("auth_user"))
        assertNull(AuthRepository.refreshToken)
        // La revocacion corre en segundo plano (Dispatchers.Default).
        repeat(50) { if (revoked.isEmpty()) kotlinx.coroutines.delay(20) }
        assertEquals(listOf("r"), revoked)
    }

    @Test
    fun `updateTokens keeps the same user and replaces both tokens`() = runTest {
        AuthRepository.loginOverride = { _, _ ->
            Result.success(LoginResponse("t", "r", Fixtures.testUser))
        }
        AuthRepository.login("a@b.com", "1234")
        AuthRepository.updateTokens("new-token", "new-refresh")
        assertEquals("new-token", AuthRepository.token)
        assertEquals("new-refresh", AuthRepository.refreshToken)
    }

    @Test
    fun `updateTokens is no-op when there is no authenticated user`() = runTest {
        AuthRepository.updateTokens("a", "b")
        assertEquals(AuthState.Unauthenticated, AuthRepository.state.value)
    }

    @Test
    fun `register flow persists user and emits Authenticated`() = runTest {
        AuthRepository.registerOverride = { _, _, _ ->
            Result.success(LoginResponse("t", "r", Fixtures.testUser))
        }
        AuthRepository.register("ana", "a@b.com", "1234")
        assertTrue(AuthRepository.state.value is AuthState.Authenticated)
    }

    @Test
    fun `logout clears refreshToken from settings`() = runTest {
        val s = FakeSettings().apply { putString("auth_refresh_token", "sticky") }
        AuthRepository.settingsOverride = s
        AuthRepository.reset()
        AuthRepository.logout()
        assertNull(AuthRepository.refreshToken)
    }
}