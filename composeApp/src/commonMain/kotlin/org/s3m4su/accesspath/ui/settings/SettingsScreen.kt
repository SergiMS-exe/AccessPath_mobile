package org.s3m4su.accesspath.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.ui.components.AppDrawer
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.components.GroupCard
import org.s3m4su.accesspath.ui.components.ScreenHeader
import org.s3m4su.accesspath.ui.components.SectionTitle
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Pantalla de configuracion: cuenta, accesibilidad (perfil, prioridades y modo
 * oscuro), datos personales y textos legales. El perfil y las prioridades
 * tienen su propia pantalla; aqui solo estan las filas que llevan a ellas.
 */
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onDrawerItemSelected: (DrawerMenuItem) -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenPriorities: () -> Unit = {}
) {
    val colors = AccessPathTheme.colors

    AppDrawer(
        selectedItem = DrawerMenuItem.SETTINGS,
        onItemSelected = onDrawerItemSelected,
        modifier = modifier
    ) { openDrawer ->
        Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
            ScreenHeader(title = "Configuración", onMenu = openDrawer)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                AccountSettingsSection {
                    AccessibilitySettings(
                        onOpenProfile = onOpenProfile,
                        onOpenPriorities = onOpenPriorities
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
                LegalSettingsSection()
                Spacer(modifier = Modifier.navigationBarsPadding().height(32.dp))
            }
        }
    }
}

@Composable
private fun AccessibilitySettings(
    onOpenProfile: () -> Unit,
    onOpenPriorities: () -> Unit
) {
    val colors = AccessPathTheme.colors
    val isDarkMode = AccessPathTheme.isDark
    val onDarkModeToggle = AccessPathTheme.toggleDarkMode

    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(text = "Accesibilidad")
        Spacer(modifier = Modifier.height(12.dp))
        GroupCard {
            SettingsRow(title = "Perfil de accesibilidad", onClick = onOpenProfile)
            HorizontalDivider(color = colors.line)
            SettingsRow(title = "Mis prioridades", onClick = onOpenPriorities)
            HorizontalDivider(color = colors.line)
            // La fila entera es el interruptor: un solo objetivo y un solo anuncio.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = isDarkMode,
                        role = Role.Switch,
                        onValueChange = onDarkModeToggle
                    )
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Modo oscuro",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = isDarkMode,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onPrimary,
                        checkedTrackColor = colors.primary,
                        uncheckedThumbColor = colors.lineStrong,
                        uncheckedTrackColor = colors.surface,
                        uncheckedBorderColor = colors.lineStrong
                    )
                )
            }
        }
    }
}

/** Fila de ajustes: titulo, descripcion opcional e icono final decorativo. */
@Composable
internal fun SettingsRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    titleColor: Color = AccessPathTheme.colors.textPrimary,
    icon: ImageVector = Icons.Filled.ChevronRight
) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = titleColor
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textPrimary,
            modifier = Modifier.size(22.dp)
        )
    }
}
