package org.s3m4su.accesspath.ui.place

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.SubmissionPhoto
import org.s3m4su.accesspath.ui.components.AccessibilityStateChip
import org.s3m4su.accesspath.ui.components.PhotoPrivacyNotice
import org.s3m4su.accesspath.ui.components.PickedPhotoThumbnail
import org.s3m4su.accesspath.ui.components.RemotePhoto
import org.s3m4su.accesspath.ui.components.SkeletonBlock
import org.s3m4su.accesspath.ui.components.SkeletonLayout
import org.s3m4su.accesspath.ui.components.formatPhotoSize
import org.s3m4su.accesspath.ui.components.rememberDelayedLoading
import org.s3m4su.accesspath.ui.components.rememberPhotoPickerLauncher
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Punto de entrada al flujo de contribucion. Todos los modos abren la misma
 * pantalla unica "Cuenta tu experiencia": respuestas, comentario y fotos.
 */
enum class ContributeEntry { Rating, Comment, Photo }

/** Preguntas que se ofrecen al empezar; se pueden pedir mas de 3 en 3. */
private const val INITIAL_QUESTIONS = 5
private const val MORE_QUESTIONS = 3

/**
 * Pantalla unica "Cuenta tu experiencia": respuestas (una pregunta a la vez,
 * se guardan al responder), comentario y fotos se editan en el mismo lugar y
 * se publican juntos en PUT /submissions. Todo es opcional, pero no se puede
 * publicar vacio. Salida sin culpa en cualquier momento.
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
        viewModel(key = "contribute-${place.id}") { ContributeViewModel(placeId) }
    val state by viewModel.state.collectAsState()
    val showQuestionSkeleton = rememberDelayedLoading(state.loading)
    val showQuestionLoading = state.loading || showQuestionSkeleton

    val launchPhotoPicker = rememberPhotoPickerLauncher { photo ->
        if (photo != null) viewModel.addPhoto(photo)
    }

    LaunchedEffect(state.published) {
        if (state.published) onClose()
    }

    val question = state.question
    var shownQuestions by remember(place.id) { mutableStateOf(INITIAL_QUESTIONS) }
    val answeredInSession = state.sessionAnsweredCount
    val hasMoreQuestions = question?.criterion != null
    val questionActive = !state.loading && hasMoreQuestions && answeredInSession < shownQuestions
    val finishedBatch = !state.loading && answeredInSession > 0 &&
        (answeredInSession >= shownQuestions || !hasMoreQuestions)
    val noQuestions = !state.loading && !hasMoreQuestions && answeredInSession == 0

    // Inicio del lote actual: 0 para las 5 primeras; luego lotes de 3.
    val batchStart = if (shownQuestions <= INITIAL_QUESTIONS) {
        0
    } else {
        val batch = ((shownQuestions - INITIAL_QUESTIONS) + MORE_QUESTIONS - 1) / MORE_QUESTIONS
        INITIAL_QUESTIONS + (batch - 1) * MORE_QUESTIONS
    }
    val batchTotal = shownQuestions - batchStart
    val answeredInBatch = (answeredInSession - batchStart).coerceIn(0, batchTotal)
    val progressTotal = if (!hasMoreQuestions && answeredInSession > 0) {
        maxOf(1, answeredInBatch)
    } else {
        batchTotal
    }
    val currentQuestionNumber = (answeredInSession - batchStart + 1).coerceIn(1, progressTotal)
    val questionPhase = when {
        showQuestionLoading -> "loading"
        finishedBatch -> "finished"
        noQuestions -> "empty"
        questionActive -> "question"
        else -> "empty"
    }

    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            // Cabecera: titulo + salida sin culpa siempre visible.
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.mySubmission != null) "Editar mi experiencia"
                        else "Cuenta tu experiencia",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = place.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textTertiary,
                        maxLines = 1
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Salir sin publicar",
                        tint = colors.iconTint
                    )
                }
            }

            Text(
                text = "Todo es opcional: responde, escribe o sube fotos solo de lo que quieras contar.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            if (state.loadingSubmission) {
                Text(
                    text = "Cargando tu experiencia…",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            state.error?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Assertive }
                )
            }

            // ---------- 1. Preguntas ----------
            SectionHeading(
                text = "1. Preguntas rápidas",
                trailing = if (state.answeredCount > 0 || state.answeredCount == 0) {
                    "${state.answeredCount} respuesta${if (state.answeredCount == 1) "" else "s"} guardada${if (state.answeredCount == 1) "" else "s"}"
                } else null
            )
            Text(
                text = "Valora los aspectos que quieras. Cada respuesta se guarda al momento y puedes parar cuando quieras.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            // Semaforo en vivo + Deshacer de la ultima respuesta.
            state.lastResult?.let { result ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = colors.success,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = result.dimension.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                                AccessibilityStateChip(state = result.dimension.state)
                            }
                        }
                        TextButton(
                            onClick = { viewModel.undo() },
                            enabled = !state.saving
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(text = "Cambiar la respuesta anterior", fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Zona de pregunta: siempre en la misma posicion.
            AnimatedContent(
                targetState = Triple(showQuestionLoading, question?.criterion?.id, questionPhase),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "question"
            ) { (loading, _, phase) ->
                when {
                    loading -> {
                        SkeletonLayout(
                            show = showQuestionSkeleton,
                            loadingLabel = "Cargando pregunta",
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SkeletonBlock(
                                        modifier = Modifier
                                            .fillMaxWidth(0.85f)
                                            .height(26.dp)
                                    )
                                    SkeletonBlock(
                                        modifier = Modifier
                                            .fillMaxWidth(0.65f)
                                            .height(26.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    repeat(4) {
                                        SkeletonBlock(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(56.dp),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    phase == "finished" -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Has contestado ${state.sessionDefinedCount} " +
                                        "pregunta${if (state.sessionDefinedCount == 1) "" else "s"}. Gracias.",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary
                                )
                                if (hasMoreQuestions) {
                                    OutlinedButton(
                                        onClick = { shownQuestions += MORE_QUESTIONS },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = colors.primary
                                        )
                                    ) {
                                        Text(text = "Responder 3 más", fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                    phase == "empty" -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No hay más preguntas pendientes en este sitio.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Si quieres, añade un comentario o una foto más abajo.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                    else -> {
                        val criterion = question?.criterion
                        if (criterion != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Pregunta $currentQuestionNumber de $progressTotal",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 17.sp,
                                        lineHeight = 24.sp
                                    ),
                                    color = colors.textSecondary,
                                    modifier = Modifier.semantics {
                                        liveRegion = LiveRegionMode.Polite
                                    }
                                )
                                Text(
                                    text = criterion.prompt,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                Text(
                                    text = "Responde solo las preguntas que quieras.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    question.options.forEach { option ->
                                        Button(
                                            onClick = { viewModel.answer(option) },
                                            enabled = !state.saving,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 56.dp),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = if (option.isUnsure) {
                                                ButtonDefaults.buttonColors(
                                                    containerColor = colors.surfaceVariant,
                                                    contentColor = colors.textSecondary
                                                )
                                            } else {
                                                ButtonDefaults.buttonColors(
                                                    containerColor = colors.surface,
                                                    contentColor = colors.textPrimary
                                                )
                                            }
                                        ) {
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = colors.divider.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(16.dp))

            // ---------- 2. Comentario ----------
            SectionHeading(text = "2. Comentario")
            Text(
                text = "Cuéntalo con tus palabras (opcional). Ayuda a otras personas a saber cómo es el sitio.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            OutlinedTextField(
                value = state.comment,
                onValueChange = viewModel::onCommentChange,
                modifier = Modifier.fillMaxWidth().heightIn(min = 132.dp),
                label = { Text("Comentario (opcional)") },
                placeholder = { Text("Ej.: la rampa lateral es más cómoda que la entrada principal") },
                supportingText = {
                    Text("${state.comment.length}/$MAX_EXPERIENCE_COMMENT")
                },
                shape = RoundedCornerShape(16.dp)
            )
            if (state.originalComment.isNotBlank() && state.comment.isNotEmpty()) {
                TextButton(
                    onClick = { viewModel.clearComment() },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Borrar comentario", color = colors.error)
                }
            }
            if (state.commentChanged && state.comment.trim().isEmpty() && state.originalComment.isNotBlank()) {
                Text(
                    text = "Se borrará tu comentario al publicar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = colors.divider.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(16.dp))

            // ---------- 3. Fotos ----------
            SectionHeading(
                text = "3. Fotos (${state.photoCount}/$MAX_EXPERIENCE_PHOTOS)"
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                PhotoPrivacyNotice(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (state.keptExistingPhotos.isEmpty() && state.newPhotos.isEmpty()) {
                Text(
                    text = "Aún no has añadido fotos a esta experiencia.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            } else {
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
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Assertive }
                )
            }

            if (state.canAddPhoto) {
                OutlinedButton(
                    onClick = launchPhotoPicker,
                    enabled = !state.publishing,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary)
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Añadir foto", fontWeight = FontWeight.Medium)
                }
            } else {
                Text(
                    text = "Máximo de $MAX_EXPERIENCE_PHOTOS fotos alcanzado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = colors.divider.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(16.dp))

            // ---------- 4. Resumen y publicar ----------
            SectionHeading(text = "4. Resumen y publicar")
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryLine(
                        "• ${state.answeredCount} respuesta${if (state.answeredCount == 1) "" else "s"} guardada${if (state.answeredCount == 1) "" else "s"}"
                    )
                    val commentSummary = when {
                        state.commentChanged && state.comment.isBlank() -> "se borrará"
                        state.commentChanged -> "se publicará"
                        state.originalComment.isNotBlank() -> "sin cambios"
                        else -> "ninguno"
                    }
                    SummaryLine("• Comentario: $commentSummary")
                    val photoSummary = buildString {
                        append("• ${state.newPhotos.size} foto${if (state.newPhotos.size == 1) "" else "s"} nueva${if (state.newPhotos.size == 1) "" else "s"}")
                        if (state.deletedPhotoIds.isNotEmpty()) {
                            append(", ${state.deletedPhotoIds.size} por borrar")
                        }
                    }
                    SummaryLine(photoSummary)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { viewModel.publish() },
                enabled = state.hasChanges && !state.publishing && !state.saving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
            ) {
                if (state.publishing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Publicando…", fontWeight = FontWeight.Medium)
                } else {
                    Text(text = "Publicar", fontWeight = FontWeight.Medium)
                }
            }
            if (!state.hasChanges && !state.publishing) {
                Text(
                    text = "Añade un comentario, una foto o cambios para poder publicar. " +
                        "Las respuestas ya se guardan al responder.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionHeading(text: String, trailing: String? = null) {
    val colors = AccessPathTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() }
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textTertiary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

@Composable
private fun SummaryLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = AccessPathTheme.colors.textSecondary
    )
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
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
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
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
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
                    .clip(RoundedCornerShape(12.dp))
            )
            Text(
                text = "Foto publicada ${index + 1}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textTertiary
            )
            Text(
                text = "Etiqueta",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            )
            PhotoLabelChips(selectedLabel = label, onLabelChange = onLabelChange)
            OutlinedTextField(
                value = description,
                onValueChange = onDescriptionChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Descripción (texto alternativo)") },
                supportingText = { Text("${description.length}/$MAX_PHOTO_DESCRIPTION") },
                shape = RoundedCornerShape(12.dp)
            )
            TextButton(
                onClick = onDelete,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "Borrar foto",
                    color = colors.error,
                    fontWeight = FontWeight.Medium
                )
            }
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
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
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
                    .clip(RoundedCornerShape(12.dp))
            )
            Text(
                text = "Nueva · se publicará al pulsar «Publicar» · ${formatPhotoSize(photo.sizeBytes)}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textTertiary
            )
            Text(
                text = "Etiqueta",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            )
            PhotoLabelChips(selectedLabel = photo.label, onLabelChange = onLabelChange)
            OutlinedTextField(
                value = photo.description,
                onValueChange = onDescriptionChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Descripción (texto alternativo)") },
                supportingText = { Text("${photo.description.length}/$MAX_PHOTO_DESCRIPTION") },
                shape = RoundedCornerShape(12.dp)
            )
            TextButton(
                onClick = onRemove,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "Quitar foto",
                    color = colors.error,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
