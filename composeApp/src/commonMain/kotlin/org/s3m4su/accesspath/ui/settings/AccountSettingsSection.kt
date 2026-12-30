package org.s3m4su.accesspath.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState
import org.s3m4su.accesspath.data.legal.DATA_ATTRIBUTIONS
import org.s3m4su.accesspath.data.legal.LegalLinks
import org.s3m4su.accesspath.map.shareText
import org.s3m4su.accesspath.ui.components.GroupCard
import org.s3m4su.accesspath.ui.components.LegalLink
import org.s3m4su.accesspath.ui.components.LinkText
import org.s3m4su.accesspath.ui.components.SectionTitle
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

private enum class AccountDialog { NONE, PASSWORD, DELETE, LOGOUT_ALL, BLOCKED }

/**
 * Secciones "Cuenta" y "Tus datos": contrasena, sesiones, bloqueos, exportacion
 * y borrado. [between] se pinta entre las dos (y es lo unico sin sesion).
 */
@Composable
fun AccountSettingsSection(
    modifier: Modifier = Modifier,
    between: @Composable () -> Unit = {}
) {
    val colors = AccessPathTheme.colors
    val auth by AuthRepository.state.collectAsState()
    val user = (auth as? AuthState.Authenticated)?.user
    if (user == null) {
        between()
        return
    }

    val viewModel: AccountViewModel = viewModel(key = "account") { AccountViewModel() }
    val state by viewModel.state.collectAsState()
    var dialog by remember { mutableStateOf(AccountDialog.NONE) }

    LaunchedEffect(state.exportReady) {
        state.exportReady?.let {
            shareText("Mis datos de AccessPath", it)
            viewModel.consumeExport()
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        SectionTitle(text = "Cuenta")
        Spacer(Modifier.height(12.dp))
        GroupCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (user.username.isNotBlank()) {
                        Text(
                            text = user.username,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary
                        )
                    }
                    Text(
                        text = user.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                LinkText(text = "Cerrar sesión", onClick = { AuthRepository.logout() })
            }
            HorizontalDivider(color = colors.line)
            SettingsRow(
                title = "Cambiar contraseña",
                enabled = !state.busy,
                onClick = { viewModel.clearMessages(); dialog = AccountDialog.PASSWORD }
            )
            HorizontalDivider(color = colors.line)
            SettingsRow(
                title = "Cerrar sesión en todos los dispositivos",
                enabled = !state.busy,
                onClick = { dialog = AccountDialog.LOGOUT_ALL }
            )
            HorizontalDivider(color = colors.line)
            SettingsRow(
                title = "Usuarios bloqueados",
                enabled = !state.busy,
                onClick = {
                    viewModel.clearMessages()
                    viewModel.loadBlocked()
                    dialog = AccountDialog.BLOCKED
                }
            )
        }

        Spacer(Modifier.height(28.dp))
        between()
        Spacer(Modifier.height(28.dp))

        SectionTitle(text = "Tus datos")
        Spacer(Modifier.height(12.dp))
        GroupCard {
            SettingsRow(
                title = "Descargar mis datos",
                description = "Un archivo JSON con todo lo que guardamos",
                enabled = !state.busy,
                icon = Icons.Filled.Download,
                onClick = { viewModel.clearMessages(); viewModel.requestExport() }
            )
            HorizontalDivider(color = colors.line)
            SettingsRow(
                title = "Eliminar mi cuenta",
                description = "Borra la cuenta, los comentarios y las fotos",
                enabled = !state.busy,
                titleColor = colors.error,
                onClick = { viewModel.clearMessages(); dialog = AccountDialog.DELETE }
            )
        }
        LegalLink(
            text = "Cómo pedir el borrado desde la web",
            path = LegalLinks.DELETE_ACCOUNT,
            color = colors.textSecondary
        )
    }

    // El resultado se avisa en un dialogo: las dos tarjetas quedan lejos una de
    // otra y un texto suelto podria aparecer fuera de la vista.
    val notice = state.error ?: state.message
    if (notice != null && dialog == AccountDialog.NONE) {
        AlertDialog(
            onDismissRequest = { viewModel.clearMessages() },
            text = {
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (state.error != null) colors.error else colors.textPrimary,
                    modifier = Modifier.semantics {
                        liveRegion = if (state.error != null) LiveRegionMode.Assertive
                        else LiveRegionMode.Polite
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.clearMessages() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Entendido") }
            }
        )
    }

    when (dialog) {
        AccountDialog.PASSWORD -> PasswordDialog(
            onDismiss = { dialog = AccountDialog.NONE },
            onConfirm = { cur, next, conf -> viewModel.changePassword(cur, next, conf); dialog = AccountDialog.NONE }
        )
        AccountDialog.DELETE -> DeleteDialog(
            onDismiss = { dialog = AccountDialog.NONE },
            onConfirm = { pwd -> viewModel.deleteAccount(pwd); dialog = AccountDialog.NONE }
        )
        AccountDialog.BLOCKED -> BlockedUsersDialog(
            users = state.blockedUsers,
            loading = state.blockedLoading,
            unblockingIds = state.unblockingIds,
            error = state.error,
            message = state.message,
            onUnblock = { viewModel.unblock(it) },
            onRetry = { viewModel.loadBlocked() },
            onDismiss = { viewModel.clearMessages(); dialog = AccountDialog.NONE }
        )
        AccountDialog.LOGOUT_ALL -> AlertDialog(
            onDismissRequest = { dialog = AccountDialog.NONE },
            title = { Text("Cerrar todas las sesiones") },
            text = { Text("Se cerrará tu sesión en todos los dispositivos, incluido este.") },
            confirmButton = {
                TextButton(onClick = { viewModel.logoutAll(); dialog = AccountDialog.NONE }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Cerrar sesiones") }
            },
            dismissButton = {
                TextButton(onClick = { dialog = AccountDialog.NONE }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Cancelar") }
            }
        )
        AccountDialog.NONE -> Unit
    }
}

@Composable
private fun PasswordDialog(onDismiss: () -> Unit, onConfirm: (String, String, String) -> Unit) {
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cambiar contraseña") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mínimo 10 caracteres. Se cerrarán tus sesiones en otros dispositivos.", style = MaterialTheme.typography.bodySmall)
                PasswordField("Contraseña actual", current) { current = it }
                PasswordField("Contraseña nueva", next) { next = it }
                PasswordField("Repite la contraseña nueva", confirm) { confirm = it }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(current, next, confirm) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Cambiar") } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Cancelar") } }
    )
}

