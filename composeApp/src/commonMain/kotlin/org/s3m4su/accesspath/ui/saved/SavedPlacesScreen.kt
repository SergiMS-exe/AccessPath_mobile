package org.s3m4su.accesspath.ui.saved

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.ui.components.AppDrawer
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.components.PlaceList
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Pantalla de sitios guardados (favoritos) del usuario.
 *
 * Usa el mismo listado reutilizable [PlaceList] que el resto de listados de
 * sitios y conserva el menu lateral para navegar a otras vistas del drawer.
 * Al tocar una fila se avisa con [onPlaceSelected] para que quien la llama
 * abra el detalle del lugar; el corazon de la fila quita el sitio de los
 * guardados.
 */
@Composable
fun SavedPlacesScreen(
    onPlaceSelected: (Place) -> Unit,
    modifier: Modifier = Modifier,
    onDrawerItemSelected: (DrawerMenuItem) -> Unit = {}
) {
    val colors = AccessPathTheme.colors
    val viewModel: SavedPlacesViewModel = viewModel(key = "saved-places") { SavedPlacesViewModel() }
    val state by viewModel.state.collectAsState()

    AppDrawer(
        selectedItem = DrawerMenuItem.SAVED_PLACES,
        onItemSelected = onDrawerItemSelected,
        modifier = modifier
    ) { openDrawer ->
        Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                // Cabecera con menu lateral para saltar a otro destino del drawer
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
                            contentDescription = "Abrir menu",
                            tint = colors.iconTint
                        )
                    }
                    Text(
                        text = "Sitios guardados",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )
                }

                PlaceList(
                    places = state.places,
                    onPlaceClick = onPlaceSelected,
                    modifier = Modifier.weight(1f),
                    loading = state.loading,
                    error = state.error,
                    onRetry = { viewModel.load() },
                    emptyIcon = Icons.Outlined.BookmarkBorder,
                    emptyTitle = "Todavía no has guardado ningún sitio",
                    emptyMessage = "Guarda desde el mapa los sitios que te interesan para volver a ellos cuando quieras.",
                    fitForPlace = { place -> state.fitByPlaceId[place.id.toLongOrNull()] },
                    showAddress = false,
                    trailing = { place ->
                        IconButton(
                            onClick = { viewModel.unsave(place) },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = "Quitar ${place.name} de guardados",
                                tint = colors.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                )
            }
        }
    }
}
