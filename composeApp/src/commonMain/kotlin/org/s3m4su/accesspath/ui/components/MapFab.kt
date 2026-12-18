package org.s3m4su.accesspath.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Boton flotante para el mapa (56dp, el mismo tamano que el resto de controles
 * del mapa). Los colores salen de [AccessPathTheme.colors], asi que respeta el
 * modo oscuro; el contenido usa onPrimary del esquema de Material para tener
 * contraste suficiente en claro y en oscuro.
 *
 * El [modifier] permite colocarlo (por ejemplo, alineado al centro inferior
 * del mapa). El llamante decide cuando mostrarlo u ocultarlo.
 */
@Composable
fun MapFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Ver lista de sitios cercanos"
) {
    val colors = AccessPathTheme.colors

    FloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = colors.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(
            defaultElevation = 4.dp,
            pressedElevation = 8.dp
        )
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.List,
            contentDescription = contentDescription
        )
    }
}
