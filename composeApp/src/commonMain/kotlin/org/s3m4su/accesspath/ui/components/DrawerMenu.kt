package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.BuildKonfig
import org.s3m4su.accesspath.map.openWebUrl
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

data class UserProfile(val name: String)

/** Destinos del menu lateral, en el orden en que se muestran. */
enum class DrawerMenuItem {
    EXPLORE,
    SAVED_PLACES,
    MY_REVIEWS,
    SETTINGS
}

private val DrawerMenuItem.label: String
    get() = when (this) {
        DrawerMenuItem.EXPLORE -> "Explorar"
        DrawerMenuItem.SAVED_PLACES -> "Sitios guardados"
        DrawerMenuItem.MY_REVIEWS -> "Mis valoraciones"
        DrawerMenuItem.SETTINGS -> "Configuración"
    }

private val DrawerMenuItem.icon: ImageVector
    get() = when (this) {
        DrawerMenuItem.EXPLORE -> Icons.Outlined.Explore
        DrawerMenuItem.SAVED_PLACES -> Icons.Outlined.BookmarkBorder
        DrawerMenuItem.MY_REVIEWS -> Icons.Outlined.RateReview
        DrawerMenuItem.SETTINGS -> Icons.Outlined.Settings
    }

/**
 * Menu lateral: logo, destinos y, abajo, la persona con "Cerrar sesión". El
 * destino activo se distingue por fondo, peso y color, y se anuncia como
 * seleccionado. Con [onClose] se muestra tambien el boton de cerrar el menu.
 */
@Composable
fun DrawerMenu(
    userProfile: UserProfile,
    selectedItem: DrawerMenuItem,
    onItemSelected: (DrawerMenuItem) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null
) {
    val colors = AccessPathTheme.colors

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(312.dp)
            .background(colors.header)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppLogo(size = 46.dp)
            Text(
                text = "AccessPath",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            if (onClose != null) {
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Cerrar menú",
                        tint = colors.iconTint
                    )
                }
            }
        }

        // Con letra grande o en horizontal los destinos se desplazan y el pie
        // sigue a la vista.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp)
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DrawerMenuItem.entries.forEach { item ->
                DrawerMenuItemRow(
                    icon = item.icon,
                    label = item.label,
                    selected = item == selectedItem,
                    onClick = { onItemSelected(item) }
                )
            }
        }

        if (BuildKonfig.BUY_ME_A_COFFEE_URL.isNotBlank()) {
            DrawerActionRow(
                icon = Icons.Outlined.LocalCafe,
                label = "Apóyame",
                onClick = { openWebUrl(BuildKonfig.BUY_ME_A_COFFEE_URL) },
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = colors.iconTint,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                if (userProfile.name.isNotBlank()) {
                    Text(
                        text = userProfile.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LinkText(
                    text = "Cerrar sesión",
                    onClick = onLogout,
                    color = colors.textSecondary
                )
            }
        }
    }
}

/** Accion con la misma apariencia que un destino, pero fuera del grupo seleccionable. */
@Composable
private fun DrawerActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.iconTint,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary
        )
    }
}

@Composable
private fun DrawerMenuItemRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = AccessPathTheme.colors
    val contentColor = if (selected) colors.primary else colors.textPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.surface else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor
        )
    }
}
