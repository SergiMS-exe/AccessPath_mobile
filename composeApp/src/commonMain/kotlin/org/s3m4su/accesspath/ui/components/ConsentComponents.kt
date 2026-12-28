package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.map.openWebPath
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Casilla con texto que ocupa toda la fila como objetivo tactil (minimo 48 dp)
 * y se anuncia como casilla de verificacion. Nunca viene premarcada: el estado
 * lo decide quien la usa.
 */
@Composable
fun LabeledCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // El gesto lo gestiona la fila entera; la casilla no es un objetivo aparte.
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

/** Enlace a una pagina legal de la web, con objetivo tactil de al menos 48 dp. */
@Composable
fun LegalLink(text: String, path: String, modifier: Modifier = Modifier) {
    TextButton(
        onClick = { openWebPath(path) },
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = AccessPathTheme.colors.primary)
    }
}
