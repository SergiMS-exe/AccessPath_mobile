package org.s3m4su.accesspath.ui.place

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.accessibility.AnswerOption
import org.s3m4su.accesspath.data.accessibility.AnswerOutcome
import org.s3m4su.accesspath.data.accessibility.ContributionResult
import org.s3m4su.accesspath.data.accessibility.MySubmission
import org.s3m4su.accesspath.data.accessibility.NextQuestion
import org.s3m4su.accesspath.data.accessibility.SubmissionPhoto
import org.s3m4su.accesspath.data.api.ContributionApi
import org.s3m4su.accesspath.data.api.ContributionRequestDto
import org.s3m4su.accesspath.data.api.FormApi
import org.s3m4su.accesspath.data.api.PhotoInputDto
import org.s3m4su.accesspath.data.api.PhotoUpdateDto
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.data.api.SubmissionApi
import org.s3m4su.accesspath.data.api.SubmissionRequestDto
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState
import org.s3m4su.accesspath.ui.components.PickedPhoto
import kotlin.random.Random

/** Limites de la experiencia (espejo de los de la web y del backend). */
const val MAX_EXPERIENCE_PHOTOS = 6
const val MAX_EXPERIENCE_COMMENT = 2000
const val MAX_PHOTO_DESCRIPTION = 300

/** Etiquetas de foto admitidas por el servidor, con su texto visible. */
val PHOTO_LABELS: List<Pair<String, String>> = listOf(
    "" to "Sin etiqueta",
    "entrada" to "Entrada",
    "aseo" to "Aseo",
    "rampa" to "Rampa",
    "ascensor" to "Ascensor",
    "interior" to "Interior",
    "otra" to "Otra"
)

/** Foto nueva elegida en el dispositivo, aun sin publicar. */
data class DraftPhoto(
    val clientId: String,
    val base64: String,
    val sizeBytes: Int,
    val mimeType: String = "image/jpeg",
    val label: String = "",
    val description: String = ""
)

/** Cambios sobre una foto ya publicada. null = no tocar ese campo. */
data class ExistingPhotoEdit(
    val label: String? = null,
    val description: String? = null
)

/** Respuesta ya dada, con lo necesario para verla, cambiarla o borrarla. */
data class AnsweredQuestion(
    val contributionId: Long,
    val criterionId: Long,
    val criterionKey: String,
    val prompt: String,
    val answerOptionId: Long,
    val answerLabel: String,
    val outcome: AnswerOutcome = AnswerOutcome.SIN_DATO,
    val options: List<AnswerOption> = emptyList(),
    val fromSession: Boolean = false
)

/**
 * Estado de "Cuenta tu experiencia": un unico flujo con respuestas,
 * comentario y fotos. Las respuestas se guardan al responder; el comentario y
 * las fotos se publican juntos en PUT /submissions.
 */