@Composable
private fun DeleteDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eliminar mi cuenta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Se borrarán tu correo, perfil, guardados, comentarios y fotos. Esta acción no se puede deshacer. " +
                        "Tus respuestas de accesibilidad pueden conservarse de forma anónima (consulta la política de privacidad).",
                    style = MaterialTheme.typography.bodyMedium
                )
                PasswordField("Confirma tu contraseña", password) { password = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(password) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("Eliminar cuenta", color = AccessPathTheme.colors.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Cancelar") } }
    )
}

@Composable
private fun PasswordField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun BlockedUsersDialog(
    users: List<org.s3m4su.accesspath.data.api.BlockedUserDto>,
    loading: Boolean,
    unblockingIds: Set<Long>,
    error: String?,
    message: String?,
    onUnblock: (Long) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Usuarios bloqueados") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Deja de ver el contenido de estas personas. Puedes desbloquearlas cuando quieras.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                message?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                error?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
                    )
                }
                when {
                    loading -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.defaultMinSize(minWidth = 20.dp, minHeight = 20.dp), strokeWidth = 2.dp)
                            Text("Cargando…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    users.isEmpty() && error == null -> Text(
                        text = "No has bloqueado a ningún usuario.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    else -> users.forEach { user ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.username.ifBlank { "Usuario ${user.userId}" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                user.createdAt?.let { date ->
                                    Text(
                                        text = "Bloqueado el ${date.take(10)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(
                                onClick = { onUnblock(user.userId) },
                                enabled = user.userId !in unblockingIds,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(if (user.userId in unblockingIds) "Desbloqueando…" else "Desbloquear")
                            }
                        }
                    }
                }
                if (error != null && users.isEmpty() && !loading) {
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) { Text("Reintentar") }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) { Text("Cerrar") }
        }
    )
}

/** Enlaces legales (borrador pendiente de revision) y atribuciones de datos. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LegalSettingsSection(modifier: Modifier = Modifier) {
    val colors = AccessPathTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            LegalLink("Privacidad", LegalLinks.PRIVACY, color = colors.textSecondary)
            LegalLink("Términos de uso", LegalLinks.TERMS, color = colors.textSecondary)
            LegalLink("Aviso legal", LegalLinks.LEGAL_NOTICE, color = colors.textSecondary)
            LegalLink("Almacenamiento local", LegalLinks.LOCAL_STORAGE, color = colors.textSecondary)
            LegalLink("Normas de contenido", LegalLinks.CONTENT_RULES, color = colors.textSecondary)
            LegalLink("Declaración de accesibilidad", LegalLinks.ACCESSIBILITY, color = colors.textSecondary)
        }
        Text(
            text = "Textos en borrador, pendientes de revisión legal.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
        DATA_ATTRIBUTIONS.forEach {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
