package org.s3m4su.accesspath.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.ui.components.AppDrawer
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.profile.AccessibilityProfileContent
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Pantalla de configuracion: aqui viven las preferencias de la app.
 * Reune el interruptor de modo oscuro/claro y el perfil funcional de
 * accesibilidad, que antes estaban sueltos en el menu lateral. Conserva el
 * drawer para navegar directamente a otras vistas de nivel superior.
 */
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onDrawerItemSelected: (DrawerMenuItem) -> Unit = {},
    onOpenPriorities: (() -> Unit)? = null
) {
    val colors = AccessPathTheme.colors
    val isDarkMode = AccessPathTheme.isDark
    val onDarkModeToggle = AccessPathTheme.toggleDarkMode

    AppDrawer(
        selectedItem = DrawerMenuItem.SETTINGS,
        onItemSelected = onDrawerItemSelected,
        modifier = modifier
    ) { openDrawer ->
        Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Cabecera: menu lateral + titulo.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = openDrawer) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Abrir menú",
                            tint = colors.iconTint
                        )
                    }
                    Text(
                        text = "Configuración",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    // ---------- Apariencia ----------
                    Text(
                        text = "Apariencia",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surface,
                        tonalElevation = 1.dp,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.primary.copy(alpha = 0.10f)
                            ) {
                                Icon(
                                    imageVector = if (isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Modo oscuro",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isDarkMode) "Tema oscuro activado" else "Tema claro activado",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Switch(
                                checked = isDarkMode,
                                onCheckedChange = onDarkModeToggle,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = colors.primary,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = colors.textTertiary
                                ),
                                modifier = Modifier.semantics { contentDescription = "Modo oscuro" }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(color = colors.divider.copy(alpha = 0.25f))
                    Spacer(modifier = Modifier.height(24.dp))

                    // ---------- Mi perfil de accesibilidad ----------
                    Text(
                        text = "Mi perfil de accesibilidad",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    AccessibilityProfileContent(onOpenPriorities = onOpenPriorities)

                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(color = colors.divider.copy(alpha = 0.25f))
                    Spacer(modifier = Modifier.height(24.dp))

                    AccountSettingsSection()

                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(color = colors.divider.copy(alpha = 0.25f))
                    Spacer(modifier = Modifier.height(24.dp))

                    LegalSettingsSection()

                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}
