package org.s3m4su.accesspath.data.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DeleteAccountRequest(val password: String)

@Serializable
data class ReportRequest(
    @SerialName("target_type") val targetType: String,
    @SerialName("target_id") val targetId: Long,
    val reason: String,
    val details: String = ""
)

@Serializable
data class BlockRequest(@SerialName("submission_id") val submissionId: Long)

/** Usuario bloqueado por la persona autenticada (solo alias, nunca email). */
@Serializable
data class BlockedUserDto(
    @SerialName("user_id") val userId: Long,
    val username: String = "",
    @SerialName("created_at") val createdAt: String? = null
)

/** Motivos de denuncia admitidos por el servidor, con su texto en pantalla. */
enum class ReportReason(val key: String, val label: String) {
    INAPPROPRIATE("inapropiado", "Contenido inapropiado u ofensivo"),
    PERSONAL_DATA("datos_personales", "Muestra datos personales (caras, matrículas…)"),
    FALSE_INFO("falso", "Información falsa"),
    SPAM("spam", "Spam o publicidad"),
    OTHER("otro", "Otro motivo")
}

/** Tipos de contenido que se pueden denunciar. */
enum class ReportTarget(val key: String) { COMMENT("comment"), PHOTO("photo"), PLACE("place") }

object AccountApi {
    @Volatile internal var deleteOverride: (suspend (String) -> Result<Unit>)? = null
    @Volatile internal var exportOverride: (suspend () -> Result<String>)? = null
    @Volatile internal var reportOverride: (suspend (ReportRequest) -> Result<Unit>)? = null
    @Volatile internal var blockOverride: (suspend (Long) -> Result<Unit>)? = null
    @Volatile internal var listBlocksOverride: (suspend () -> Result<List<BlockedUserDto>>)? = null
    @Volatile internal var unblockOverride: (suspend (Long) -> Result<Unit>)? = null

    /** Borra la cuenta y sus datos; exige la contrasena actual. */
    suspend fun deleteAccount(password: String, client: HttpClient = httpClient): Result<Unit> {
        deleteOverride?.let { return it(password) }
        return apiCatching {
            client.delete("$API_BASE_URL/api/v1/me/account") { setBody(DeleteAccountRequest(password)) }
            Unit
        }
    }

    /** Descarga todos los datos propios como JSON (texto). */
    suspend fun exportData(client: HttpClient = httpClient): Result<String> {
        exportOverride?.let { return it() }
        return apiCatching { client.get("$API_BASE_URL/api/v1/me/export").bodyAsText() }
    }

    suspend fun report(request: ReportRequest, client: HttpClient = httpClient): Result<Unit> {
        reportOverride?.let { return it(request) }
        return apiCatching {
            client.post("$API_BASE_URL/api/v1/reports") { setBody(request) }
            Unit
        }
    }

    /** Bloquea al autor de una valoracion (el servidor lo resuelve por submission). */
    suspend fun blockAuthorOf(submissionId: Long, client: HttpClient = httpClient): Result<Unit> {
        blockOverride?.let { return it(submissionId) }
        return apiCatching {
            client.post("$API_BASE_URL/api/v1/me/blocks") { setBody(BlockRequest(submissionId)) }
            Unit
        }
    }

    /** Lista los usuarios bloqueados por la persona autenticada. */
    suspend fun listBlocks(client: HttpClient = httpClient): Result<List<BlockedUserDto>> {
        listBlocksOverride?.let { return it() }
        return apiCatching {
            client.get("$API_BASE_URL/api/v1/me/blocks")
                .body<ApiResponse<List<BlockedUserDto>>>().data.orEmpty()
        }
    }

    /** Desbloquea a un usuario por su id. */
    suspend fun unblock(userId: Long, client: HttpClient = httpClient): Result<Unit> {
        unblockOverride?.let { return it(userId) }
        return apiCatching {
            client.delete("$API_BASE_URL/api/v1/me/blocks/$userId")
            Unit
        }
    }
}
