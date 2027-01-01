package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.data.PlaceCategory
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.ui.landing.PlaceFilter
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

// =============================================================================
// PREVIEWS DE COMPONENTES — piezas reutilizables que se repiten por la app.
// =============================================================================

// --- SearchBar ---------------------------------------------------------------

@Preview(showBackground = true, name = "SearchBar — vacia (Light)")
@Composable
fun SearchBarEmptyLightPreview() {
    AccessPathTheme(darkTheme = false) {
        SearchBar(
            query = "",
            onQueryChange = {},
            onMenuClick = {},
            filter = PlaceFilter(),
            onCategoriesChange = {},
            onStatesChange = {},
            onClearFilters = {},
            places = previewPlaces,
            onPlaceSelected = {},
            onPlaceAdded = {}
        )
    }
}

@Preview(showBackground = true, name = "SearchBar — vacia (Dark)", backgroundColor = 0xFF121212)
@Composable
fun SearchBarEmptyDarkPreview() {
    AccessPathTheme(darkTheme = true) {
        SearchBar(
            query = "",
            onQueryChange = {},
            onMenuClick = {},
            filter = PlaceFilter(),
            onCategoriesChange = {},
            onStatesChange = {},
            onClearFilters = {},
            places = previewPlaces,
            onPlaceSelected = {},
            onPlaceAdded = {}
        )
    }
}

@Preview(showBackground = true, name = "SearchBar — con filtros activos (Light)")
@Composable
fun SearchBarWithFiltersLightPreview() {
    AccessPathTheme(darkTheme = false) {
        SearchBar(
            query = "Museo",
            onQueryChange = {},
            onMenuClick = {},
            filter = PlaceFilter(
                query = "Museo",
                categories = setOf(PlaceCategory.MUSEUM, PlaceCategory.LIBRARY),
                states = setOf(AccessibilityState.GREEN)
            ),
            onCategoriesChange = {},
            onStatesChange = {},
            onClearFilters = {},
            places = previewPlaces,
            onPlaceSelected = {},
            onPlaceAdded = {}
        )
    }
}

// --- PlaceBottomSheet --------------------------------------------------------

@Preview(showBackground = true, name = "BottomSheet — accesible (Light)")
@Composable
fun PlaceBottomSheetGreenLightPreview() {
    AccessPathTheme(darkTheme = false) {
        PlaceBottomSheet(
            place = previewPlaceMuseum,
            onDismiss = {},
            onDetailsClick = {},
            onNavigateClick = {}
        )
    }
}

@Preview(showBackground = true, name = "BottomSheet — accesible (Dark)", backgroundColor = 0xFF121212)
@Composable
fun PlaceBottomSheetGreenDarkPreview() {
    AccessPathTheme(darkTheme = true) {
        PlaceBottomSheet(
            place = previewPlaceLibrary,
            onDismiss = {},
            onDetailsClick = {},
            onNavigateClick = {}
        )
    }
}

@Preview(showBackground = true, name = "BottomSheet — no accesible")
@Composable
fun PlaceBottomSheetRedPreview() {
    AccessPathTheme(darkTheme = false) {
        PlaceBottomSheet(
            place = previewPlaceDifficult,
            onDismiss = {},
            onDetailsClick = {},
            onNavigateClick = {}
        )
    }
}

@Preview(showBackground = true, name = "BottomSheet — sin datos de accesibilidad")
@Composable
fun PlaceBottomSheetNoDataPreview() {
    AccessPathTheme(darkTheme = false) {
        PlaceBottomSheet(
            place = previewPlaceNoData,
            onDismiss = {},
            onDetailsClick = {},
            onNavigateClick = {}
        )
    }
}

// --- DrawerMenu --------------------------------------------------------------

