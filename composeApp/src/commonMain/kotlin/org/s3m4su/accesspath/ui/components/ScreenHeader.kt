package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

// Piezas comunes de todas las pantallas: cabecera suave, titulos de seccion,
// enlaces, botones y tarjeta de grupo.

private val ButtonShape = RoundedCornerShape(10.dp)
private val ButtonPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)

/** Fila fija de iconos (volver o menu, y acciones a la derecha). */
@Composable
fun HeaderBar(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backDescription: String = "Volver",
    onMenu: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.header)
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = backDescription,
                    tint = colors.iconTint
                )
            }
        }
        if (onMenu != null) {
            IconButton(onClick = onMenu, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Filled.Menu,
                    contentDescription = "Abrir menú",
                    tint = colors.iconTint
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        actions()
    }
}

/** Titulo de pantalla sobre fondo de cabecera. Va dentro del scroll. */
@Composable
fun HeaderTitle(
    title: String,
    modifier: Modifier = Modifier,
    supporting: @Composable ColumnScope.() -> Unit = {}
) {
    val colors = AccessPathTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.header)
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() }
        )
        supporting()
    }
}

/** [HeaderBar] y [HeaderTitle] juntos, para pantallas con cabecera fija. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backDescription: String = "Volver",
    onMenu: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    supporting: @Composable ColumnScope.() -> Unit = {}
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HeaderBar(
            onBack = onBack,
            backDescription = backDescription,
            onMenu = onMenu,
            actions = actions
        )
        HeaderTitle(title = title, supporting = supporting)
    }
}

/** Fondo suave del estado. El estado va siempre tambien en texto. */
@Composable
fun AccessibilityState.softBgColor(): Color {
    val colors = AccessPathTheme.colors
    return when (this) {
        AccessibilityState.GREEN -> colors.stateGreenBg
        AccessibilityState.YELLOW -> colors.stateYellowBg
        AccessibilityState.RED -> colors.stateRedBg
        AccessibilityState.NO_DATA -> colors.stateGreyBg
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        color = AccessPathTheme.colors.textPrimary,
        modifier = modifier.semantics { heading() }
    )
}

/** Accion en forma de enlace subrayado, con zona tactil de 48 dp. */
@Composable
fun LinkText(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = AccessPathTheme.colors.primary
) {
    Box(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = color,
            textDecoration = TextDecoration.Underline
        )
    }
}

/** Accion principal de la pantalla: el unico boton en morado solido. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val colors = AccessPathTheme.colors
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        enabled = enabled,
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary
        ),
        contentPadding = ButtonPadding
    ) {
        ButtonLabel(text = text, icon = icon)
    }
}

/** Accion secundaria: superficie con borde y texto en tinta. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val colors = AccessPathTheme.colors
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 50.dp),
        enabled = enabled,
        shape = ButtonShape,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colors.surface,
            contentColor = colors.textPrimary
        ),
        border = BorderStroke(1.dp, if (enabled) colors.lineStrong else colors.line),
        contentPadding = ButtonPadding
    ) {
        ButtonLabel(text = text, icon = icon)
    }
}

@Composable
private fun ButtonLabel(text: String, icon: ImageVector?) {
    if (icon != null) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center
    )
}

/** Tarjeta que agrupa filas. Las filas se separan con un HorizontalDivider. */
@Composable
fun GroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AccessPathTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        contentColor = colors.textPrimary,
        border = BorderStroke(1.dp, colors.line)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}
