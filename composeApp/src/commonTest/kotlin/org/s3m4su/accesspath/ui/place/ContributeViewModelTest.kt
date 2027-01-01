package org.s3m4su.accesspath.ui.place

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.s3m4su.accesspath.data.accessibility.ContributionResult
import org.s3m4su.accesspath.data.accessibility.MyAnswer
import org.s3m4su.accesspath.data.accessibility.MySubmission
import org.s3m4su.accesspath.data.accessibility.SubmissionPhoto
import org.s3m4su.accesspath.data.api.ContributionApi
import org.s3m4su.accesspath.data.api.FormApi
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.data.api.SubmissionApi
import org.s3m4su.accesspath.data.api.SubmissionRequestDto
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.LoginResponse
import org.s3m4su.accesspath.test.Fixtures
import org.s3m4su.accesspath.test.TestResets
import org.s3m4su.accesspath.ui.components.PickedPhoto
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ContributeViewModelTest {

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

    private fun photo(id: Long, slot: String? = "entrada", desc: String? = "Puerta") =
        SubmissionPhoto(id = id, url = "https://img/$id", contributionId = null, suggestedSlot = slot, description = desc)

    private fun mine() = MySubmission(
        id = 50,
        comment = "Comentario previo",
        createdAt = "2026-09-15T10:00:00Z",
        answers = listOf(MyAnswer(1, 2, "aseos.existe", 3, "Sí", org.s3m4su.accesspath.data.accessibility.AnswerOutcome.FAVORABLE)),
        photos = listOf(photo(7), photo(8, slot = "rampa", desc = "Rampa"))
    )

    @Test
    fun `init loads next question`() = runTest {
        val q = Fixtures.nextQuestion()
        ContributionApi.nextQuestionOverride = { Result.success(q) }
        val vm = ContributeViewModel(placeId = 1L)
        assertEquals(false, vm.state.value.loading)
        assertEquals(q, vm.state.value.question)
    }

    @Test
    fun `init failure stores generic error message`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.failure(RuntimeException("offline")) }
        val vm = ContributeViewModel(placeId = 1L)
        assertEquals(false, vm.state.value.loading)
        assertNotNull(vm.state.value.error)
    }

    @Test
    fun `loads my submission when authenticated`() = runTest {
        loginAs()
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion(criterion = null)) }
        PlaceApi.detailOverride = { Result.success(Fixtures.placeDetail().copy(mySubmission = mine())) }

        val vm = ContributeViewModel(placeId = 1L)
        val s = vm.state.value
        assertEquals("Comentario previo", s.comment)
        assertEquals("Comentario previo", s.originalComment)
        assertEquals(1, s.answeredCount)
        assertEquals(2, s.keptExistingPhotos.size)
        assertEquals(false, s.loadingSubmission)
    }

    @Test
    fun `answer sends contribution and stores result`() = runTest {
        val criterion = Fixtures.criterion()
        val question = Fixtures.nextQuestion(criterion = criterion)
        val result = ContributionResult(
            contributionId = 42L,
            criterion = Fixtures.criterionScore(),
            dimension = Fixtures.dimension()
        )
        var calls = 0
        ContributionApi.nextQuestionOverride = {
            calls++
            Result.success(
                if (calls == 1) question
                else Fixtures.nextQuestion(criterion = null)
            )
        }
        ContributionApi.saveOverride = { Result.success(result) }

        val vm = ContributeViewModel(placeId = 1L)
        vm.answer(Fixtures.answerOption())

        assertEquals(1, vm.state.value.answeredCount)
        assertEquals(result, vm.state.value.lastResult)
        assertNull(vm.state.value.question?.criterion)
    }

    @Test
    fun `answer without a current question is a no-op`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion(criterion = null)) }
        ContributionApi.saveOverride = { error("should not be called") }
        val vm = ContributeViewModel(placeId = 1L)
        vm.answer(Fixtures.answerOption())
        assertEquals(0, vm.state.value.answeredCount)
    }

    @Test
    fun `answer failure stores error and does not increment count`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion()) }
        ContributionApi.saveOverride = { Result.failure(RuntimeException("no se pudo")) }

        val vm = ContributeViewModel(placeId = 1L)
        vm.answer(Fixtures.answerOption())

        assertEquals(false, vm.state.value.saving)
        assertNotNull(vm.state.value.error)
        assertEquals(0, vm.state.value.answeredCount)
    }

    @Test
    fun `undo deletes last contribution and reloads question`() = runTest {
        val criterion = Fixtures.criterion()
        val question = Fixtures.nextQuestion(criterion = criterion)
        val result = ContributionResult(
            contributionId = 42L,
            criterion = Fixtures.criterionScore(),
            dimension = Fixtures.dimension()
        )
        ContributionApi.nextQuestionOverride = { Result.success(question) }
        ContributionApi.saveOverride = { Result.success(result) }
        var deleteCalled = false
        ContributionApi.deleteOverride = {
            deleteCalled = true
            Result.success(result.copy(contributionId = null))
        }

        val vm = ContributeViewModel(placeId = 1L)
        vm.answer(Fixtures.answerOption())
        vm.undo()

        assertEquals(true, deleteCalled)
        assertEquals(0, vm.state.value.answeredCount)
        assertNull(vm.state.value.lastResult)
    }

    @Test
    fun `undo without lastResult is a no-op`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion(criterion = null)) }
        ContributionApi.deleteOverride = { error("should not be called") }
        val vm = ContributeViewModel(placeId = 1L)
        vm.undo()
    }

    @Test
    fun `addPhoto rejects blank and caps at six`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion(criterion = null)) }
        val vm = ContributeViewModel(placeId = 1L)
        vm.addPhoto(PickedPhoto("", 0))
        assertNotNull(vm.state.value.photoError)
        assertTrue(vm.state.value.newPhotos.isEmpty())

        repeat(MAX_EXPERIENCE_PHOTOS) { index ->
            vm.addPhoto(PickedPhoto("YWJj$index", 10))
        }
        assertEquals(MAX_EXPERIENCE_PHOTOS, vm.state.value.newPhotos.size)
        assertFalse(vm.state.value.canAddPhoto)
        vm.addPhoto(PickedPhoto("extra", 10))
        assertEquals(MAX_EXPERIENCE_PHOTOS, vm.state.value.newPhotos.size)
        assertNotNull(vm.state.value.photoError)
        assertTrue(vm.state.value.newPhotos.all { it.clientId.isNotBlank() })
    }

    @Test
    fun `comment and new photo edits mark changes and publish sends them together`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion(criterion = null)) }
        var sent: SubmissionRequestDto? = null
        SubmissionApi.saveOverride = { request ->
            sent = request
            Result.success(Unit)
        }
        val vm = ContributeViewModel(placeId = 1L)
        vm.onCommentChange("  Muy buena rampa  ")
        vm.addPhoto(PickedPhoto("YWJj", 3))
        val clientId = vm.state.value.newPhotos.first().clientId
        vm.updateNewPhotoLabel(clientId, "rampa")
        vm.updateNewPhotoDescription(clientId, "  Rampa ancha  ")

        assertTrue(vm.state.value.hasChanges)
        vm.publish()

        val req = sent!!
        assertEquals(1L, req.placeId)
        assertEquals("Muy buena rampa", req.comment)
        assertEquals(1, req.photos?.size)
        assertEquals("YWJj", req.photos!!.first().data)
        assertEquals(clientId, req.photos!!.first().clientId)
        assertEquals("rampa", req.photos!!.first().label)
        assertEquals("Rampa ancha", req.photos!!.first().description)
        assertNull(req.answers)
        assertTrue(vm.state.value.published)
        assertEquals(false, vm.state.value.publishing)
    }

    @Test
    fun `publish without changes finishes without calling api or showing error`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion(criterion = null)) }
        SubmissionApi.saveOverride = { error("should not be called") }
        val vm = ContributeViewModel(placeId = 1L)
        vm.publish()
        assertNull(vm.state.value.error)
        assertTrue(vm.state.value.published)
    }

    @Test
    fun `clearing a published comment sends an empty string`() = runTest {
        loginAs()
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion(criterion = null)) }
        PlaceApi.detailOverride = { Result.success(Fixtures.placeDetail().copy(mySubmission = mine())) }
        var sent: SubmissionRequestDto? = null
        SubmissionApi.saveOverride = { request ->
            sent = request
            Result.success(Unit)
        }
        val vm = ContributeViewModel(placeId = 1L)
        vm.clearComment()
        assertTrue(vm.state.value.commentChanged)
        vm.publish()
        assertEquals("", sent?.comment)
        assertNull(sent?.photos)
        assertNull(sent?.deletePhotoIds)
    }

    @Test
    fun `editing and deleting published photos builds updates and delete ids`() = runTest {
        loginAs()
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion(criterion = null)) }
        PlaceApi.detailOverride = { Result.success(Fixtures.placeDetail().copy(mySubmission = mine())) }
        var sent: SubmissionRequestDto? = null
        SubmissionApi.saveOverride = { request ->
            sent = request
            Result.success(Unit)
        }
        val vm = ContributeViewModel(placeId = 1L)
        vm.editExistingPhotoDescription(7, "Puerta corredera")
        vm.editExistingPhotoLabel(7, "entrada")
        vm.deleteExistingPhoto(8)
        vm.publish()

        val req = sent!!
        assertEquals(listOf(7L), req.photoUpdates?.map { it.id })
        assertEquals("Puerta corredera", req.photoUpdates!!.first().description)
        assertNull(req.photoUpdates!!.first().label)
        assertEquals(listOf(8L), req.deletePhotoIds)
        assertNull(req.comment)
    }

    @Test
    fun `publish failure keeps draft and stores error`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion(criterion = null)) }
        SubmissionApi.saveOverride = { Result.failure(RuntimeException("sin red")) }
        val vm = ContributeViewModel(placeId = 1L)
        vm.onCommentChange("hola")
        vm.addPhoto(PickedPhoto("YWJj", 3))
        vm.publish()

        assertEquals(false, vm.state.value.publishing)
        assertEquals(false, vm.state.value.published)
        assertEquals("sin red", vm.state.value.error)
        assertEquals(1, vm.state.value.newPhotos.size)
        assertEquals("hola", vm.state.value.comment)
    }

    @Test
    fun `clearError removes the visible error`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.failure(RuntimeException("fail")) }
        val vm = ContributeViewModel(placeId = 1L)
        assertNotNull(vm.state.value.error)
        vm.clearError()
        assertNull(vm.state.value.error)
    }

    @Test
    fun `loadNextQuestion clears error before reloading`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.failure(RuntimeException("offline")) }
        val vm = ContributeViewModel(placeId = 1L)
        assertNotNull(vm.state.value.error)

        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion()) }
        vm.loadNextQuestion()
        assertNull(vm.state.value.error)
    }

    @Test
    fun `criterion-only-nextQuestion represents end of questionnaire`() = runTest {
        ContributionApi.nextQuestionOverride = {
            Result.success(Fixtures.nextQuestion(criterion = null))
        }
        val vm = ContributeViewModel(placeId = 1L)
        assertNull(vm.state.value.question?.criterion)
    }

    @Test
    fun `tras publicar y cerrar la siguiente visita empieza de cero`() = runTest {
        var questions = 0
        ContributionApi.nextQuestionOverride = {
            questions++
            Result.success(Fixtures.nextQuestion())
        }
        SubmissionApi.saveOverride = { Result.success(Unit) }
        val vm = ContributeViewModel(placeId = 1L)
        vm.onCommentChange("hola")
        vm.publish()
        assertTrue(vm.state.value.published)

        vm.finishVisit()
        assertEquals(ContributeUiState(), vm.state.value)
        assertEquals(1, questions)

        vm.startVisit()
        assertEquals(2, questions)
        assertFalse(vm.state.value.published)
        assertEquals("", vm.state.value.comment)
        assertNotNull(vm.state.value.question)
    }

    @Test
    fun `cerrar con un borrador sin publicar lo conserva`() = runTest {
        var questions = 0
        ContributionApi.nextQuestionOverride = {
            questions++
            Result.success(Fixtures.nextQuestion())
        }
        val vm = ContributeViewModel(placeId = 1L)
        vm.onCommentChange("a medias")

        vm.finishVisit()
        vm.startVisit()

        assertEquals("a medias", vm.state.value.comment)
        assertEquals(1, questions)
    }

    @Test
    fun `updateAnswer cambia la opcion sin incrementar las respuestas`() = runTest {
        val question = Fixtures.nextQuestion()
        var calls = 0
        ContributionApi.nextQuestionOverride = {
            calls++
            Result.success(if (calls == 1) question else Fixtures.nextQuestion(criterion = null))
        }
        val result = ContributionResult(
            contributionId = 42L,
            criterion = Fixtures.criterionScore(),
            dimension = Fixtures.dimension()
        )
        ContributionApi.saveOverride = { Result.success(result) }
        val vm = ContributeViewModel(placeId = 1L)
        vm.answer(question.options.first())
        assertEquals("Si", vm.state.value.answers.single().answerLabel)

        vm.updateAnswer(question.criterion!!.id, question.options[1])

        assertEquals(1, vm.state.value.answers.size)
        assertEquals("No", vm.state.value.answers.single().answerLabel)
        assertEquals(1, vm.state.value.sessionAnsweredCount)
        assertNull(vm.state.value.editingAnswerId)
    }

    @Test
    fun `deleteAnswer borra la respuesta y actualiza los contadores`() = runTest {
        val question = Fixtures.nextQuestion()
        var calls = 0
        ContributionApi.nextQuestionOverride = {
            calls++
            Result.success(if (calls == 1) question else Fixtures.nextQuestion(criterion = null))
        }
        ContributionApi.saveOverride = {
            Result.success(
                ContributionResult(
                    contributionId = 42L,
                    criterion = Fixtures.criterionScore(),
                    dimension = Fixtures.dimension()
                )
            )
        }
        var deletedId: Long? = null
        ContributionApi.deleteOverride = { id ->
            deletedId = id
            Result.success(
                ContributionResult(
                    contributionId = null,
                    criterion = Fixtures.criterionScore(),
                    dimension = Fixtures.dimension()
                )
            )
        }
        val vm = ContributeViewModel(placeId = 1L)
        vm.answer(question.options.first())
        val answer = vm.state.value.answers.single()

        vm.deleteAnswer(answer)

        assertEquals(42L, deletedId)
        assertTrue(vm.state.value.answers.isEmpty())
        assertEquals(0, vm.state.value.answeredCount)
        assertEquals(0, vm.state.value.sessionAnsweredCount)
    }

    @Test
    fun `startEditingAnswer carga las opciones del catalogo si faltan`() = runTest {
        loginAs()
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion(criterion = null)) }
        PlaceApi.detailOverride = { Result.success(Fixtures.placeDetail().copy(mySubmission = mine())) }
        val option = Fixtures.answerOption(id = 9, criterionId = 2, label = "No")
        FormApi.dimensionsOverride = {
            Result.success(
                listOf(
                    Fixtures.dimensionCatalog(
                        criteria = listOf(
                            Fixtures.criterion(id = 2, prompt = "?Hay escalon?").copy(options = listOf(option))
                        )
                    )
                )
            )
        }
        val vm = ContributeViewModel(placeId = 1L)
        val existing = vm.state.value.answers.single()

        vm.startEditingAnswer(existing.criterionId)

        assertEquals(2L, vm.state.value.editingAnswerId)
        val edited = vm.state.value.answers.single()
        assertEquals(listOf(option), edited.options)
        assertEquals("?Hay escalon?", edited.prompt)
    }

    @Test
    fun `la primera visita no pide la pregunta dos veces`() = runTest {
        var questions = 0
        ContributionApi.nextQuestionOverride = {
            questions++
            Result.success(Fixtures.nextQuestion())
        }
        val vm = ContributeViewModel(placeId = 1L)
        vm.startVisit()
        assertEquals(1, questions)
    }

    @Test
    fun `al volver tras publicar se carga la valoracion actualizada`() = runTest {
        loginAs()
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion(criterion = null)) }
        PlaceApi.detailOverride = { Result.success(Fixtures.placeDetail()) }
        SubmissionApi.saveOverride = { Result.success(Unit) }
        val vm = ContributeViewModel(placeId = 1L)
        vm.onCommentChange("Comentario previo")
        vm.publish()
        vm.finishVisit()

        PlaceApi.detailOverride = { Result.success(Fixtures.placeDetail().copy(mySubmission = mine())) }
        vm.startVisit()

        assertEquals("Comentario previo", vm.state.value.originalComment)
        assertFalse(vm.state.value.hasChanges)
    }

    @Test
    fun `si la publicacion termina tras cerrar la siguiente visita no se cierra sola`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion()) }
        val pending = CompletableDeferred<Result<Unit>>()
        SubmissionApi.saveOverride = { pending.await() }
        var recorded = 0
        val vm = ContributeViewModel(placeId = 1L, onSavedAfterClose = { recorded++ })
        vm.onCommentChange("hola")
        vm.publish()
        vm.finishVisit()

        pending.complete(Result.success(Unit))
        assertEquals(1, recorded)

        vm.startVisit()
        assertFalse(vm.state.value.published)
        assertFalse(vm.state.value.publishing)
        assertEquals("", vm.state.value.comment)
        assertNotNull(vm.state.value.question)
    }

    @Test
    fun `si la publicacion falla tras cerrar se conserva el borrador`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion()) }
        val pending = CompletableDeferred<Result<Unit>>()
        SubmissionApi.saveOverride = { pending.await() }
        var recorded = 0
        val vm = ContributeViewModel(placeId = 1L, onSavedAfterClose = { recorded++ })
        vm.onCommentChange("hola")
        vm.publish()
        vm.finishVisit()

        pending.complete(Result.failure(RuntimeException("offline")))
        vm.startVisit()

        assertEquals(0, recorded)
        assertEquals("hola", vm.state.value.comment)
        assertNotNull(vm.state.value.error)
    }

    @Test
    fun `una respuesta guardada tras cerrar se anota y no cuenta en la visita siguiente`() = runTest {
        ContributionApi.nextQuestionOverride = { Result.success(Fixtures.nextQuestion()) }
        val pending = CompletableDeferred<Result<ContributionResult>>()
        ContributionApi.saveOverride = { pending.await() }
        var recorded = 0
        val vm = ContributeViewModel(placeId = 1L, onSavedAfterClose = { recorded++ })
        vm.answer(Fixtures.nextQuestion().options.first())
        assertTrue(vm.state.value.saving)
        vm.finishVisit()

        pending.complete(
            Result.success(
                ContributionResult(
                    contributionId = 42L,
                    criterion = Fixtures.criterionScore(),
                    dimension = Fixtures.dimension()
                )
            )
        )
        assertEquals(1, recorded)

        vm.startVisit()
        assertEquals(0, vm.state.value.sessionAnsweredCount)
        assertNull(vm.state.value.lastResult)
        assertFalse(vm.state.value.saving)
    }
}
