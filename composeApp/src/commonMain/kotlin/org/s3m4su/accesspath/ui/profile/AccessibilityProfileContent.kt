package org.s3m4su.accesspath.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import org.s3m4su.accesspath.data.legal.LegalLinks
import org.s3m4su.accesspath.ui.components.LabeledCheckbox
import org.s3m4su.accesspath.ui.components.LegalLink
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.accessibility.FunctionalNeed
import org.s3m4su.accesspath.ui.components.SkeletonBlock
import org.s3m4su.accesspath.ui.components.SkeletonLayout
import org.s3m4su.accesspath.ui.components.rememberDelayedLoading
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Contenido del perfil funcional de accesibilidad, reutilizable: lo usan la
 * pantalla de perfil y la de configuracion. NO lleva la cabecera con el boton
 * de volver (de eso se encarga quien lo incruste) ni el scroll: el contenido
 * se dibuja dentro del contenedor con scroll de quien lo usa.
 *
 * El ViewModel es el mismo que usa ProfileScreen (clave "profile"), asi que
 * las dos pantallas comparten estado y no se duplica la carga.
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

    if (state.loading || showSkeleton) {
        SkeletonLayout(
            show = showSkeleton,
            loadingLabel = "Cargando perfil",
            modifier = modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SkeletonBlock(modifier = Modifier.width(180.dp).height(16.dp))
                        SkeletonBlock(modifier = Modifier.fillMaxWidth().height(12.dp))
                        SkeletonBlock(modifier = Modifier.fillMaxWidth().height(12.dp))
                        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.7f).height(12.dp))
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                SkeletonBlock(modifier = Modifier.width(150.dp).height(16.dp))
                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(FunctionalNeed.entries.size) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                SkeletonBlock(modifier = Modifier.width(140.dp).height(16.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkeletonBlock(modifier = Modifier.fillMaxWidth().height(12.dp))
                    SkeletonBlock(modifier = Modifier.fillMaxWidth().height(12.dp))
                    SkeletonBlock(modifier = Modifier.fillMaxWidth(0.75f).height(12.dp))
                }
                Spacer(modifier = Modifier.height(12.dp))
                SkeletonBlock(
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Proposito, claro y por delante (opt-in informado).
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
                    text = "¿Para qué sirve esto?",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary
                )
                Text(
                    text = "Si nos cuentas qué necesidades tienes, te haremos primero las " +
                        "preguntas que más te afectan y podrás filtrar sitios por lo que " +
                        "te importa. Es totalmente opcional: sin perfil, la app funciona " +
                        "igual. No es un diagnóstico y puedes borrarlo cuando quieras.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Mis necesidades",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(12.dp))

        // Objetivos grandes (>= 56dp), apilados, seleccion multiple.
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FunctionalNeed.entries.forEach { need ->
                val selected = need.key in state.selectedNeeds
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) colors.primary.copy(alpha = 0.12f) else colors.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            stateDescription = if (selected) "Seleccionado" else "No seleccionado"
                        }
                        .clickable { viewModel.toggleNeed(need.key) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = need.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            color = if (selected) colors.primary else colors.textPrimary
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Seleccionado",
                                tint = colors.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        state.error?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Assertive }
            )
        }

        if (state.saved) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = colors.success,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Perfil guardado",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }

        // Informacion previa al consentimiento (finalidad, uso y retirada).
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
                    text = "Antes de dar tu consentimiento",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary
                )
                Text(
                    text = "Estas necesidades pueden considerarse datos de salud, una categoría " +
                        "especial de datos personales. Solo las usaremos para ordenar las preguntas " +
                        "que te hacemos y para mostrarte qué sitios encajan contigo. Nunca se " +
                        "muestran a otras personas ni se usan para otra cosa.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Text(
                    text = "Puedes retirar tu consentimiento y borrar el perfil cuando quieras desde " +
                        "esta pantalla; la app seguirá funcionando igual.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                LegalLink("Política de privacidad", LegalLinks.PRIVACY)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        if (!state.hasConsent) {
            LabeledCheckbox(
                checked = state.consentChecked,
                onCheckedChange = viewModel::onConsentChange,
                label = "Doy mi consentimiento explícito para que AccessPath trate mis necesidades " +
                    "de accesibilidad con esta finalidad."
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Button(
            onClick = { viewModel.save() },
            enabled = state.canSave,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
        ) {
            Text(
                text = if (state.hasConsent) "Guardar cambios" else "Guardar y dar consentimiento",
                fontWeight = FontWeight.Medium
            )
        }

        if (state.hasConsent && onOpenPriorities != null) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onOpenPriorities,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary)
            ) {
                Text(
                    text = "Mis prioridades",
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (state.hasConsent) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = { viewModel.delete() },
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Borrar mi perfil y retirar el consentimiento",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
