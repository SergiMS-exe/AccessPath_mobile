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
import org.s3m4su.accesspath.data.accessibility.ContributionResult
import org.s3m4su.accesspath.data.accessibility.NextQuestion
import org.s3m4su.accesspath.data.api.ContributionApi
import org.s3m4su.accesspath.data.api.ContributionRequestDto
import org.s3m4su.accesspath.data.api.PhotoInputDto
import org.s3m4su.accesspath.data.api.SubmissionApi
import org.s3m4su.accesspath.data.api.SubmissionRequestDto

/**
 * Estado del bucle de contribucion: una pregunta a la vez, Deshacer visible
 * tras responder y semaforo en vivo. Sin gamificacion, salida sin culpa.
 */
data class ContributeUiState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    // Pregunta actual; criterion == null y !loading => nada util que preguntar.
    val question: NextQuestion? = null,
    // Ultima respuesta guardada (para Deshacer + semaforo en vivo).
    val lastResult: ContributionResult? = null,
    val answeredCount: Int = 0,
    val error: String? = null,
    // Aportes opcionales: comentario y foto (independientes de las respuestas).
    val commentSaved: Boolean = false,
    val photoSaved: Boolean = false
)

class ContributeViewModel(private val placeId: Long) : ViewModel() {

    private val _state = MutableStateFlow(ContributeUiState())
    val state: StateFlow<ContributeUiState> = _state.asStateFlow()

    private var questionJob: Job? = null

    init {
        loadNextQuestion()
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

    /** Guarda la respuesta elegida (upsert) y avanza a la siguiente pregunta. */
    fun answer(option: AnswerOption) {
        if (_state.value.saving) return
        val criterion = _state.value.question?.criterion ?: return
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
                    _state.update {
                        it.copy(
                            saving = false,
                            lastResult = result,
                            answeredCount = it.answeredCount + 1,
                            error = null
                        )
                    }
                    loadNextQuestion()
                }
                .onFailure {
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
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            ContributionApi.delete(contributionId)
                .onSuccess {
                    _state.update {
                        it.copy(
                            saving = false,
                            lastResult = null,
                            answeredCount = (it.answeredCount - 1).coerceAtLeast(0),
                            error = null
                        )
                    }
                    // La pregunta deshecha vuelve a estar disponible.
                    loadNextQuestion()
                }
                .onFailure {
                    _state.update {
                        it.copy(saving = false, error = "No se pudo deshacer.")
                    }
                }
        }
    }

    /** Comentario opcional: guarda el texto en la valoracion del usuario. */
    fun saveComment(comment: String) {
        if (_state.value.saving) return
        val trimmed = comment.trim()
        if (trimmed.isEmpty()) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            SubmissionApi.save(SubmissionRequestDto(placeId = placeId, comment = trimmed))
                .onSuccess {
                    _state.update { it.copy(saving = false, commentSaved = true, error = null) }
                }
                .onFailure {
                    _state.update {
                        it.copy(
                            saving = false,
                            error = "No se pudo guardar el comentario."
                        )
                    }
                }
        }
    }

    /** Foto opcional: sube la imagen adjunta a la valoracion del usuario. */
    fun savePhoto(base64: String) {
        if (_state.value.saving) return
        if (base64.isBlank()) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            SubmissionApi.save(
                SubmissionRequestDto(
                    placeId = placeId,
                    photos = listOf(PhotoInputDto(data = base64))
                )
            )
                .onSuccess {
                    _state.update { it.copy(saving = false, photoSaved = true, error = null) }
                }
                .onFailure {
                    _state.update {
                        it.copy(
                            saving = false,
                            error = "No se pudo guardar la foto."
                        )
                    }
                }
        }
    }

    /** Si se edita el comentario tras guardarlo, ocultar el estado "guardado". */
    fun onCommentEdited() {
        _state.update { if (it.commentSaved) it.copy(commentSaved = false) else it }
    }

    /** Limpia el error visible al cambiar de pantalla o reintentar. */
    fun clearError() {
        _state.update { if (it.error != null) it.copy(error = null) else it }
    }

    /** Si se elige otra foto tras guardarla, ocultar el estado "guardada". */
    fun onPhotoEdited() {
        _state.update { if (it.photoSaved) it.copy(photoSaved = false, error = null) else it }
    }
}
