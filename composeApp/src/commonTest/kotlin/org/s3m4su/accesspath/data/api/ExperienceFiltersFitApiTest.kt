package org.s3m4su.accesspath.data.api

import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.s3m4su.accesspath.test.testHttpClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExperienceFiltersFitApiTest {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private fun io.ktor.client.engine.mock.MockRequestHandleScope.ok(body: String) = respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))

    @Test
    fun `una peticion antigua solo con fotos no envia comentario ni campos nuevos`() {
        val body = Json.encodeToString(SubmissionRequestDto(placeId = 5, photos = listOf(PhotoInputDto("AAA"))))
        assertFalse(body.contains("comment"), "comentario ausente = no cambia")
        assertFalse(body.contains("answers"))
        assertFalse(body.contains("delete_photo_ids"))
    }

    @Test
    fun `comentario vacio se envia como borrado y las fotos llevan client_id y etiqueta`() {
        val req = SubmissionRequestDto(
            placeId = 5, comment = "",
            photos = listOf(PhotoInputDto("AAA", label = "entrada", description = "Puerta", clientId = "c1")),
            answers = listOf(AnswerInputDto(1, 2)),
            deletePhotoIds = listOf(9)
        )
        val body = Json { encodeDefaults = false }.encodeToString(req)
        assertTrue(body.contains("\"comment\":\"\""))
        assertTrue(body.contains("\"client_id\":\"c1\""))
        assertTrue(body.contains("\"label\":\"entrada\""))
        assertTrue(body.contains("\"delete_photo_ids\":[9]"))
    }

    @Test
    fun `my_submission llega en la ficha y se identifica sin username`() {
        val dto = json.decodeFromString<PlaceDetailDto>(
            """{"id":1,"name":"x","latitude":1.0,"longitude":2.0,"has_my_submission":true,
               "submissions":[{"id":9,"username":"otra","user_id":3,"photos":[]}],
               "my_submission":{"id":7,"comment":"hola","answers":[{"contribution_id":1,"criterion_id":2,"criterion_key":"aseos.existe","answer_option_id":13,"label":"Sí","outcome":"favorable"}],
               "photos":[{"id":4,"url":"u","thumb_url":"t","description":"Rampa","suggested_slot":"rampa"}]}}"""
        )
        val d = dto.toDomain()
        assertTrue(d.hasMySubmission)
        val mine = d.mySubmission!!
        assertEquals("hola", mine.comment)
        assertEquals(1, mine.answers.size)
        assertEquals("t", mine.photos.first().displayUrl)
        assertEquals("Rampa", mine.photos.first().altText("Marta"))
    }

    @Test
    fun `fotos antiguas sin miniatura ni descripcion siguen viendose con texto alternativo generico`() {
        val p = PhotoDto(1, "u", suggestedSlot = "entrada").toDomain()
        assertEquals("u", p.displayUrl)
        assertEquals("Foto de la entrada, de Marta", p.altText("Marta"))
    }

    @Test
    fun `los filtros viajan como parametros ordenados y sin filtros no se envia nada`() = runTest {
        var query: Map<String, List<String>> = emptyMap()
        val client = testHttpClient({ req ->
            query = req.url.parameters.entries().associate { it.key to it.value }
            ok("""{"data":[],"error":null}""")
        })
        PlaceApi.mapPins(1.0, 2.0, 3.0, 4.0, client)
        assertFalse("criteria" in query)

        PlaceApi.mapPins(
            1.0, 2.0, 3.0, 4.0, client,
            PlaceFilters(criteria = setOf("b.x", "a.y"), includePartial = true, confirmedOnly = true, categories = setOf("hotel", "cafe"))
        )
        assertEquals(listOf("a.y,b.x"), query["criteria"])
        assertEquals(listOf("cafe,hotel"), query["category"])
        assertEquals(listOf("true"), query["include_partial"])
        assertEquals(listOf("true"), query["confirmed_only"])

        PlaceApi.nearby(1.0, 2.0, client = client, filters = PlaceFilters(criteria = setOf("acceso.entrada")))
        assertEquals(listOf("acceso.entrada"), query["criteria"])
    }

    @Test
    fun `apto para mi no envia necesidades y deserializa el resultado`() = runTest {
        var path = ""
        var params: Map<String, List<String>> = emptyMap()
        val client = testHttpClient({ req ->
            path = req.url.encodedPath
            params = req.url.parameters.entries().associate { it.key to it.value }
            ok("""{"data":{"available":true,"result":"con_reservas","label":"Con reservas","met":[],"failed":[],
                "reservations":[{"criterion_key":"aseos.existe","prompt":"x","level":"preferible","state":"yellow","n_defined":2}],
                "unconfirmed":[],"not_applicable":[],"confirmations":2,"disclaimer":"Según lo que cuenta la comunidad"},"error":null}""")
        })
        val r = FitApi.forPlace(7, client).getOrThrow()
        assertEquals("/api/v1/me/places/7/fit", path)
        assertTrue(params.isEmpty(), "ninguna necesidad en la URL")
        assertEquals("con_reservas", r.result)
        assertEquals(1, r.reservations.size)

        FitApi.forPlaces(listOf(1, 2, 3), client)
        assertEquals(listOf("1,2,3"), params["place_ids"])
    }

    @Test
    fun `sin consentimiento el resultado indica que no esta disponible`() = runTest {
        val client = testHttpClient({ ok("""{"data":{"available":false,"reason":"no_consent"},"error":null}""") })
        val r = FitApi.forPlace(1, client).getOrThrow()
        assertFalse(r.available)
        assertEquals("no_consent", r.reason)
        assertNull(r.result)
    }
}
