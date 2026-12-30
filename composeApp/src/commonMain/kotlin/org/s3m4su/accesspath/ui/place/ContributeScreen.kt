package org.s3m4su.accesspath.ui.place

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.AnswerOption
import org.s3m4su.accesspath.data.accessibility.SubmissionPhoto
import org.s3m4su.accesspath.data.reviews.MyReviewsStore
import org.s3m4su.accesspath.ui.PlatformBackHandler
import org.s3m4su.accesspath.ui.components.FormFieldShape
import org.s3m4su.accesspath.ui.components.GroupCard
import org.s3m4su.accesspath.ui.components.HeaderBar
import org.s3m4su.accesspath.ui.components.HeaderTitle
import org.s3m4su.accesspath.ui.components.LinkText
import org.s3m4su.accesspath.ui.components.PhotoPrivacyNotice
import org.s3m4su.accesspath.ui.components.PickedPhotoThumbnail
import org.s3m4su.accesspath.ui.components.PrimaryButton
import org.s3m4su.accesspath.ui.components.RemotePhoto
import org.s3m4su.accesspath.ui.components.SecondaryButton
import org.s3m4su.accesspath.ui.components.SectionTitle
import org.s3m4su.accesspath.ui.components.SkeletonBlock
import org.s3m4su.accesspath.ui.components.SkeletonLayout
import org.s3m4su.accesspath.ui.components.formFieldColors
import org.s3m4su.accesspath.ui.components.formatPhotoSize
import org.s3m4su.accesspath.ui.components.rememberDelayedLoading
import org.s3m4su.accesspath.ui.components.rememberPhotoPickerLauncher
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Punto de entrada al flujo de contribucion. Todos los modos abren la misma
 * pantalla unica: respuestas, comentario y fotos.
 */
enum class ContributeEntry { Rating, Comment, Photo }

/** Preguntas que se ofrecen al empezar; se pueden pedir mas de 3 en 3. */
private const val INITIAL_QUESTIONS = 5
private const val MORE_QUESTIONS = 3

/** El contador del comentario solo aparece cuando queda este margen o menos. */
private const val COMMENT_COUNTER_MARGIN = 200

/**
 * Pantalla unica para contar como es un sitio: respuestas (una pregunta a la
 * vez, se guardan al responder), comentario y fotos en el mismo lugar. Lo
 * segundo y lo tercero se publican juntos en PUT /submissions. Todo es
 * opcional y se puede salir en cualquier momento.
 */
