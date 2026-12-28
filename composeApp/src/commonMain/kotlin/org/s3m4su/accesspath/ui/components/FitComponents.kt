package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.FitItemDto
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

private data class FitVisual(val icon: ImageVector, val color: Color, val background: Color)

@Composable
private fun fitVisual(result: String?): FitVisual {
    val colors = AccessPathTheme.colors
    return when (result) {
        "encaja" -> FitVisual(
            Icons.Filled.CheckCircle,
            colors.success,
            colors.success.copy(alpha = 0.12f)
        )
        "con_reservas" -> FitVisual(
            Icons.Filled.Warning,
            colors.warning,
            colors.warning.copy(alpha = 0.15f)
        )
        "no_encaja" -> FitVisual(
            Icons.Filled.Cancel,
            colors.error,
            colors.error.copy(alpha = 0.10f)
        )
        else -> FitVisual(
            Icons.AutoMirrored.Filled.HelpOutline,
            colors.textSecondary,
            colors.surfaceVariant
        )
    }
}

private fun fitFallbackLabel(result: String?): String = when (result) {
    "encaja" -> "Encaja contigo"
    "con_reservas" -> "Con reservas"
    "no_encaja" -> "No encaja"
    "faltan_datos" -> "Faltan datos"
    else -> "Sin resultado"
}

private fun levelText(level: String): String = when (level) {
    "imprescindible" -> "imprescindible"
    "preferible" -> "preferible"
    else -> level
}

/** Chip compacto de "Apto para mi" para listas (texto + icono, nunca solo color). */
@Composable
fun FitBadge(
    fit: FitDto?,
    modifier: Modifier = Modifier
) {
    if (fit == null || !fit.available || fit.result == null) return
    val visual = fitVisual(fit.result)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = visual.background,
        modifier = modifier.semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = visual.icon,
                contentDescription = null,
                tint = visual.color,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Apto para mí: ${fit.label ?: fitFallbackLabel(fit.result)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = visual.color
            )
        }
    }
}

/**
 * Tarjeta "Apto para mi" en la ficha: resultado personalizado con motivo,
 * distinto del semaforo general. Si no hay perfil o consentimiento, invita a
 * completarlo sin bloquear el resto de la ficha.
 */
@Composable
fun FitCard(
    fit: FitDto,
    onOpenProfile: () -> Unit,
    onOpenPriorities: () -> Unit,
    onContribute: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors

    if (!fit.available) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            tonalElevation = 2.dp,
            modifier = modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Apto para mí",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = if (fit.reason == "no_consent") {
                        "Si lo deseas, activa tu perfil de necesidades (opcional) para ver si este sitio encaja contigo."
                    } else {
                        "Elige tus necesidades en tu perfil para ver si este sitio encaja contigo."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                TextButton(
                    onClick = onOpenProfile,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = "Ir a mi perfil de accesibilidad",
                        color = colors.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        return
    }

    if (fit.result == null) return

    val visual = fitVisual(fit.result)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = visual.background,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Apto para mí",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary,
                modifier = Modifier.semantics { heading() }
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    liveRegion = LiveRegionMode.Polite
                }
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    tint = visual.color,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = fit.label ?: fitFallbackLabel(fit.result),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = visual.color
                )
            }

            if (fit.failed.isNotEmpty()) {
                FitItemList(title = "Lo que falla", items = fit.failed, showLevel = true)
            }
            if (fit.reservations.isNotEmpty()) {
                FitItemList(title = "Con reservas", items = fit.reservations, showLevel = true)
            }
            if (fit.met.isNotEmpty()) {
                FitItemList(title = "Lo que se cumple", items = fit.met, showLevel = false)
            }
            if (fit.unconfirmed.isNotEmpty()) {
                FitItemList(title = "Sin confirmar", items = fit.unconfirmed, showLevel = true)
                TextButton(
                    onClick = onContribute,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = "Aportar lo que sepas de este sitio",
                        color = colors.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            val metaParts = buildList {
                fit.disclaimer?.takeIf { it.isNotBlank() }?.let { add(it) }
                if (fit.confirmations > 0) {
                    add(
                        "${fit.confirmations} " +
                            if (fit.confirmations == 1) "persona lo confirma" else "personas lo confirman"
                    )
                }
                fit.lastDataAt?.let { add("dato más reciente: ${it.take(10)}") }
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary
                )
            }

            TextButton(
                onClick = onOpenPriorities,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(
                    text = "Cambiar qué es imprescindible para mí",
                    color = colors.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun FitItemList(
    title: String,
    items: List<FitItemDto>,
    showLevel: Boolean
) {
    val colors = AccessPathTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary
        )
        items.forEach { item ->
            val level = if (showLevel && item.level.isNotBlank()) " (${levelText(item.level)})" else ""
            Text(
                text = "• ${item.prompt}$level",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}
