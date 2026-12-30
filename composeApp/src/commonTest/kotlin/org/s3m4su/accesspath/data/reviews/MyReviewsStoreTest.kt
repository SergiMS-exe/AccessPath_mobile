package org.s3m4su.accesspath.data.reviews

import kotlinx.coroutines.test.runTest
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthUser
import org.s3m4su.accesspath.data.auth.LoginResponse
import org.s3m4su.accesspath.data.dayMonthEs
import org.s3m4su.accesspath.test.FakeSettings
import org.s3m4su.accesspath.test.Fixtures
import org.s3m4su.accesspath.test.TestResets
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MyReviewsStoreTest {

    @BeforeTest fun setup() = TestResets.all()
    @AfterTest fun teardown() = TestResets.all()

    private suspend fun loginAs(user: AuthUser) {
        AuthRepository.loginOverride = { _, _ -> Result.success(LoginResponse("t", "r", user)) }
        AuthRepository.login("a@b.com", "x")
    }

    private fun ids() = MyReviewsStore.items.value.map { it.placeId }

    @Test
    fun `record guarda el sitio con su fecha y lo mas reciente va primero`() {
        MyReviewsStore.nowOverride = { "2026-12-12T10:00:00Z" }
        MyReviewsStore.record(Fixtures.place(id = "1", name = "Biblioteca"))
        MyReviewsStore.record(Fixtures.place(id = "2", name = "Museo"))

        assertEquals(listOf("2", "1"), ids())
        val first = MyReviewsStore.items.value.last()
        assertEquals("Biblioteca", first.name)
        assertEquals("2026-12-12T10:00:00Z", first.reviewedAt)
    }

    @Test
    fun `volver a valorar un sitio no lo duplica y lo sube al principio`() {
        MyReviewsStore.record(Fixtures.place(id = "1"))
        MyReviewsStore.record(Fixtures.place(id = "2"))
        MyReviewsStore.record(Fixtures.place(id = "1", name = "Nombre nuevo"))

        assertEquals(listOf("1", "2"), ids())
        assertEquals("Nombre nuevo", MyReviewsStore.items.value.first().name)
    }

    @Test
    fun `guarda como mucho 50 sitios`() {
        (1..55).forEach { MyReviewsStore.record(Fixtures.place(id = it.toString())) }

        assertEquals(50, ids().size)
        assertEquals("55", ids().first())
        assertEquals("6", ids().last())
    }

    @Test
    fun `el historial sobrevive a reiniciar la app`() {
        val settings = FakeSettings()
        MyReviewsStore.reset(settings)
        MyReviewsStore.record(Fixtures.place(id = "1"))

        MyReviewsStore.reset(settings)
        assertTrue(ids().isEmpty())
        MyReviewsStore.refresh()
        assertEquals(listOf("1"), ids())
    }

    @Test
    fun `cada cuenta tiene su propio historial`() = runTest {
        loginAs(Fixtures.testUser)
        MyReviewsStore.record(Fixtures.place(id = "1"))

        loginAs(Fixtures.testUser.copy(id = 2L))
        MyReviewsStore.refresh()
        assertTrue(ids().isEmpty())
        MyReviewsStore.record(Fixtures.place(id = "2"))
        assertEquals(listOf("2"), ids())

        loginAs(Fixtures.testUser)
        MyReviewsStore.refresh()
        assertEquals(listOf("1"), ids())
    }

    @Test
    fun `clear borra el historial guardado`() {
        MyReviewsStore.record(Fixtures.place(id = "1"))
        MyReviewsStore.clear()
        assertTrue(ids().isEmpty())
        MyReviewsStore.refresh()
        assertTrue(ids().isEmpty())
    }

    @Test
    fun `un historial corrupto se trata como vacio`() {
        val settings = FakeSettings()
        settings.putString("recent_reviews", "esto no es json")
        MyReviewsStore.reset(settings)

        MyReviewsStore.refresh()

        assertTrue(ids().isEmpty())
    }

    @Test
    fun `la fecha real se puede mostrar y el sitio se puede volver a abrir`() {
        val place = Fixtures.place(id = "1")
        MyReviewsStore.record(place)

        val review = MyReviewsStore.items.value.single()
        assertNotNull(dayMonthEs(review.reviewedAt))
        assertEquals(place.latitude, review.toPlace().latitude)
        assertEquals(place.name, review.toPlace().name)
    }
}
