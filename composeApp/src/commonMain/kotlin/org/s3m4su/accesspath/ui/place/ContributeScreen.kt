package org.s3m4su.accesspath.ui.place

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.ui.PlatformBackHandler
import org.s3m4su.accesspath.ui.components.AccessibilityStateChip
import org.s3m4su.accesspath.ui.components.PickedPhoto
import org.s3m4su.accesspath.ui.components.PickedPhotoThumbnail
import org.s3m4su.accesspath.ui.components.SkeletonBlock
import org.s3m4su.accesspath.ui.components.SkeletonLayout
import org.s3m4su.accesspath.ui.components.formatPhotoSize
import org.s3m4su.accesspath.ui.components.rememberDelayedLoading
import org.s3m4su.accesspath.ui.components.rememberPhotoPickerLauncher
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/** Subpantalla opcional abierta desde la valoracion. */
private enum class ContributionDetail { Comment, Photo }

/**
 * Punto de entrada al flujo de contribucion. Permite abrir directamente la
 * valoracion (aspectos), el comentario o la foto desde el detalle del sitio.
 */
enum class ContributeEntry { Rating, Comment, Photo }

/**
 * Pantalla de contribucion (tras la puerta "Quiero valorar"): UNA pregunta a la
 * vez, opciones grandes full-width apiladas (>= 56dp), "No lo se" siempre
 * presente, Deshacer visible tras responder, semaforo en vivo, y salida sin
 * culpa en cualquier momento.
 *
 * La vista principal se centra en valorar aspectos. El comentario y la foto
 * son aportes opcionales e independientes que se abren en su propia pantalla
 * desde dos botones, para no recargar el formulario de valoracion.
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

    var comment by remember { mutableStateOf("") }
    var pickedPhoto by remember { mutableStateOf<PickedPhoto?>(null) }
    var detail by remember(initialEntry) {
        mutableStateOf(
            when (initialEntry) {
                ContributeEntry.Rating -> null
                ContributeEntry.Comment -> ContributionDetail.Comment
                ContributeEntry.Photo -> ContributionDetail.Photo
            }
        )
    }

    val launchPhotoPicker = rememberPhotoPickerLauncher { photo ->
        if (photo != null) {
            pickedPhoto = photo
            viewModel.onPhotoEdited()
        }
    }

    val question = state.question
    val noMoreQuestions = !state.loading && question?.criterion == null

    PlatformBackHandler(enabled = detail != null) {
        detail = null
        viewModel.clearError()
    }

    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        when (detail) {
            ContributionDetail.Comment -> CommentDetailScreen(
                placeName = place.name,
                comment = comment,
                onCommentChange = {
                    comment = it
                    viewModel.onCommentEdited()
                },
                commentSaved = state.commentSaved,
                saving = state.saving,
                error = state.error,
                onSave = { viewModel.saveComment(comment) },
                onBack = {
                    detail = null
                    viewModel.clearError()
                }
            )
            ContributionDetail.Photo -> PhotoDetailScreen(
                placeName = place.name,
                pickedPhoto = pickedPhoto,
                photoSaved = state.photoSaved,
                saving = state.saving,
                error = state.error,
                onPickPhoto = launchPhotoPicker,
                onRemovePhoto = {
                    pickedPhoto = null
                    viewModel.clearError()
                },
                onSavePhoto = { pickedPhoto?.let { viewModel.savePhoto(it.base64) } },
                onBack = {
                    detail = null
                    viewModel.clearError()
                }
            )
            null -> {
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
                                text = place.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                            if (state.answeredCount > 0) {
                                Text(
                                    text = "${state.answeredCount} respuesta${if (state.answeredCount == 1) "" else "s"} guardada${if (state.answeredCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textTertiary
                                )
                            }
                        }
                        IconButton(onClick = onClose) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Salir",
                                tint = colors.iconTint
                            )
                        }
                    }

                    Text(
                        text = "Valora los aspectos que quieras. Puedes parar cuando quieras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 12.dp)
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
                                        Text(text = "Deshacer", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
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

                    // Zona de pregunta: siempre en la misma posicion.
                    AnimatedContent(
                        targetState = Triple(showQuestionLoading, question?.criterion?.id, noMoreQuestions),
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "question"
                    ) { (loading, _, finished) ->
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
                                        SkeletonBlock(
                                            modifier = Modifier.width(180.dp).height(12.dp)
                                        )
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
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
                            finished -> {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = colors.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (state.answeredCount > 0) "¡Gracias por tu ayuda!"
                                            else "Este sitio ya está muy valorado",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "No hay más preguntas pendientes. Si quieres, añade un comentario o una foto.",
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
                                            text = criterion.prompt,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                        Text(
                                            text = "Responde solo las preguntas que quieras.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )

                                        // Opciones grandes, full-width, apiladas (>= 56dp).
                                        // Sin listas densas. "No lo se" viene del catalogo.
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

                    Spacer(modifier = Modifier.height(24.dp))

                    // Aportes opcionales en sus propias pantallas: aqui solo
                    // hay accesos claros, sin recargar la valoracion.
                    Text(
                        text = "¿Quieres añadir algo más? (opcional)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OptionalEntryButton(
                        icon = if (state.commentSaved) Icons.Default.Check else Icons.Default.Edit,
                        text = if (state.commentSaved) "Comentario añadido" else "Añadir comentario (opcional)",
                        highlighted = state.commentSaved,
                        onClick = {
                            viewModel.clearError()
                            detail = ContributionDetail.Comment
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OptionalEntryButton(
                        icon = if (state.photoSaved) Icons.Default.Check else Icons.Default.PhotoCamera,
                        text = if (state.photoSaved) "Foto añadida" else "Añadir foto (opcional)",
                        highlighted = state.photoSaved,
                        onClick = {
                            viewModel.clearError()
                            detail = ContributionDetail.Photo
                        }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = onClose,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                    ) {
                        Text(text = "Terminar", fontWeight = FontWeight.SemiBold)
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}

@Composable
private fun OptionalEntryButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val colors = AccessPathTheme.colors
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (highlighted) colors.success else colors.primary
        )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DetailHeader(
    title: String,
    onBack: () -> Unit
) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Volver a valorar",
                tint = colors.iconTint
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CommentDetailScreen(
    placeName: String,
    comment: String,
    onCommentChange: (String) -> Unit,
    commentSaved: Boolean,
    saving: Boolean,
    error: String?,
    onSave: () -> Unit,
    onBack: () -> Unit
) {
    val colors = AccessPathTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        DetailHeader(title = "Comentario (opcional)", onBack = onBack)

        Text(
            text = placeName,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textTertiary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Cuenta lo que ayude a otras personas, por ejemplo cómo es la entrada. Este paso es opcional.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (commentSaved) {
            SavedRow(text = "Comentario guardado")
            Spacer(modifier = Modifier.height(12.dp))
        }

        OutlinedTextField(
            value = comment,
            onValueChange = onCommentChange,
            modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
            label = { Text("Escribe tu comentario") },
            placeholder = { Text("Ej.: la rampa lateral es más cómoda que la entrada principal") },
            supportingText = { Text("Puedes volver sin guardar si no quieres añadir nada") },
            shape = RoundedCornerShape(16.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (!commentSaved) {
            Button(
                onClick = onSave,
                enabled = !saving && comment.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
            ) {
                Text(text = "Guardar comentario", fontWeight = FontWeight.SemiBold)
            }
        }

        if (error != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
            )
        }

        if (!commentSaved && comment.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Si vuelves a valorar sin guardar, se descartará lo escrito.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textTertiary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            onClick = onBack,
            enabled = !saving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) {
            Text(
                text = "Volver a valorar",
                fontWeight = FontWeight.SemiBold,
                color = colors.primary
            )
        }
        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun PhotoDetailScreen(
    placeName: String,
    pickedPhoto: PickedPhoto?,
    photoSaved: Boolean,
    saving: Boolean,
    error: String?,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSavePhoto: () -> Unit,
    onBack: () -> Unit
) {
    val colors = AccessPathTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        DetailHeader(title = "Foto (opcional)", onBack = onBack)

        Text(
            text = placeName,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textTertiary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Una foto ayuda a ver la entrada, el baño o la rampa. Elige una imagen de tu dispositivo. Este paso es opcional.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (photoSaved) {
            SavedRow(text = "Foto guardada")
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (pickedPhoto == null) {
            OutlinedButton(
                onClick = onPickPhoto,
                enabled = !saving,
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
                Text(text = "Elegir una foto", fontWeight = FontWeight.SemiBold)
            }
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PickedPhotoThumbnail(
                        base64 = pickedPhoto.base64,
                        contentDescription = "Vista previa de la foto seleccionada",
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Foto seleccionada",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = formatPhotoSize(pickedPhoto.sizeBytes) +
                                if (photoSaved) " · guardada" else " · lista para guardar",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    if (!photoSaved) {
                        IconButton(
                            onClick = onRemovePhoto,
                            enabled = !saving
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Quitar foto",
                                tint = colors.iconTint
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (!photoSaved) {
                Button(
                    onClick = onSavePhoto,
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                ) {
                    Text(text = "Guardar foto", fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            TextButton(
                onClick = onPickPhoto,
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(
                    text = if (photoSaved) "Elegir otra foto" else "Cambiar foto",
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary
                )
            }
        }

        if (error != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
            )
        }

        if (!photoSaved && pickedPhoto != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Si vuelves a valorar sin guardar, se descartará la foto elegida.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textTertiary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            onClick = onBack,
            enabled = !saving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) {
            Text(
                text = "Volver a valorar",
                fontWeight = FontWeight.SemiBold,
                color = colors.primary
            )
        }
        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun SavedRow(text: String) {
    val colors = AccessPathTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = colors.success,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
        }
    }
}