@Preview(showBackground = true, name = "Drawer — Mapa seleccionado (Light)")
@Composable
fun DrawerMenuMapLightPreview() {
    AccessPathTheme(darkTheme = false) {
        DrawerMenu(
            userProfile = previewUser,
            selectedItem = DrawerMenuItem.EXPLORE,
            onItemSelected = {},
            onLogout = {}
        )
    }
}

@Preview(showBackground = true, name = "Drawer — Guardados seleccionado (Dark)", backgroundColor = 0xFF121212)
@Composable
fun DrawerMenuSavedDarkPreview() {
    AccessPathTheme(darkTheme = true) {
        DrawerMenu(
            userProfile = previewUser,
            selectedItem = DrawerMenuItem.SAVED_PLACES,
            onItemSelected = {},
            onLogout = {}
        )
    }
}

@Preview(showBackground = true, name = "Drawer — sin nombre, con boton de cerrar")
@Composable
fun DrawerMenuNoNamePreview() {
    AccessPathTheme(darkTheme = false) {
        DrawerMenu(
            userProfile = UserProfile(name = ""),
            selectedItem = DrawerMenuItem.MY_REVIEWS,
            onItemSelected = {},
            onLogout = {},
            onClose = {}
        )
    }
}

// --- Cabecera y logo ----------------------------------------------------------

@Preview(showBackground = true, name = "Cabecera (Light)")
@Composable
fun ScreenHeaderLightPreview() {
    AccessPathTheme(darkTheme = false) {
        ScreenHeader(title = "Mis valoraciones", onMenu = {})
    }
}

@Preview(showBackground = true, name = "Cabecera (Dark)", backgroundColor = 0xFF121212)
@Composable
fun ScreenHeaderDarkPreview() {
    AccessPathTheme(darkTheme = true) {
        ScreenHeader(title = "Mis valoraciones", onBack = {})
    }
}

@Preview(showBackground = true, name = "Logo — con y sin linea del camino")
@Composable
fun AppLogoPreview() {
    AccessPathTheme(darkTheme = false) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AppLogo(size = 40.dp)
            AppLogo(size = 96.dp)
        }
    }
}

// --- PhotoGallery ------------------------------------------------------------

@Preview(showBackground = true, name = "PhotoGallery — con fotos (Light)")
@Composable
fun PhotoGalleryLightPreview() {
    AccessPathTheme(darkTheme = false) {
        Column(modifier = Modifier.padding(16.dp)) {
            PhotoGallery(photos = previewPhotos, onPhotoClick = {})
        }
    }
}

@Preview(showBackground = true, name = "PhotoGallery — con fotos (Dark)", backgroundColor = 0xFF121212)
@Composable
fun PhotoGalleryDarkPreview() {
    AccessPathTheme(darkTheme = true) {
        Column(modifier = Modifier.padding(16.dp)) {
            PhotoGallery(photos = previewPhotos, onPhotoClick = {})
        }
    }
}

@Preview(showBackground = true, name = "PhotoGallery — sin fotos")
@Composable
fun PhotoGalleryEmptyPreview() {
    AccessPathTheme(darkTheme = false) {
        Column(modifier = Modifier.padding(16.dp)) {
            PhotoGallery(photos = emptyList(), onPhotoClick = {})
        }
    }
}

// --- MapControlButtons -------------------------------------------------------

@Preview(showBackground = true, name = "Botones de control del mapa (Light)")
@Composable
fun MapControlButtonsLightPreview() {
    AccessPathTheme(darkTheme = false) {
        MapControlButtons(
            onMyLocationClick = {},
            onZoomInClick = {},
            onZoomOutClick = {}
        )
    }
}

@Preview(showBackground = true, name = "Botones de control del mapa (Dark)", backgroundColor = 0xFF121212)
@Composable
fun MapControlButtonsDarkPreview() {
    AccessPathTheme(darkTheme = true) {
        MapControlButtons(
            onMyLocationClick = {},
            onZoomInClick = {},
            onZoomOutClick = {}
        )
    }
}
