package org.s3m4su.accesspath.data.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import org.s3m4su.accesspath.data.auth.ChangePasswordRequest
import org.s3m4su.accesspath.data.auth.ForgotPasswordRequest
import org.s3m4su.accesspath.data.auth.LoginRequest
import org.s3m4su.accesspath.data.auth.LoginResponse
import org.s3m4su.accesspath.data.auth.RefreshResponse
import org.s3m4su.accesspath.data.auth.RegisterRequest
import org.s3m4su.accesspath.data.auth.SignupRequest
import org.s3m4su.accesspath.data.auth.LogoutRequest

object AuthApi {
    suspend fun login(
        email: String,
        password: String,
        client: HttpClient = httpClient
    ): Result<LoginResponse> = apiCatching {
        client.post("$API_BASE_URL/api/v1/auth/login") {
            setBody(LoginRequest(email, password))
        }.body()
    }

    suspend fun register(
        username: String,
        email: String,
        password: String,
        client: HttpClient = httpClient
    ): Result<LoginResponse> = apiCatching {
        client.post("$API_BASE_URL/api/v1/auth/register") {
            setBody(RegisterRequest(username, email, password))
        }.body()
    }

    /** Alta con respuesta neutra (202): no revela si el email ya existia. */
    suspend fun signup(
        request: SignupRequest,
        client: HttpClient = httpClient
    ): Result<Unit> = apiCatching {
        client.post("$API_BASE_URL/api/v1/auth/signup") { setBody(request) }
        Unit
    }

    /** Revoca la sesion del refresh token en el servidor (idempotente). */
    suspend fun logout(
        refreshToken: String,
        client: HttpClient = httpClient
    ): Result<Unit> = apiCatching {
        client.post("$API_BASE_URL/api/v1/auth/logout") { setBody(LogoutRequest(refreshToken)) }
        Unit
    }

    /** Cierra todas las sesiones de la cuenta autenticada. */
    suspend fun logoutAll(client: HttpClient = httpClient): Result<Unit> = apiCatching {
        client.post("$API_BASE_URL/api/v1/auth/logout-all")
        Unit
    }

    /** Pide el correo de recuperacion; la respuesta es siempre la misma. */
    suspend fun forgotPassword(
        email: String,
        client: HttpClient = httpClient
    ): Result<Unit> = apiCatching {
        client.post("$API_BASE_URL/api/v1/auth/forgot-password") { setBody(ForgotPasswordRequest(email)) }
        Unit
    }

    /** Cambia la contrasena; el servidor devuelve una sesion nueva para este dispositivo. */
    suspend fun changePassword(
        current: String,
        next: String,
        client: HttpClient = httpClient
    ): Result<RefreshResponse> = apiCatching {
        client.post("$API_BASE_URL/api/v1/me/password") {
            setBody(ChangePasswordRequest(current, next))
        }.body()
    }

    /** Reenvia el correo de verificacion. */
    suspend fun resendVerification(client: HttpClient = httpClient): Result<Unit> = apiCatching {
        client.post("$API_BASE_URL/api/v1/me/verify-email/resend")
        Unit
    }
}
