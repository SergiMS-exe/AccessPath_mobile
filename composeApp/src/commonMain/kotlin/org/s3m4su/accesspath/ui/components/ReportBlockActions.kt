package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.accessibility.SubmissionPhoto
import org.s3m4su.accesspath.data.api.AccountApi
import org.s3m4su.accesspath.data.api.ReportReason
import org.s3m4su.accesspath.data.api.ReportRequest
import org.s3m4su.accesspath.data.api.ReportTarget
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

private data class ReportOption(
    val target: ReportTarget,
    val targetId: Long,
    val label: String
)

/**
 * Acciones de moderacion reutilizables para comentarios, fotos y lugares:
 * denunciar (con motivo y detalles opcionales) y bloquear al autor de una
 * valoracion. Solo se muestran con sesion iniciada. Objetivos de 48 dp.
 */
@Composable
fun ReportBlockActions(
    submissionId: Long? = null,
    authorName: String? = null,
    hasComment: Boolean = false,
    photos: List<SubmissionPhoto> = emptyList(),
    placeId: Long? = null,
    modifier: Modifier = Modifier,
    onBlocked: (() -> Unit)? = null,
    onReported: (() -> Unit)? = null
) {
    val auth by AuthRepository.state.collectAsState()
    if (auth !is AuthState.Authenticated) return

    val options = buildList {
        if (hasComment && submissionId != null) {
            add(ReportOption(ReportTarget.COMMENT, submissionId, "El comentario"))
        }
        photos.forEachIndexed { index, photo ->
            if (photo.id > 0) {
                add(ReportOption(ReportTarget.PHOTO, photo.id, "Foto ${index + 1}"))
            }
        }
        if (placeId != null && placeId > 0) {
            add(ReportOption(ReportTarget.PLACE, placeId, "El lugar"))
        }
    }
    val me = (auth as AuthState.Authenticated).user.username
    val canBlock = submissionId != null && !authorName.isNullOrBlank() && authorName != me
    if (options.isEmpty() && !canBlock) return

    val colors = AccessPathTheme.colors
    val scope = rememberCoroutineScope()
    var showReport by remember { mutableStateOf(false) }
    var showBlock by remember { mutableStateOf(false) }
    var reportBusy by remember { mutableStateOf(false) }
    var blockBusy by remember { mutableStateOf(false) }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (options.isNotEmpty()) {
                TextButton(
                    onClick = {
                        dialogError = null
                        showReport = true
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = if (options.size == 1 && options.first().target == ReportTarget.PLACE) {
                            "Denunciar lugar"
                        } else "Denunciar",
                        color = colors.textSecondary
                    )
                }
            }
            if (canBlock && submissionId != null && authorName != null) {
                TextButton(
                    onClick = {
                        dialogError = null
                        showBlock = true
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Bloquear a $authorName", color = colors.textSecondary)
                }
            }
        }
        notice?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }

    if (showReport) {
        ReportDialog(
            options = options,
            busy = reportBusy,
            error = dialogError,
            onDismiss = {
                if (!reportBusy) {
                    showReport = false
                    dialogError = null
                }
            },
            onSubmit = { option, reason, details ->
                if (reportBusy) return@ReportDialog
                reportBusy = true
                dialogError = null
                scope.launch {
                    AccountApi.report(
                        ReportRequest(
                            targetType = option.target.key,
                            targetId = option.targetId,
                            reason = reason.key,
                            details = details.trim()
                        )
                    ).fold(
                        onSuccess = {
                            reportBusy = false
                            showReport = false
                            notice = "Gracias. Revisaremos la denuncia."
                            onReported?.invoke()
                        },
                        onFailure = { err ->
                            reportBusy = false
                            dialogError = err.message?.takeIf { it.isNotBlank() }
                                ?: "No se pudo enviar la denuncia."
                        }
                    )
                }
            }
        )
    }

    if (showBlock && submissionId != null && authorName != null) {
        val blockSubmissionId = submissionId
        val blockAuthorName = authorName
        AlertDialog(
            onDismissRequest = { if (!blockBusy) showBlock = false },
            title = { Text("Bloquear a $blockAuthorName") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dejarás de ver sus comentarios y fotos. Puedes desbloquearlo más adelante en Configuración > Usuarios bloqueados.")
                    dialogError?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (blockBusy) return@TextButton
                        blockBusy = true
                        dialogError = null
                        scope.launch {
                            AccountApi.blockAuthorOf(blockSubmissionId).fold(
                                onSuccess = {
                                    blockBusy = false
                                    showBlock = false
                                    notice = "Usuario bloqueado. Ya no verás su contenido."
                                    onBlocked?.invoke()
                                },
                                onFailure = { err ->
                                    blockBusy = false
                                    dialogError = err.message?.takeIf { it.isNotBlank() }
                                        ?: "No se pudo bloquear."
                                }
                            )
                        }
                    },
                    enabled = !blockBusy,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Bloquear") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBlock = false },
                    enabled = !blockBusy,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun ReportDialog(
    options: List<ReportOption>,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSubmit: (ReportOption, ReportReason, String) -> Unit
) {
    var option by remember(options) { mutableStateOf(options.first()) }
    var reason by remember { mutableStateOf(ReportReason.INAPPROPRIATE) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (option.target == ReportTarget.PLACE) "Denunciar lugar"
                else "Denunciar contenido"
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (options.size > 1) {
                    Text(
                        text = "¿Qué quieres denunciar?",
                        style = MaterialTheme.typography.labelLarge
                    )
                    options.forEach { candidate ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = option == candidate,
                                    role = Role.RadioButton,
                                    onClick = { option = candidate }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = option == candidate, onClick = null)
                            Text(candidate.label, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                } else {
                    Text(
                        text = "Contenido: ${options.first().label}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Text(
                    text = "Motivo",
                    style = MaterialTheme.typography.labelLarge
                )
                ReportReason.entries.forEach { candidate ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = reason == candidate,
                                role = Role.RadioButton,
                                onClick = { reason = candidate }
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = reason == candidate, onClick = null)
                        Text(candidate.label, modifier = Modifier.padding(start = 8.dp))
                    }
                }

                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(500) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Detalles (opcional)") },
                    supportingText = { Text("${details.length}/500") }
                )

                error?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(option, reason, details) },
                enabled = !busy,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(if (busy) "Enviando…" else "Enviar denuncia")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) { Text("Cancelar") }
        }
    )
}

/** Aviso de privacidad junto a cualquier selector de fotos. */
@Composable
fun PhotoPrivacyNotice(modifier: Modifier = Modifier) {
    Text(
        text = "Antes de subirla: evita que salgan caras, matrículas u otros datos personales. " +
            "Eliminamos la ubicación y los metadatos de la imagen, pero no lo que se ve en ella. " +
            "Las fotos son públicas y se publican junto a tu comentario.",
        style = MaterialTheme.typography.bodySmall,
        color = AccessPathTheme.colors.textSecondary,
        modifier = modifier
    )
}
