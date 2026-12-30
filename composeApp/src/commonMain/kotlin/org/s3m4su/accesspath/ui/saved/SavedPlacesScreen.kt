package org.s3m4su.accesspath.ui.saved

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.ui.components.AppDrawer
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.components.PlaceList
import org.s3m4su.accesspath.ui.components.ScreenHeader
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Pantalla de sitios guardados del usuario.
 *
 * Usa el mismo listado reutilizable [PlaceList] que el resto de listados de
 * sitios y conserva el menu lateral para navegar a otras vistas del drawer.
 * Al tocar una fila se avisa con [onPlaceSelected] para que quien la llama
 * abra el detalle del lugar; el marcador de la fila quita el sitio de los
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
        Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
            ScreenHeader(title = "Sitios guardados", onMenu = openDrawer)

            PlaceList(
                places = state.places,
                onPlaceClick = onPlaceSelected,
                modifier = Modifier.weight(1f),
                loading = state.loading,
                error = state.error,
                onRetry = { viewModel.load() },
                emptyIcon = Icons.Outlined.BookmarkBorder,
                emptyTitle = "Todavía no has guardado ningún sitio",
                emptyMessage = "Guarda desde el mapa los sitios que te interesan.",
                fitForPlace = { place -> state.fitByPlaceId[place.id.toLongOrNull()] },
                showAddress = false,
                trailing = { place ->
                    IconButton(
                        onClick = { viewModel.unsave(place) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bookmark,
                            contentDescription = "Quitar ${place.name} de guardados",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            )
        }
    }
}