data class ContributeUiState(
    val loading: Boolean = true,
    val loadingSubmission: Boolean = false,
    val saving: Boolean = false,
    val publishing: Boolean = false,
    // Pregunta actual; criterion == null y !loading => nada util que preguntar.
    val question: NextQuestion? = null,
    // Ultima respuesta guardada (para Deshacer + semaforo en vivo).
    val lastResult: ContributionResult? = null,
    val answeredCount: Int = 0,
    // Respuestas contestadas en esta visita (no cuentan las ya publicadas).
    val sessionAnsweredCount: Int = 0,
    // Respuestas con datos en esta visita (no cuentan los "No lo se").
    val sessionDefinedCount: Int = 0,
    val lastAnswerDefined: Boolean = false,
    val error: String? = null,
    val mySubmission: MySubmission? = null,
    val comment: String = "",
    val originalComment: String = "",
    val newPhotos: List<DraftPhoto> = emptyList(),
    val photoEdits: Map<Long, ExistingPhotoEdit> = emptyMap(),
    val deletedPhotoIds: Set<Long> = emptySet(),
    val photoError: String? = null,
    val published: Boolean = false,
    /** Respuestas dadas (previas + esta visita) con su opcion elegida. */
    val answers: List<AnsweredQuestion> = emptyList(),
    /** Criterion cuya respuesta se esta editando en preguntas. */
    val editingAnswerId: Long? = null,
    /** Criterion cuyas opciones se estan pidiendo al catalogo. */
    val loadingAnswerOptionsFor: Long? = null
) {
    val keptExistingPhotos: List<SubmissionPhoto>
        get() = mySubmission?.photos.orEmpty().filter { it.id !in deletedPhotoIds }

    val photoCount: Int
        get() = keptExistingPhotos.size + newPhotos.size

    val canAddPhoto: Boolean
        get() = photoCount < MAX_EXPERIENCE_PHOTOS

    val commentChanged: Boolean
        get() = comment.trim() != originalComment.trim()

    val hasPhotoChanges: Boolean
        get() {
            if (newPhotos.isNotEmpty() || deletedPhotoIds.isNotEmpty()) return true
            return photoEdits.any { (id, edit) ->
                val original = mySubmission?.photos?.firstOrNull { it.id == id } ?: return@any false
                val labelChanged = edit.label != null &&
                    edit.label != (original.suggestedSlot ?: "")
                val descriptionChanged = edit.description != null &&
                    edit.description.trim() != (original.description ?: "").trim()
                labelChanged || descriptionChanged
            }
        }

    val hasChanges: Boolean
        get() = commentChanged || hasPhotoChanges
}

