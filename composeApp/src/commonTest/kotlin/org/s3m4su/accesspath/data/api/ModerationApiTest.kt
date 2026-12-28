package org.s3m4su.accesspath.data.api

import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.s3m4su.accesspath.test.testHttpClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ModerationApiTest {
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    @Test
    fun `report posts target, reason and details`() = runTest {
        var method: HttpMethod? = null
        var path = ""
        var body = ""
        val client = testHttpClient({ req ->
            method = req.method
            path = req.url.encodedPath
            body = req.body.toByteArray().decodeToString()
            respond("", HttpStatusCode.Accepted)
        })
        val result = AccountApi.report(
            ReportRequest(
                targetType = ReportTarget.PLACE.key,
                targetId = 12,
                reason = ReportReason.FALSE_INFO.key,
                details = "horario incorrecto"
            ),
            client
        )
        assertTrue(result.isSuccess)
        assertEquals(HttpMethod.Post, method)
        assertEquals("/api/v1/reports", path)
        assertTrue(body.contains("\"target_type\":\"place\""))
        assertTrue(body.contains("\"target_id\":12"))
        assertTrue(body.contains("\"reason\":\"falso\""))
        assertTrue(body.contains("\"details\":\"horario incorrecto\""))
    }

    @Test
    fun `listBlocks parses blocked users and unblock deletes by id`() = runTest {
        var deletePath = ""
        var method: HttpMethod? = null
        val client = testHttpClient({ req ->
            if (req.method == HttpMethod.Get) {
                respond(
                    """{"data":[{"user_id":5,"username":"marta","created_at":"2026-09-01T10:00:00Z"}],"error":null}""",
                    HttpStatusCode.OK,
                    jsonHeaders
                )
            } else {
                method = req.method
                deletePath = req.url.encodedPath
                respond("", HttpStatusCode.NoContent)
            }
        })
        val users = AccountApi.listBlocks(client).getOrThrow()
        assertEquals(1, users.size)
        assertEquals(5L, users.first().userId)
        assertEquals("marta", users.first().username)

        assertTrue(AccountApi.unblock(5L, client).isSuccess)
        assertEquals(HttpMethod.Delete, method)
        assertEquals("/api/v1/me/blocks/5", deletePath)
    }

    @Test
    fun `blockAuthorOf posts submission id`() = runTest {
        var body = ""
        var path = ""
        val client = testHttpClient({ req ->
            body = req.body.toByteArray().decodeToString()
            path = req.url.encodedPath
            respond("", HttpStatusCode.NoContent)
        })
        assertTrue(AccountApi.blockAuthorOf(77L, client).isSuccess)
        assertEquals("/api/v1/me/blocks", path)
        assertTrue(body.contains("\"submission_id\":77"))
    }
}