@Composable
fun ContributeScreen(
    place: Place,
    onClose: () -> Unit,
    initialEntry: ContributeEntry = ContributeEntry.Rating,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val placeId = place.id.toLongOrNull() ?: run { onClose(); return }
    val viewModel: ContributeViewModel =
        viewModel(key = "contribute-${place.id}") {
            ContributeViewModel(placeId, onSavedAfterClose = { MyReviewsStore.record(place) })
        }
    val state by viewModel.state.collectAsState()
    val showQuestionSkeleton = rememberDelayedLoading(state.loading)
    val showQuestionLoading = state.loading || showQuestionSkeleton

    val launchPhotoPicker = rememberPhotoPickerLauncher { photo ->
        if (photo != null) viewModel.addPhoto(photo)
    }

    // Salir: las respuestas ya estan guardadas, asi que el sitio cuenta como valorado.
    val close: () -> Unit = {
        if (state.sessionAnsweredCount > 0) MyReviewsStore.record(place)
        onClose()
        viewModel.finishVisit()
    }
    PlatformBackHandler(enabled = true, onBack = close)

    LaunchedEffect(Unit) { viewModel.startVisit() }
    LaunchedEffect(state.published) {
        if (state.published) {
            MyReviewsStore.record(place)
            onClose()
            viewModel.finishVisit()
        }
    }

    // Los fallos al publicar se cuentan junto al boton; los demas, arriba.
    var publishAttempted by remember { mutableStateOf(false) }

    val question = state.question
    var shownQuestions by remember(place.id) { mutableStateOf(INITIAL_QUESTIONS) }
    val answeredInSession = state.sessionAnsweredCount
    val hasMoreQuestions = question?.criterion != null
    val questionActive = !state.loading && hasMoreQuestions && answeredInSession < shownQuestions
    val finishedBatch = !state.loading && answeredInSession > 0 &&
        (answeredInSession >= shownQuestions || !hasMoreQuestions)
    val questionFailed = !state.loading && question == null && state.error != null

    // Inicio del lote actual: 0 para las 5 primeras; luego lotes de 3.
    val batchStart = if (shownQuestions <= INITIAL_QUESTIONS) {
        0
    } else {
        val batch = ((shownQuestions - INITIAL_QUESTIONS) + MORE_QUESTIONS - 1) / MORE_QUESTIONS
        INITIAL_QUESTIONS + (batch - 1) * MORE_QUESTIONS
    }
    val batchTotal = shownQuestions - batchStart
    val answeredInBatch = (answeredInSession - batchStart).coerceIn(0, batchTotal)
    val progressTotal = if (!state.loading && !hasMoreQuestions && answeredInSession > 0) {
        maxOf(1, answeredInBatch)
    } else {
        batchTotal
    }
    val currentQuestionNumber = (answeredInSession - batchStart + 1).coerceIn(1, progressTotal)
    val questionPhase = when {
        showQuestionLoading -> "loading"
        finishedBatch -> "finished"
        questionActive -> "question"
        questionFailed -> "error"
        else -> "empty"
    }

    // Solo ha respondido preguntas: no queda nada por publicar.
    val onlyAnswers = answeredInSession > 0 && !state.hasChanges

    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            HeaderBar(onBack = close, backDescription = "Salir sin publicar")

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
            ) {
                HeaderTitle(title = "Cuenta cómo es: ${place.name}")

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 24.dp)
                ) {
                    if (state.loadingSubmission) {
                        Text(
                            text = "Cargando tu experiencia…",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }

                    if (!publishAttempted) {
                        state.error?.let { error ->
                            ErrorText(text = error, modifier = Modifier.padding(bottom = 12.dp))
                        }
                    }

                    // ---------- Preguntas ----------
                    if (questionPhase != "empty" && questionPhase != "error") {
                        QuestionPath(
                            total = progressTotal,
                            answered = answeredInBatch,
                            finished = questionPhase == "finished"
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Zona de pregunta: siempre en la misma posicion.
                    AnimatedContent(
                        targetState = Triple(showQuestionLoading, question?.criterion?.id, questionPhase),
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "question"
                    ) { (loading, _, phase) ->
                        when {
                            loading -> QuestionSkeleton(show = showQuestionSkeleton)
                            phase == "finished" -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val count = state.sessionDefinedCount
                                    Text(
                                        text = when (count) {
                                            0 -> "Gracias por responder."
                                            1 -> "Has contestado 1 pregunta. Gracias."
                                            else -> "Has contestado $count preguntas. Gracias."
                                        },
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = colors.textPrimary,
                                        modifier = Modifier.semantics {
                                            heading()
                                            liveRegion = LiveRegionMode.Polite
                                        }
                                    )
                                    if (hasMoreQuestions) {
                                        SecondaryButton(
                                            text = "Responder 3 más",
                                            onClick = { shownQuestions += MORE_QUESTIONS }
                                        )
                                    }
                                }
                            }
                            phase == "error" -> LinkText(
                                text = "Reintentar",
                                onClick = { viewModel.loadNextQuestion() }
                            )
                            phase == "empty" -> Text(
                                text = "No hay más preguntas pendientes en este sitio.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textSecondary
                            )
                            else -> {
                                val criterion = question?.criterion
                                if (criterion != null) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "Pregunta $currentQuestionNumber de $progressTotal",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colors.textSecondary,
                                            modifier = Modifier.semantics {
                                                liveRegion = LiveRegionMode.Polite
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = criterion.prompt,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = colors.textPrimary,
                                            modifier = Modifier.semantics { heading() }
                                        )
                                        Spacer(modifier = Modifier.height(14.dp))
                                        AnswerList(
                                            options = question.options,
                                            enabled = !state.saving,
                                            onAnswer = { option ->
                                                publishAttempted = false
                                                viewModel.answer(option)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.lastResult?.contributionId != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinkText(
                            text = "Cambiar la respuesta anterior",
                            onClick = {
                                publishAttempted = false
                                viewModel.undo()
                            }
                        )
                    }

                    // ---------- Comentario ----------
                    Spacer(modifier = Modifier.height(28.dp))
                    SectionTitle(text = "Comentario")
                    Spacer(modifier = Modifier.height(12.dp))
                    val commentCounter: (@Composable () -> Unit)? =
                        if (state.comment.length >= MAX_EXPERIENCE_COMMENT - COMMENT_COUNTER_MARGIN) {
                            { Text("${state.comment.length} de $MAX_EXPERIENCE_COMMENT caracteres") }
                        } else {
                            null
                        }
                    OutlinedTextField(
                        value = state.comment,
                        onValueChange = viewModel::onCommentChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 132.dp)
                            .semantics { contentDescription = "Comentario" },
                        textStyle = MaterialTheme.typography.bodyLarge,
                        placeholder = {
                            Text(
                                text = "Ejemplo: el ascensor está al fondo, detrás de la taquilla",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        },
                        supportingText = commentCounter,
                        shape = FormFieldShape,
                        colors = formFieldColors()
                    )
                    if (state.originalComment.isNotBlank() && state.comment.isNotEmpty()) {
                        LinkText(
                            text = "Borrar comentario",
                            onClick = { viewModel.clearComment() },
                            color = colors.error
                        )
                    }
                    if (state.commentChanged && state.comment.isBlank() && state.originalComment.isNotBlank()) {
                        Text(
                            text = "Se borrará tu comentario al publicar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }

                    // ---------- Fotos ----------
                    Spacer(modifier = Modifier.height(28.dp))
                    SectionTitle(text = "Fotos")
                    Spacer(modifier = Modifier.height(8.dp))
                    PhotoPrivacyNotice()
                    Spacer(modifier = Modifier.height(12.dp))

                    if (state.photoCount > 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            state.keptExistingPhotos.forEachIndexed { index, photo ->
                                ExistingPhotoCard(
                                    photo = photo,
                                    index = index,
                                    state = state,
                                    onLabelChange = { viewModel.editExistingPhotoLabel(photo.id, it) },
                                    onDescriptionChange = { viewModel.editExistingPhotoDescription(photo.id, it) },
                                    onDelete = { viewModel.deleteExistingPhoto(photo.id) }
                                )
                            }
                            state.newPhotos.forEachIndexed { index, photo ->
                                NewPhotoCard(
                                    photo = photo,
                                    index = index,
                                    onLabelChange = { viewModel.updateNewPhotoLabel(photo.clientId, it) },
                                    onDescriptionChange = { viewModel.updateNewPhotoDescription(photo.clientId, it) },
                                    onRemove = { viewModel.removeNewPhoto(photo.clientId) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    state.photoError?.let { error ->
                        ErrorText(text = error, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    if (state.deletedPhotoIds.isNotEmpty()) {
                        val count = state.deletedPhotoIds.size
                        Text(
                            text = if (count == 1) "Se borrará 1 foto al publicar."
                            else "Se borrarán $count fotos al publicar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }

                    if (state.canAddPhoto) {
                        SecondaryButton(
                            text = "Añadir fotos",
                            onClick = launchPhotoPicker,
                            enabled = !state.publishing,
                            icon = Icons.Filled.PhotoCamera
                        )
                    } else {
                        Text(
                            text = "Has llegado al máximo de $MAX_EXPERIENCE_PHOTOS fotos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }

                    // ---------- Publicar ----------
                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(color = colors.line)
                    Spacer(modifier = Modifier.height(24.dp))

                    if (publishAttempted) {
                        state.error?.let { error ->
                            ErrorText(text = error, modifier = Modifier.padding(bottom = 12.dp))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onlyAnswers) {
                            PrimaryButton(
                                text = "Terminar",
                                onClick = close,
                                modifier = Modifier.weight(1f),
                                enabled = !state.saving
                            )
                        } else {
                            PrimaryButton(
                                text = if (state.publishing) "Publicando…" else "Publicar",
                                onClick = {
                                    publishAttempted = true
                                    viewModel.publish()
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !state.publishing && !state.saving
                            )
                        }
                        Text(
                            text = if (onlyAnswers) "Tus respuestas ya están guardadas." else "Todo es opcional.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.navigationBarsPadding().height(32.dp))
                }
            }
        }
    }
}

@Composable
private fun ErrorText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = AccessPathTheme.colors.error,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Assertive }
    )
}

/** Altura de cada punto del camino, de 0 (arriba) a 1 (abajo). */
private val PATH_HEIGHTS = listOf(1f, 0.32f, 1f, 0.32f, 0f)

/**
 * Camino de progreso: una linea ondulada con un punto por pregunta. Es
 * decorativo; el avance se lee en "Pregunta 1 de 5".
 */
@Composable
private fun QuestionPath(total: Int, answered: Int, finished: Boolean, modifier: Modifier = Modifier) {
    val colors = AccessPathTheme.colors
    val doneColor = colors.primary
    val trackColor = colors.line
    val pendingColor = colors.lineStrong
    val holeColor = colors.surface

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .clearAndSetSemantics {}
    ) {
        if (total <= 0) return@Canvas
        val dotRadius = 10.dp.toPx()
        val currentRadius = 13.dp.toPx()
        val ring = 4.dp.toPx()
        val usableWidth = size.width - currentRadius * 2
        val usableHeight = size.height - currentRadius * 2

        fun point(index: Int): Offset {
            val x = if (total == 1) 0f else usableWidth * index / (total - 1)
            return Offset(
                x = currentRadius + x,
                y = currentRadius + usableHeight * PATH_HEIGHTS[index % PATH_HEIGHTS.size]
            )
        }

        for (index in 0 until total - 1) {
            val from = point(index)
            val to = point(index + 1)
            val middle = (from.x + to.x) / 2
            val segment = Path().apply {
                moveTo(from.x, from.y)
                cubicTo(middle, from.y, middle, to.y, to.x, to.y)
            }
            drawPath(
                path = segment,
                color = if (index < answered) doneColor else trackColor,
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        for (index in 0 until total) {
            val center = point(index)
            when {
                finished || index < answered -> drawCircle(doneColor, dotRadius, center)
                index == answered -> {
                    drawCircle(doneColor, currentRadius, center)
                    drawCircle(holeColor, currentRadius - ring, center)
                }
                else -> {
                    drawCircle(pendingColor, dotRadius, center)
                    drawCircle(holeColor, dotRadius - ring, center)
                }
            }
        }
    }
}

/** Respuestas en una sola lista; tocar una la guarda. "No lo se" es una mas. */
@Composable
private fun AnswerList(
    options: List<AnswerOption>,
    enabled: Boolean,
    onAnswer: (AnswerOption) -> Unit
) {
    val colors = AccessPathTheme.colors
    Surface(
        shape = FormFieldShape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.lineStrong),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                if (index > 0) HorizontalDivider(color = colors.line)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clickable(
                            enabled = enabled,
                            role = Role.Button,
                            onClick = { onAnswer(option) }
                        )
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}

/** Silueta de la pregunta y su lista de respuestas. */
@Composable
private fun QuestionSkeleton(show: Boolean) {
    SkeletonLayout(
        show = show,
        loadingLabel = "Cargando pregunta",
        modifier = Modifier.fillMaxWidth()
    ) {
        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.35f).height(18.dp))
        Spacer(modifier = Modifier.height(14.dp))
        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.85f).height(24.dp))
        Spacer(modifier = Modifier.height(16.dp))
        SkeletonBlock(
            modifier = Modifier.fillMaxWidth().height(240.dp),
            shape = FormFieldShape
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhotoLabelChips(
    selectedLabel: String,
    onLabelChange: (String) -> Unit
) {
    val colors = AccessPathTheme.colors
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        PHOTO_LABELS.forEach { (key, text) ->
            val selected = selectedLabel == key
            FilterChip(
                selected = selected,
                onClick = { onLabelChange(key) },
                label = { Text(text) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics(mergeDescendants = true) {
                        stateDescription = if (selected) "Seleccionado" else "No seleccionado"
                    },
                leadingIcon = if (selected) {
                    {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    null
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.tint,
                    selectedLabelColor = colors.textPrimary,
                    selectedLeadingIconColor = colors.primary
                )
            )
        }
    }
}

@Composable
private fun ExistingPhotoCard(
    photo: SubmissionPhoto,
    index: Int,
    state: ContributeUiState,
    onLabelChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onDelete: () -> Unit
) {
    val colors = AccessPathTheme.colors
    val edit = state.photoEdits[photo.id]
    val label = edit?.label ?: photo.suggestedSlot.orEmpty()
    val description = edit?.description ?: photo.description.orEmpty()
    GroupCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RemotePhoto(
                url = photo.displayUrl,
                contentDescription = photo.altText("ti"),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(FormFieldShape)
            )
            Text(
                text = "Foto publicada ${index + 1}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Text(
                text = "Etiqueta",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary
            )
            PhotoLabelChips(selectedLabel = label, onLabelChange = onLabelChange)
            OutlinedTextField(
                value = description,
                onValueChange = onDescriptionChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Descripción (texto alternativo)") },
                shape = FormFieldShape,
                colors = formFieldColors()
            )
            LinkText(text = "Borrar foto", onClick = onDelete, color = colors.error)
        }
    }
}

@Composable
private fun NewPhotoCard(
    photo: DraftPhoto,
    index: Int,
    onLabelChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onRemove: () -> Unit
) {
    val colors = AccessPathTheme.colors
    GroupCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PickedPhotoThumbnail(
                base64 = photo.base64,
                contentDescription = photo.description.takeIf { it.isNotBlank() }
                    ?: "Vista previa de la foto nueva ${index + 1}",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(FormFieldShape)
            )
            Text(
                text = "Nueva · se publicará al pulsar «Publicar» · ${formatPhotoSize(photo.sizeBytes)}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Text(
                text = "Etiqueta",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary
            )
            PhotoLabelChips(selectedLabel = photo.label, onLabelChange = onLabelChange)
            OutlinedTextField(
                value = photo.description,
                onValueChange = onDescriptionChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Descripción (texto alternativo)") },
                shape = FormFieldShape,
                colors = formFieldColors()
            )
            LinkText(text = "Quitar foto", onClick = onRemove, color = colors.error)
        }
    }
}
