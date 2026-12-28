package org.s3m4su.accesspath.data.api

import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState
import org.s3m4su.accesspath.data.auth.LoginResponse
import org.s3m4su.accesspath.data.auth.SignupRequest
import org.s3m4su.accesspath.data.legal.LEGAL_VERSION
import org.s3m4su.accesspath.test.FakeSettings
import org.s3m4su.accesspath.test.Fixtures
import org.s3m4su.accesspath.test.testHttpClient
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionApiTest {

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    @BeforeTest fun setup() = AuthRepository.reset(FakeSettings())
    @AfterTest fun teardown() = AuthRepository.reset(FakeSettings())

    private suspend fun loginAs() {
        AuthRepository.loginOverride = { _, _ -> Result.success(LoginResponse("t", "r", Fixtures.testUser)) }
        AuthRepository.login("a@b.com", "x")
    }

    @Test
    fun `signup posts consent and the terms version`() = runTest {
        var body = ""
        var path = ""
        val client = testHttpClient({ req ->
            path = req.url.encodedPath
            body = req.body.toByteArray().decodeToString()
            respond("""{"message":"ok"}""", HttpStatusCode.Accepted, jsonHeaders)
        })
        val r = AuthApi.signup(SignupRequest("ana", "a@b.com", "1234567890", true, true, LEGAL_VERSION), client)
        assertTrue(r.isSuccess)
        assertEquals("/api/v1/auth/signup", path)
        assertTrue(body.contains("\"age_confirmed\":true"))
        assertTrue(body.contains("\"accept_terms\":true"))
        assertTrue(body.contains("\"terms_version\":\"$LEGAL_VERSION\""))
    }

    @Test
    fun `logout posts the refresh token`() = runTest {
        var body = ""
        val client = testHttpClient({ req ->
            assertEquals(HttpMethod.Post, req.method)
            assertEquals("/api/v1/auth/logout", req.url.encodedPath)
            body = req.body.toByteArray().decodeToString()
            respond("", HttpStatusCode.NoContent)
        })
        assertTrue(AuthApi.logout("refresh-1", client).isSuccess)
        assertTrue(body.contains("\"refresh_token\":\"refresh-1\""))
    }

    @Test
    fun `changePassword returns the new token pair`() = runTest {
        val client = testHttpClient({
            respond("""{"token":"n","refresh_token":"nr"}""", HttpStatusCode.OK, jsonHeaders)
        })
        val r = AuthApi.changePassword("actual", "nueva-clave-10", client)
        assertEquals("nr", r.getOrThrow().refreshToken)
    }

    @Test
    fun `forgotPassword succeeds with the neutral 202`() = runTest {
        val client = testHttpClient({ respond("""{"message":"x"}""", HttpStatusCode.Accepted, jsonHeaders) })
        assertTrue(AuthApi.forgotPassword("a@b.com", client).isSuccess)
    }

    // ---- refreshSession ----

    @Test
    fun `refresh success stores the rotated tokens`() = runTest {
        loginAs()
        val client = testHttpClient({ respond("""{"token":"t2","refresh_token":"r2"}""", HttpStatusCode.OK, jsonHeaders) })
        val tokens = refreshSession(client, "r")
        assertEquals("r2", tokens?.refreshToken)
        assertEquals("r2", AuthRepository.refreshToken)
        assertEquals("t2", AuthRepository.token)
    }

    @Test
    fun `refresh 401 closes the session`() = runTest {
        loginAs()
        val client = testHttpClient({ respond("""{"error":"sesión no válida"}""", HttpStatusCode.Unauthorized, jsonHeaders) })
        assertNull(refreshSession(client, "r"))
        assertEquals(AuthState.Unauthenticated, AuthRepository.state.value)
        assertNull(AuthRepository.refreshToken)
    }

    @Test
    fun `refresh 429 and 5xx keep the session`() = runTest {
        loginAs()
        for (status in listOf(HttpStatusCode.TooManyRequests, HttpStatusCode.InternalServerError, HttpStatusCode.BadGateway)) {
            val client = testHttpClient({ respondError(status) })
            assertNull(refreshSession(client, "r"))
            assertTrue(AuthRepository.state.value is AuthState.Authenticated, "status $status no debe cerrar sesión")
        }
    }

    @Test
    fun `refresh network failure keeps the session`() = runTest {
        loginAs()
        val client = testHttpClient({ throw RuntimeException("sin red") })
        assertNull(refreshSession(client, "r"))
        assertTrue(AuthRepository.state.value is AuthState.Authenticated)
    }

    @Test
    fun `refresh without any token closes the session`() = runTest {
        val client = testHttpClient({ respond("{}", HttpStatusCode.OK, jsonHeaders) })
        assertNull(refreshSession(client, null))
    }
}
