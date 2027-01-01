package org.s3m4su.accesspath.ui.place

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.AnswerOption
import org.s3m4su.accesspath.data.accessibility.SubmissionPhoto
import org.s3m4su.accesspath.data.reviews.MyReviewsStore
import org.s3m4su.accesspath.ui.PlatformBackHandler
import org.s3m4su.accesspath.ui.components.FormFieldShape
import org.s3m4su.accesspath.ui.components.GroupCard
import org.s3m4su.accesspath.ui.components.LinkText
import org.s3m4su.accesspath.ui.components.PhotoPrivacyNotice
import org.s3m4su.accesspath.ui.components.PickedPhotoThumbnail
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

private enum class ContributeTab(val label: String) {
    QUESTIONS("Preguntas"),
    COMMENT("Comentario"),
    PHOTOS("Fotos")
}

/**
 * Punto de entrada al flujo de contribucion. Todos los modos abren la misma
 * pantalla unica: respuestas, comentario y fotos.
 */
enum class ContributeEntry { Rating, Comment, Photo }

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

    val question = state.question
    val answeredInSession = state.sessionAnsweredCount
    val currentPendingQuestion = question?.takeIf { q ->
        q.criterion != null && state.answers.none { it.criterionId == q.criterion.id }
    }
    val totalQuestions = state.answers.size + if (currentPendingQuestion != null) 1 else 0
    var focusedAnswerId by remember { mutableStateOf<Long?>(null) }
    val selectedQuestionIndex = focusedAnswerId
        ?.let { id -> state.answers.indexOfFirst { it.criterionId == id } }
        ?.takeIf { it >= 0 }
        ?: if (currentPendingQuestion != null) {
            totalQuestions - 1
        } else {
            (totalQuestions - 1).coerceAtLeast(0)
        }
    val selectedAnswer = state.answers.getOrNull(selectedQuestionIndex)
        ?.takeIf { selectedQuestionIndex < state.answers.size }

    // Todo es opcional: sin comentario ni fotos pendientes, Terminar cierra.
    val publishLabel = when {
        state.publishing -> "Publicando…"
        !state.hasChanges -> "Terminar"
        else -> "Publicar"
    }
    val publishEnabled = !state.publishing && !state.saving
    val onPublishClick = if (!state.hasChanges) close else ({ viewModel.publish() })

    val selectedTab = remember { mutableStateOf(ContributeTab.QUESTIONS) }
    val tab = selectedTab.value
    val pendingDelete = remember { mutableStateOf<AnsweredQuestion?>(null) }

    LaunchedEffect(selectedAnswer?.criterionId, selectedAnswer?.options?.isEmpty()) {
        val answer = selectedAnswer
        if (answer != null && answer.options.isEmpty()) {
            viewModel.startEditingAnswer(answer.criterionId)
        }
    }

    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.header)
                    .statusBarsPadding()
                    .heightIn(min = 64.dp)
                    .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = close, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Salir sin publicar",
                        tint = colors.iconTint
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Cuenta cómo es",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = place.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                Button(
                    onClick = onPublishClick,
                    enabled = publishEnabled,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text(
                        text = publishLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.header)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ContributeTab.entries.forEach { item ->
                    val selected = item == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.surface else Color.Transparent)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { selectedTab.value = item }
                            )
                            .heightIn(min = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) colors.primary else colors.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            state.error?.let { error ->
                ErrorText(
                    text = error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            AnimatedContent(
                targetState = tab,
                modifier = Modifier.weight(1f).fillMaxWidth().imePadding(),
                transitionSpec = {
                    val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (slideInHorizontally(tween(260)) { width -> direction * width } +
                        fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(tween(260)) { width -> -direction * width } +
                            fadeOut(tween(150)))
                },
                label = "contributeTab"
            ) { current ->
                when (current) {
                    ContributeTab.QUESTIONS -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 32.dp)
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

                        val loadingNext = state.loading && focusedAnswerId == null
                        if (totalQuestions > 0 && !loadingNext) {
                            val selectedIndex = selectedQuestionIndex.coerceIn(0, totalQuestions - 1)
                            fun idAt(index: Int): Long? =
                                state.answers.getOrNull(index)?.criterionId
                                    ?: currentPendingQuestion?.criterion?.id

                            QuestionPath(
                                total = totalQuestions,
                                answered = state.answers.size,
                                selectedIndex = selectedIndex,
                                finished = currentPendingQuestion == null
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { focusedAnswerId = idAt(selectedIndex - 1) },
                                    enabled = selectedIndex > 0,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ChevronLeft,
                                        contentDescription = "Pregunta anterior",
                                        tint = if (selectedIndex > 0) colors.iconTint else colors.line
                                    )
                                }
                                Text(
                                    text = "Pregunta ${selectedIndex + 1} de $totalQuestions",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { focusedAnswerId = idAt(selectedIndex + 1) },
                                    enabled = selectedIndex < totalQuestions - 1,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ChevronRight,
                                        contentDescription = "Pregunta siguiente",
                                        tint = if (selectedIndex < totalQuestions - 1) colors.iconTint else colors.line
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))

                            if (selectedAnswer != null) {
                                Text(
                                    text = selectedAnswer.prompt,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.textPrimary,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                if (selectedAnswer.options.isEmpty()) {
                                    Text(
                                        text = if (state.loadingAnswerOptionsFor == selectedAnswer.criterionId) {
                                            "Cargando opciones…"
                                        } else {
                                            "No se pudieron cargar las opciones de esta respuesta."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (state.loadingAnswerOptionsFor == selectedAnswer.criterionId) {
                                            colors.textSecondary
                                        } else {
                                            colors.error
                                        },
                                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                                    )
                                } else {
                                    AnswerList(
                                        options = selectedAnswer.options,
                                        enabled = !state.saving,
                                        selectedOptionId = selectedAnswer.answerOptionId,
                                        onAnswer = { option ->
                                            viewModel.updateAnswer(selectedAnswer.criterionId, option)
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    OutlinedButton(
                                        onClick = { pendingDelete.value = selectedAnswer },
                                        enabled = !state.saving,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, colors.error),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = colors.error
                                        )
                                    ) {
                                        Text(
                                            text = "Borrar respuesta",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            } else if (currentPendingQuestion?.criterion != null) {
                                val criterion = currentPendingQuestion.criterion!!
                                Text(
                                    text = criterion.prompt,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.textPrimary,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                AnswerList(
                                    options = currentPendingQuestion.options,
                                    enabled = !state.saving,
                                    onAnswer = { option ->
                                        focusedAnswerId = null
                                        viewModel.answer(option)
                                    }
                                )
                            }
                        } else if (state.loading || showQuestionSkeleton) {
                            QuestionPath(
                                total = 1,
                                answered = 0,
                                selectedIndex = 0,
                                finished = false
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            QuestionSkeleton(show = showQuestionSkeleton)
                        } else if (state.error != null) {
                            LinkText(
                                text = "Reintentar",
                                onClick = { viewModel.loadNextQuestion() }
                            )
                        } else {
                            Text(
                                text = "No hay más preguntas pendientes en este sitio.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textSecondary
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Todo es opcional: puedes publicar sin responder preguntas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.navigationBarsPadding().height(24.dp))
                    }

                    ContributeTab.COMMENT -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 32.dp)
                    ) {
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
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "El comentario es opcional.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.navigationBarsPadding().height(24.dp))
                    }

                    ContributeTab.PHOTOS -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 32.dp)
                    ) {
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
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Las fotos son opcionales.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.navigationBarsPadding().height(24.dp))
                    }
                }
            }
        }

        pendingDelete.value?.let { answer ->
            AlertDialog(
                onDismissRequest = { pendingDelete.value = null },
                title = { Text("¿Borrar esta respuesta?") },
                text = {
                    Text(
                        "Se eliminará tu respuesta a «${answer.prompt}» y dejará de contar en este sitio."
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.deleteAnswer(answer)
                            pendingDelete.value = null
                        }
                    ) {
                        Text("Borrar", color = colors.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDelete.value = null }) {
                        Text("Cancelar")
                    }
                }
            )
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
private fun QuestionPath(
    total: Int,
    answered: Int,
    selectedIndex: Int,
    finished: Boolean,
    modifier: Modifier = Modifier
) {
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
        val compact = total > 8
        val veryCompact = total > 12
        val dotRadius = (if (veryCompact) 4.dp else if (compact) 6.dp else 10.dp).toPx()
        val currentRadius = (if (veryCompact) 6.dp else if (compact) 8.dp else 13.dp).toPx()
        val ring = (if (veryCompact) 2.dp else if (compact) 3.dp else 4.dp).toPx()
        val stroke = (if (compact) 4.dp else 6.dp).toPx()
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
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }

        for (index in 0 until total) {
            val center = point(index)
            val selected = index == selectedIndex
            when {
                finished || index < answered -> {
                    drawCircle(doneColor, dotRadius, center)
                    if (selected) {
                        drawCircle(doneColor, currentRadius, center, style = Stroke(width = ring))
                    }
                }
                selected -> {
                    drawCircle(pendingColor, currentRadius, center)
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
    onAnswer: (AnswerOption) -> Unit,
    selectedOptionId: Long? = null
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
                val selected = selectedOptionId == option.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (selected) colors.tint else Color.Transparent)
                        .heightIn(min = 60.dp)
                        .clickable(
                            enabled = enabled,
                            role = Role.Button,
                            onClick = { onAnswer(option) }
                        )
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Seleccionada",
                            tint = colors.primary
                        )
                    }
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
