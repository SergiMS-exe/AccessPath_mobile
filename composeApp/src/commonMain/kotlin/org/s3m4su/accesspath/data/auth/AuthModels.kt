package org.s3m4su.accesspath.data.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class RegisterRequest(
    val username: String,
    val email: String,
    val password: String
)

@Serializable
data class SignupRequest(
    val username: String,
    val email: String,
    val password: String,
    @SerialName("age_confirmed") val ageConfirmed: Boolean,
    @SerialName("accept_terms") val acceptTerms: Boolean,
    @SerialName("terms_version") val termsVersion: String
)

@Serializable
data class ForgotPasswordRequest(val email: String)

@Serializable
data class ChangePasswordRequest(
    @SerialName("current_password") val currentPassword: String,
    @SerialName("new_password") val newPassword: String
)

@Serializable
data class LogoutRequest(@SerialName("refresh_token") val refreshToken: String)

@Serializable
data class AuthUser(
    val id: Long,
    val code: String,
    val username: String,
    val email: String,
    @SerialName("created_at") val createdAt: String,
    /** Fecha de verificacion del correo; null si aun no esta confirmado. */
    @SerialName("email_verified_at") val emailVerifiedAt: String? = null
)

@Serializable
data class LoginResponse(
    val token: String,
    @SerialName("refresh_token") val refreshToken: String,
    val user: AuthUser
)

@Serializable
data class RefreshResponse(
    val token: String,
    @SerialName("refresh_token") val refreshToken: String
)
