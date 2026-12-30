package org.s3m4su.accesspath.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.accessibility.FunctionalNeed
import org.s3m4su.accesspath.data.legal.LegalLinks
import org.s3m4su.accesspath.ui.components.GroupCard
import org.s3m4su.accesspath.ui.components.LabeledCheckbox
import org.s3m4su.accesspath.ui.components.LegalLink
import org.s3m4su.accesspath.ui.components.LinkText
import org.s3m4su.accesspath.ui.components.PrimaryButton
import org.s3m4su.accesspath.ui.components.SectionTitle
import org.s3m4su.accesspath.ui.components.SkeletonBlock
import org.s3m4su.accesspath.ui.components.SkeletonLayout
import org.s3m4su.accesspath.ui.components.rememberDelayedLoading
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/** Que mira cada necesidad, en pocas palabras. */
private val FunctionalNeed.summary: String
    get() = when (this) {
        FunctionalNeed.SILLA -> "Rampas, ascensores, puertas anchas y aseos adaptados"
        FunctionalNeed.MOVILIDAD_REDUCIDA -> "Distancias cortas, descansos y accesos sin escalones"
        FunctionalNeed.BAJA_VISION -> "Contraste, señalización grande y buena iluminación"
        FunctionalNeed.CEGUERA -> "Braille, guías táctiles y audiodescripción"
        FunctionalNeed.AUDITIVA -> "Bucle magnético, subtítulos y lengua de signos"
        FunctionalNeed.COGNITIVA -> "Lectura fácil, pictogramas y espacios tranquilos"
        FunctionalNeed.SENSORIAL -> "Ruido, luces intensas y aglomeraciones"
    }

/**
 * Contenido del perfil funcional de accesibilidad. NO lleva cabecera ni
 * scroll: se dibuja dentro del contenedor con scroll de quien lo usa.
 */
@Composable
fun AccessibilityProfileContent(
    modifier: Modifier = Modifier,
    onOpenPriorities: (() -> Unit)? = null
) {
    val colors = AccessPathTheme.colors
    val viewModel: ProfileViewModel = viewModel(key = "profile") { ProfileViewModel() }
    val state by viewModel.state.collectAsState()
    val showSkeleton = rememberDelayedLoading(state.loading)
    var confirmingDelete by remember { mutableStateOf(false) }

    if (state.loading || showSkeleton) {
        ProfileSkeleton(show = showSkeleton, modifier = modifier)
        return
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Marca lo que te afecta. Te haremos antes esas preguntas y verás qué " +
                "sitios encajan contigo. Es opcional y no es un diagnóstico.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(20.dp))

        GroupCard {
            FunctionalNeed.entries.forEachIndexed { index, need ->
                if (index > 0) HorizontalDivider(color = colors.line)
                NeedRow(
                    need = need,
                    checked = need.key in state.selectedNeeds,
                    onToggle = { viewModel.toggleNeed(need.key) }
                )
            }
        }

        if (state.hasConsent && onOpenPriorities != null) {
            Spacer(modifier = Modifier.height(12.dp))
            LinkText(text = "Ajustar qué es imprescindible", onClick = onOpenPriorities)
        }

        // Informacion previa al consentimiento (finalidad, uso y retirada).
        Spacer(modifier = Modifier.height(24.dp))
        SectionTitle(text = "Qué hacemos con esto")
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Estas necesidades pueden considerarse datos de salud, una categoría " +
                "especial de datos personales. Solo las usaremos para ordenar las preguntas " +
                "que te hacemos y para mostrarte qué sitios encajan contigo. Nunca se " +
                "muestran a otras personas ni se usan para otra cosa.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Puedes retirar tu consentimiento y borrar el perfil cuando quieras desde " +
                "esta pantalla; la app seguirá funcionando igual.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary
        )
        LegalLink("Política de privacidad", LegalLinks.PRIVACY)

        if (!state.hasConsent) {
            Spacer(modifier = Modifier.height(4.dp))
            LabeledCheckbox(
                checked = state.consentChecked,
                onCheckedChange = viewModel::onConsentChange,
                label = "Doy mi consentimiento explícito para que AccessPath trate mis necesidades " +
                    "de accesibilidad con esta finalidad."
            )
        }

        state.error?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.error,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Assertive }
            )
        }
        if (state.saved) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.success,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Perfil guardado",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        PrimaryButton(
            text = when {
                state.saving -> "Guardando…"
                state.hasConsent -> "Guardar cambios"
                else -> "Guardar y dar mi consentimiento"
            },
            onClick = { viewModel.save() },
            modifier = Modifier.fillMaxWidth(),
            enabled = state.canSave
        )

        if (state.hasConsent) {
            Spacer(modifier = Modifier.height(8.dp))
            LinkText(
                text = "Borrar mi perfil",
                onClick = { confirmingDelete = true },
                color = colors.error
            )
        }
    }

    if (confirmingDelete) {
        DeleteProfileDialog(
            onConfirm = {
                confirmingDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmingDelete = false }
        )
    }
}

@Composable
private fun DeleteProfileDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = AccessPathTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("¿Borrar tu perfil?") },
        text = {
            Text(
                "Se borran tus necesidades y se retira tu consentimiento. " +
                    "Dejarás de ver qué sitios encajan contigo."
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Borrar", color = colors.error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = colors.textPrimary) }
        }
    )
}

/** Fila con casilla: toda la fila es el objetivo tactil. */
@Composable
private fun NeedRow(need: FunctionalNeed, checked: Boolean, onToggle: () -> Unit) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = need.label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = need.summary,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun ProfileSkeleton(show: Boolean, modifier: Modifier = Modifier) {
    val colors = AccessPathTheme.colors
    SkeletonLayout(
        show = show,
        loadingLabel = "Cargando perfil",
        modifier = modifier.fillMaxWidth()
    ) {
        SkeletonBlock(modifier = Modifier.fillMaxWidth().height(16.dp))
        Spacer(modifier = Modifier.height(10.dp))
        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.7f).height(16.dp))
        Spacer(modifier = Modifier.height(24.dp))
        GroupCard {
            FunctionalNeed.entries.forEachIndexed { index, _ ->
                if (index > 0) HorizontalDivider(color = colors.line)
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SkeletonBlock(modifier = Modifier.fillMaxWidth(0.5f).height(16.dp))
                    SkeletonBlock(modifier = Modifier.fillMaxWidth(0.9f).height(14.dp))
                }
            }
        }
    }
}
