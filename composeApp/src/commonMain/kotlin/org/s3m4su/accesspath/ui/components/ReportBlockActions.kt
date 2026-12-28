package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import org.s3m4su.accesspath.data.api.AccountApi
import org.s3m4su.accesspath.data.api.ReportReason
import org.s3m4su.accesspath.data.api.ReportRequest
import org.s3m4su.accesspath.data.api.ReportTarget
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState
import androidx.compose.runtime.collectAsState
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Acciones de moderacion de una valoracion ajena: denunciar el comentario y
 * bloquear a su autor. Solo se muestran con sesion iniciada. Objetivos de 48 dp.
 */
@Composable
fun ReportBlockActions(
    submissionId: Long,
    authorName: String,
    hasComment: Boolean,
    modifier: Modifier = Modifier
) {
    val auth by AuthRepository.state.collectAsState()
    val me = (auth as? AuthState.Authenticated)?.user?.username
    if (auth !is AuthState.Authenticated || me == authorName) return

    val colors = AccessPathTheme.colors
    val scope = rememberCoroutineScope()
    var showReport by remember { mutableStateOf(false) }
    var showBlock by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (hasComment) {
                TextButton(onClick = { showReport = true }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text("Denunciar", color = colors.textSecondary)
                }
            }
            TextButton(onClick = { showBlock = true }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("Bloquear a $authorName", color = colors.textSecondary)
            }
        }
        notice?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }

    if (showReport) {
        var reason by remember { mutableStateOf(ReportReason.INAPPROPRIATE) }
        AlertDialog(
            onDismissRequest = { showReport = false },
            title = { Text("Denunciar comentario") },
            text = {
                Column {
                    ReportReason.entries.forEach { r ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .selectable(selected = reason == r, role = Role.RadioButton, onClick = { reason = r }),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = reason == r, onClick = null)
                            Text(r.label, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showReport = false
                    scope.launch {
                        AccountApi.report(ReportRequest(ReportTarget.COMMENT.key, submissionId, reason.key)).fold(
                            onSuccess = { notice = "Gracias. Revisaremos la denuncia." },
                            onFailure = { notice = it.message ?: "No se pudo enviar la denuncia." }
                        )
                    }
                }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Enviar denuncia") }
            },
            dismissButton = { TextButton(onClick = { showReport = false }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Cancelar") } }
        )
    }

    if (showBlock) {
        AlertDialog(
            onDismissRequest = { showBlock = false },
            title = { Text("Bloquear a $authorName") },
            text = { Text("Dejarás de ver sus comentarios y fotos. Puedes desbloquearlo más adelante.") },
            confirmButton = {
                TextButton(onClick = {
                    showBlock = false
                    scope.launch {
                        AccountApi.blockAuthorOf(submissionId).fold(
                            onSuccess = { notice = "Usuario bloqueado. Verás el cambio al recargar el sitio." },
                            onFailure = { notice = it.message ?: "No se pudo bloquear." }
                        )
                    }
                }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Bloquear") }
            },
            dismissButton = { TextButton(onClick = { showBlock = false }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Cancelar") } }
        )
    }
}

/** Aviso de privacidad junto a cualquier selector de fotos. */
@Composable
fun PhotoPrivacyNotice(modifier: Modifier = Modifier) {
    Text(
        text = "Evita que salgan caras, matrículas u otros datos personales. " +
            "Si aparecen, tapa o recorta la imagen antes de subirla.",
        style = MaterialTheme.typography.bodySmall,
        color = AccessPathTheme.colors.textSecondary,
        modifier = modifier
    )
}