class ContributeViewModel(
    private val placeId: Long,
    /** Una respuesta o publicacion termino de guardarse con la pantalla ya cerrada. */
    private val onSavedAfterClose: () -> Unit = {}
) : ViewModel() {

    private val _state = MutableStateFlow(ContributeUiState())
    val state: StateFlow<ContributeUiState> = _state.asStateFlow()

    private var questionJob: Job? = null
    private var submissionJob: Job? = null
    private var commentTouched = false

    // La pantalla se cerro sin nada pendiente: al volver se empieza de cero.
    private var needsReload = false

    // Falso desde que se cierra la pantalla hasta que se vuelve a abrir.
    private var visitOpen = true

    // Cambia al empezar de cero: un guardado de una visita anterior que termina
    // tarde no debe tocar el estado de la nueva.
    private var visitId = 0

    init {
        loadNextQuestion()
        loadMySubmission()
    }

    /** Al abrir la pantalla: recarga si la visita anterior quedo terminada. */
    fun startVisit() {
        visitOpen = true
        if (!needsReload) return
        needsReload = false
        loadNextQuestion()
        loadMySubmission()
    }

    /**
     * Al cerrar la pantalla. El ViewModel sobrevive a la pantalla, asi que sin
     * esto un sitio recien publicado se cerraria solo al volver a abrirlo. Un
     * borrador sin publicar se conserva.
     */
    fun finishVisit() {
        visitOpen = false
        val current = _state.value
        if (current.hasChanges && !current.published) return
        resetVisit()
    }

    private fun resetVisit() {
        visitId++
        questionJob?.cancel()
        submissionJob?.cancel()
        commentTouched = false
        needsReload = true
        _state.value = ContributeUiState()
    }

    /** Pide al backend la siguiente pregunta util (respeta depends_on y perfil). */
    fun loadNextQuestion() {
        questionJob?.cancel()
        _state.update { it.copy(loading = true, error = null) }
        questionJob = viewModelScope.launch {
            ContributionApi.nextQuestion(placeId)
                .onSuccess { question ->
                    _state.update { it.copy(loading = false, question = question) }
                }
                .onFailure {
                    _state.update {
                        it.copy(
                            loading = false,
                            error = "No se pudo cargar la pregunta. Comprueba tu conexión."
                        )
                    }
                }
        }
    }

    /**
     * Carga la valoracion propia (respuestas, comentario y fotos ya
     * publicadas) desde la ficha. Si falla no bloquea el flujo: se parte de
     * cero y se puede publicar igualmente.
     */
    private fun loadMySubmission() {
        if (AuthRepository.state.value !is AuthState.Authenticated) return
        _state.update { it.copy(loadingSubmission = true) }
        submissionJob = viewModelScope.launch {
            PlaceApi.detail(placeId)
                .onSuccess { detail ->
                    val mine = detail.mySubmission
                    val prompts = detail.accessibility.dimensions
                        .flatMap { it.criteria }
                        .associate { it.criterionId to it.prompt }
                    val fromMine = mine?.answers.orEmpty().map { answer ->
                        AnsweredQuestion(
                            contributionId = answer.contributionId,
                            criterionId = answer.criterionId,
                            criterionKey = answer.criterionKey,
                            prompt = prompts[answer.criterionId] ?: answer.criterionKey,
                            answerOptionId = answer.answerOptionId,
                            answerLabel = answer.label,
                            outcome = answer.outcome,
                            fromSession = false
                        )
                    }
                    _state.update { current ->
                        current.copy(
                            loadingSubmission = false,
                            mySubmission = mine,
                            comment = if (commentTouched) current.comment else mine?.comment.orEmpty(),
                            originalComment = mine?.comment.orEmpty(),
                            answeredCount = maxOf(current.answeredCount, mine?.answers?.size ?: 0),
                            answers = current.answers.filter { cur ->
                                fromMine.none { it.criterionId == cur.criterionId }
                            } + fromMine
                        )
                    }
                }
                .onFailure {
                    _state.update { it.copy(loadingSubmission = false) }
                }
        }
    }

    /** Guarda la respuesta elegida (upsert) y avanza a la siguiente pregunta. */
    fun answer(option: AnswerOption) {
        if (_state.value.saving) return
        val currentQuestion = _state.value.question ?: return
        val criterion = currentQuestion.criterion ?: return
        val questionOptions = currentQuestion.options
        val visit = visitId
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            ContributionApi.save(
                ContributionRequestDto(
                    placeId = placeId,
                    criterionId = criterion.id,
                    answerOptionId = option.id
                )
            )
                .onSuccess { result ->
                    if (!visitOpen || visit != visitId) onSavedAfterClose()
                    if (visit != visitId) {
                        // La pregunta mostrada puede ser la que se acaba de guardar.
                        if (visitOpen) loadNextQuestion()
                        return@onSuccess
                    }
                    val defined = option.outcome != AnswerOutcome.SIN_DATO
                    _state.update { current ->
                        current.copy(
                            saving = false,
                            lastResult = result,
                            answeredCount = current.answeredCount + 1,
                            sessionAnsweredCount = current.sessionAnsweredCount + 1,
                            sessionDefinedCount = current.sessionDefinedCount + if (defined) 1 else 0,
                            lastAnswerDefined = defined,
                            error = null,
                            answers = current.answers.filterNot { it.criterionId == criterion.id } +
                                AnsweredQuestion(
                                    contributionId = result.contributionId ?: 0L,
                                    criterionId = criterion.id,
                                    criterionKey = criterion.key,
                                    prompt = criterion.prompt,
                                    answerOptionId = option.id,
                                    answerLabel = option.label,
                                    outcome = option.outcome,
                                    options = questionOptions,
                                    fromSession = true
                                )
                        )
                    }
                    loadNextQuestion()
                }
                .onFailure {
                    if (visit != visitId) return@onFailure
                    _state.update {
                        it.copy(
                            saving = false,
                            error = "No se pudo guardar la respuesta."
                        )
                    }
                }
        }
    }

    /** Deshacer: borra la ultima respuesta (soft delete + recalculo en backend). */
    fun undo() {
        if (_state.value.saving) return
        val contributionId = _state.value.lastResult?.contributionId ?: return
        val visit = visitId
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            ContributionApi.delete(contributionId)
                .onSuccess {
                    if (visit != visitId) {
                        if (visitOpen) loadNextQuestion()
                        return@onSuccess
                    }
                    _state.update { current ->
                        val criterionId = current.lastResult?.criterion?.criterionId
                        current.copy(
                            saving = false,
                            lastResult = null,
                            answeredCount = (current.answeredCount - 1).coerceAtLeast(0),
                            sessionAnsweredCount = (current.sessionAnsweredCount - 1).coerceAtLeast(0),
                            sessionDefinedCount = (
                                current.sessionDefinedCount - if (current.lastAnswerDefined) 1 else 0
                            ).coerceAtLeast(0),
                            lastAnswerDefined = false,
                            error = null,
                            answers = if (criterionId == null) current.answers
                            else current.answers.filterNot { it.criterionId == criterionId }
                        )
                    }
                    // La pregunta deshecha vuelve a estar disponible.
                    loadNextQuestion()
                }
                .onFailure {
                    if (visit != visitId) return@onFailure
                    _state.update {
                        it.copy(saving = false, error = "No se pudo deshacer.")
                    }
                }
        }
    }

    /** Abre el selector para cambiar una respuesta ya dada (carga opciones si hace falta). */
    fun startEditingAnswer(criterionId: Long) {
        val answer = _state.value.answers.firstOrNull { it.criterionId == criterionId } ?: return
        if (answer.options.isNotEmpty()) {
            _state.update { it.copy(editingAnswerId = criterionId, error = null) }
            return
        }
        if (_state.value.loadingAnswerOptionsFor == criterionId) return
        val visit = visitId
        _state.update { it.copy(loadingAnswerOptionsFor = criterionId, error = null) }
        viewModelScope.launch {
            FormApi.dimensions()
                .onSuccess { dimensions ->
                    if (visit != visitId) return@onSuccess
                    val criteria = dimensions.flatMap { it.criteria }.associateBy { it.id }
                    _state.update { current ->
                        current.copy(
                            loadingAnswerOptionsFor = null,
                            editingAnswerId = criterionId,
                            answers = current.answers.map { item ->
                                val criterion = criteria[item.criterionId]
                                if (criterion == null) item
                                else item.copy(
                                    prompt = criterion.prompt.ifBlank { item.prompt },
                                    options = criterion.options
                                )
                            }
                        )
                    }
                }
                .onFailure {
                    if (visit != visitId) return@onFailure
                    _state.update {
                        it.copy(
                            loadingAnswerOptionsFor = null,
                            error = "No se pudieron cargar las opciones de la respuesta."
                        )
                    }
                }
        }
    }

    fun cancelEditingAnswer() {
        _state.update { it.copy(editingAnswerId = null) }
    }

    /** Cambia la opcion de una respuesta ya guardada sin tocar el resto. */
    fun updateAnswer(criterionId: Long, option: AnswerOption) {
        if (_state.value.saving) return
        val answer = _state.value.answers.firstOrNull { it.criterionId == criterionId } ?: return
        if (answer.contributionId == 0L) {
            _state.update { it.copy(error = "No se pudo identificar la respuesta a cambiar.") }
            return
        }
        val visit = visitId
        _state.update { it.copy(saving = true, error = null, editingAnswerId = null) }
        viewModelScope.launch {
            ContributionApi.save(
                ContributionRequestDto(
                    placeId = placeId,
                    criterionId = criterionId,
                    answerOptionId = option.id
                )
            )
                .onSuccess { result ->
                    if (visit != visitId) {
                        if (visitOpen) loadNextQuestion()
                        return@onSuccess
                    }
                    _state.update { current ->
                        current.copy(
                            saving = false,
                            error = null,
                            answers = current.answers.map { item ->
                                if (item.criterionId != criterionId) item
                                else item.copy(
                                    contributionId = result.contributionId ?: item.contributionId,
                                    answerOptionId = option.id,
                                    answerLabel = option.label,
                                    outcome = option.outcome
                                )
                            }
                        )
                    }
                }
                .onFailure {
                    if (visit != visitId) return@onFailure
                    _state.update {
                        it.copy(
                            saving = false,
                            error = "No se pudo cambiar la respuesta."
                        )
                    }
                }
        }
    }

    /** Borra una respuesta ya guardada; la pregunta vuelve a quedar pendiente. */
    fun deleteAnswer(answer: AnsweredQuestion) {
        if (_state.value.saving) return
        if (answer.contributionId == 0L) {
            _state.update { it.copy(error = "No se pudo identificar la respuesta a borrar.") }
            return
        }
        val visit = visitId
        _state.update {
            it.copy(
                saving = true,
                error = null,
                editingAnswerId = if (it.editingAnswerId == answer.criterionId) null else it.editingAnswerId
            )
        }
        viewModelScope.launch {
            ContributionApi.delete(answer.contributionId)
                .onSuccess {
                    if (visit != visitId) {
                        if (visitOpen) loadNextQuestion()
                        return@onSuccess
                    }
                    val defined = answer.outcome != AnswerOutcome.SIN_DATO
                    val currentQuestionWasEmpty = _state.value.question?.criterion == null
                    _state.update { current ->
                        current.copy(
                            saving = false,
                            error = null,
                            answeredCount = (current.answeredCount - 1).coerceAtLeast(0),
                            sessionAnsweredCount = if (answer.fromSession) {
                                (current.sessionAnsweredCount - 1).coerceAtLeast(0)
                            } else {
                                current.sessionAnsweredCount
                            },
                            sessionDefinedCount = if (answer.fromSession && defined) {
                                (current.sessionDefinedCount - 1).coerceAtLeast(0)
                            } else {
                                current.sessionDefinedCount
                            },
                            lastResult = if (current.lastResult?.contributionId == answer.contributionId) {
                                null
                            } else {
                                current.lastResult
                            },
                            answers = current.answers.filterNot { it.criterionId == answer.criterionId }
                        )
                    }
                    if (currentQuestionWasEmpty) loadNextQuestion()
                }
                .onFailure {
                    if (visit != visitId) return@onFailure
                    _state.update {
                        it.copy(
                            saving = false,
                            error = "No se pudo borrar la respuesta."
                        )
                    }
                }
        }
    }

    // ---------- Comentario ----------

    fun onCommentChange(value: String) {
        commentTouched = true
        _state.update {
            it.copy(
                comment = value.take(MAX_EXPERIENCE_COMMENT),
                photoError = null,
                error = null
            )
        }
    }

    /** Borra el comentario publicado: se envia vacio al publicar. */
    fun clearComment() {
        onCommentChange("")
    }

    // ---------- Fotos ----------

    /** Anade una foto nueva si queda cupo (maximo 6 por experiencia). */
    fun addPhoto(photo: PickedPhoto) {
        val current = _state.value
        if (!current.canAddPhoto) {
            _state.update { it.copy(photoError = "Ya hay $MAX_EXPERIENCE_PHOTOS fotos en esta experiencia.") }
            return
        }
        if (photo.base64.isBlank()) {
            _state.update { it.copy(photoError = "No se pudo leer la imagen.") }
            return
        }
        val draft = DraftPhoto(
            clientId = newClientId(),
            base64 = photo.base64,
            sizeBytes = photo.sizeBytes,
            mimeType = photo.mimeType
        )
        _state.update {
            it.copy(
                newPhotos = it.newPhotos + draft,
                photoError = null,
                error = null
            )
        }
    }

    fun removeNewPhoto(clientId: String) {
        _state.update {
            it.copy(newPhotos = it.newPhotos.filterNot { p -> p.clientId == clientId })
        }
    }

    fun updateNewPhotoLabel(clientId: String, label: String) {
        _state.update {
            it.copy(newPhotos = it.newPhotos.map { p ->
                if (p.clientId == clientId) p.copy(label = label) else p
            })
        }
    }

    fun updateNewPhotoDescription(clientId: String, description: String) {
        _state.update {
            it.copy(newPhotos = it.newPhotos.map { p ->
                if (p.clientId == clientId) {
                    p.copy(description = description.take(MAX_PHOTO_DESCRIPTION))
                } else p
            })
        }
    }

    fun editExistingPhotoLabel(photoId: Long, label: String) {
        _state.update {
            val edit = it.photoEdits[photoId] ?: ExistingPhotoEdit()
            it.copy(photoEdits = it.photoEdits + (photoId to edit.copy(label = label)))
        }
    }

    fun editExistingPhotoDescription(photoId: Long, description: String) {
        _state.update {
            val edit = it.photoEdits[photoId] ?: ExistingPhotoEdit()
            it.copy(
                photoEdits = it.photoEdits + (
                    photoId to edit.copy(description = description.take(MAX_PHOTO_DESCRIPTION))
                )
            )
        }
    }

    /** Marca una foto ya publicada para borrarla al publicar. */
    fun deleteExistingPhoto(photoId: Long) {
        _state.update {
            it.copy(
                deletedPhotoIds = it.deletedPhotoIds + photoId,
                photoEdits = it.photoEdits - photoId
            )
        }
    }

    fun clearPhotoError() = _state.update { it.copy(photoError = null) }

    // ---------- Publicacion ----------

    /**
     * Publica comentario y fotos en una sola operacion. Solo envia los campos
     * que cambian: un comentario ausente no se toca y uno vacio lo borra.
     */
    fun publish() {
        val current = _state.value
        if (current.publishing || current.saving) return

        val commentChanged = current.commentChanged
        val trimmedComment = current.comment.trim()
        val photos = current.newPhotos.map { photo ->
            PhotoInputDto(
                data = photo.base64,
                label = photo.label.takeIf { it.isNotBlank() },
                description = photo.description.trim().takeIf { it.isNotBlank() },
                clientId = photo.clientId
            )
        }.takeIf { it.isNotEmpty() }
        val photoUpdates = current.photoEdits
            .filterKeys { id -> id !in current.deletedPhotoIds }
            .mapNotNull { (id, edit) ->
                val original = current.mySubmission?.photos?.firstOrNull { it.id == id }
                    ?: return@mapNotNull null
                val labelChanged = edit.label != null &&
                    edit.label != (original.suggestedSlot ?: "")
                val descriptionChanged = edit.description != null &&
                    edit.description.trim() != (original.description ?: "").trim()
                if (!labelChanged && !descriptionChanged) return@mapNotNull null
                PhotoUpdateDto(
                    id = id,
                    label = if (labelChanged) edit.label?.trim().orEmpty() else null,
                    description = if (descriptionChanged) edit.description?.trim().orEmpty() else null
                )
            }
            .takeIf { it.isNotEmpty() }
        val deleteIds = current.deletedPhotoIds
            .filter { id -> current.mySubmission?.photos?.any { it.id == id } == true }
            .takeIf { it.isNotEmpty() }

        if (!commentChanged && photos == null && photoUpdates == null && deleteIds == null) {
            // Todo es opcional: sin cambios de comentario/fotos no hay nada que
            // enviar; las respuestas ya quedaron guardadas al responder.
            _state.update { it.copy(published = true, error = null) }
            return
        }

        _state.update { it.copy(publishing = true, error = null, photoError = null) }
        viewModelScope.launch {
            SubmissionApi.save(
                SubmissionRequestDto(
                    placeId = placeId,
                    comment = if (commentChanged) trimmedComment else null,
                    photos = photos,
                    photoUpdates = photoUpdates,
                    deletePhotoIds = deleteIds
                )
            )
                .onSuccess {
                    _state.update {
                        it.copy(
                            publishing = false,
                            published = true,
                            error = null
                        )
                    }
                    // Sin pantalla que lo recoja, se cierra aqui la visita: si no,
                    // la siguiente se cerraria sola nada mas abrirse.
                    if (!visitOpen) {
                        onSavedAfterClose()
                        resetVisit()
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            publishing = false,
                            error = err.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudo publicar. Comprueba tu conexión."
                        )
                    }
                }
        }
    }

    /** Limpia el error visible al cambiar de pantalla o reintentar. */
    fun clearError() {
        _state.update { if (it.error != null) it.copy(error = null) else it }
    }

    private fun newClientId(): String =
        "exp-$placeId-${Random.nextLong().toULong().toString(16)}-${Random.nextInt(0x10000).toString(16)}"
}
