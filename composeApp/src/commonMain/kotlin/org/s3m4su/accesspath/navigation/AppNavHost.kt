package org.s3m4su.accesspath.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.location.Location
import org.s3m4su.accesspath.ui.LandingScreen
import org.s3m4su.accesspath.ui.auth.AuthScreen
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.nearby.NearbyPlacesScreen
import org.s3m4su.accesspath.ui.place.ContributeEntry
import org.s3m4su.accesspath.ui.place.ContributeScreen
import org.s3m4su.accesspath.ui.place.PlaceDetailScreen
import org.s3m4su.accesspath.ui.profile.PrioritiesScreen
import org.s3m4su.accesspath.ui.profile.ProfileScreen
import org.s3m4su.accesspath.ui.saved.SavedPlacesScreen
import org.s3m4su.accesspath.ui.settings.SettingsScreen

/**
 * Renderiza la pantalla activa del stack con su transicion. Cada destino se
 * encapsula en su propio composable para mantener el mapeo de navegacion
 * declarativo y pequeno.
 */
@Composable
fun AppNavHost(
    nav: AppNavigationState,
    onRequestPermission: (suspend () -> Boolean)? = null,
    modifier: Modifier = Modifier
) {
    // Estado que debe sobrevivir el viaje Detail -> Landing (back).
    var selectedPlace by remember { mutableStateOf<Place?>(null) }

    val openPlaceDetails: (Place) -> Unit = { place ->
        selectedPlace = place
        nav.push(AppScreen.Detail(place))
    }

    AnimatedContent(
        targetState = nav.current,
        modifier = modifier,
        transitionSpec = { appNavigationTransition() },
        label = "nav"
    ) { screen ->
        when (screen) {
            AppScreen.Auth -> AuthDestination(onAuthenticated = nav::onAuthenticated)

            AppScreen.Landing -> LandingDestination(
                onRequestPermission = onRequestPermission,
                selectedPlace = selectedPlace,
                onSelectedPlaceChange = { selectedPlace = it },
                onPlaceDetails = openPlaceDetails,
                onOpenProfile = { nav.push(AppScreen.Profile) },
                onOpenSettings = { nav.onDrawerItemSelected(DrawerMenuItem.SETTINGS) },
                onOpenSavedPlaces = { nav.onDrawerItemSelected(DrawerMenuItem.SAVED_PLACES) },
                onOpenNearbyPlaces = { center -> nav.push(AppScreen.NearbyPlaces(center)) }
            )

            is AppScreen.Detail -> DetailDestination(
                screen = screen,
                onBack = nav::pop,
                onContribute = { place, entry -> nav.push(AppScreen.Contribute(place, entry)) },
                onPlaceUpdated = { selectedPlace = it },
                onOpenProfile = { nav.push(AppScreen.Profile) },
                onOpenPriorities = { nav.push(AppScreen.Priorities) }
            )

            is AppScreen.Contribute -> ContributeDestination(
                screen = screen,
                onClose = nav::pop
            )

            AppScreen.Profile -> ProfileDestination(
                onDrawerItemSelected = nav::onDrawerItemSelected,
                onOpenPriorities = { nav.push(AppScreen.Priorities) }
            )

            AppScreen.Priorities -> PrioritiesDestination(
                onBack = nav::pop,
                onOpenProfile = { nav.push(AppScreen.Profile) }
            )

            AppScreen.Settings -> SettingsDestination(
                onDrawerItemSelected = nav::onDrawerItemSelected,
                onOpenPriorities = { nav.push(AppScreen.Priorities) }
            )

            AppScreen.SavedPlaces -> SavedPlacesDestination(
                onPlaceSelected = openPlaceDetails,
                onDrawerItemSelected = nav::onDrawerItemSelected
            )

            is AppScreen.NearbyPlaces -> NearbyPlacesDestination(
                screen = screen,
                onBack = nav::pop,
                onPlaceSelected = openPlaceDetails,
                onDrawerItemSelected = nav::onDrawerItemSelected
            )
        }
    }
}

/** Avanzar a una modal: entra deslizando hacia arriba. Retroceder: fade/salida. */
private fun AnimatedContentTransitionScope<AppScreen>.appNavigationTransition(): ContentTransform =
    if (targetState.isModal) {
        (slideInVertically { it } + fadeIn()) togetherWith fadeOut()
    } else {
        fadeIn() togetherWith (slideOutVertically { it } + fadeOut())
    }

@Composable
private fun AuthDestination(onAuthenticated: () -> Unit) {
    AuthScreen(onAuthenticated = onAuthenticated)
}

@Composable
private fun LandingDestination(
    onRequestPermission: (suspend () -> Boolean)?,
    selectedPlace: Place?,
    onSelectedPlaceChange: (Place?) -> Unit,
    onPlaceDetails: (Place) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSavedPlaces: () -> Unit,
    onOpenNearbyPlaces: (Location) -> Unit
) {
    LandingScreen(
        onRequestPermission = onRequestPermission,
        selectedPlace = selectedPlace,
        onSelectedPlaceChange = onSelectedPlaceChange,
        onPlaceDetails = onPlaceDetails,
        onOpenProfile = onOpenProfile,
        onOpenSettings = onOpenSettings,
        onOpenSavedPlaces = onOpenSavedPlaces,
        onOpenNearbyPlaces = onOpenNearbyPlaces
    )
}

@Composable
private fun DetailDestination(
    screen: AppScreen.Detail,
    onBack: () -> Unit,
    onContribute: (Place, ContributeEntry) -> Unit,
    onPlaceUpdated: (Place) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenPriorities: () -> Unit
) {
    PlaceDetailScreen(
        place = screen.place,
        onBack = onBack,
        onContribute = onContribute,
        onPlaceUpdated = onPlaceUpdated,
        onOpenProfile = onOpenProfile,
        onOpenPriorities = onOpenPriorities
    )
}

@Composable
private fun ContributeDestination(
    screen: AppScreen.Contribute,
    onClose: () -> Unit
) {
    ContributeScreen(
        place = screen.place,
        initialEntry = screen.entry,
        onClose = onClose
    )
}

@Composable
private fun ProfileDestination(
    onDrawerItemSelected: (DrawerMenuItem) -> Unit,
    onOpenPriorities: () -> Unit
) {
    ProfileScreen(
        onDrawerItemSelected = onDrawerItemSelected,
        onOpenPriorities = onOpenPriorities
    )
}

@Composable
private fun PrioritiesDestination(
    onBack: () -> Unit,
    onOpenProfile: () -> Unit
) {
    PrioritiesScreen(
        onBack = onBack,
        onOpenProfile = onOpenProfile
    )
}

@Composable
private fun SettingsDestination(
    onDrawerItemSelected: (DrawerMenuItem) -> Unit,
    onOpenPriorities: () -> Unit
) {
    SettingsScreen(
        onDrawerItemSelected = onDrawerItemSelected,
        onOpenPriorities = onOpenPriorities
    )
}

@Composable
private fun SavedPlacesDestination(
    onPlaceSelected: (Place) -> Unit,
    onDrawerItemSelected: (DrawerMenuItem) -> Unit
) {
    SavedPlacesScreen(
        onPlaceSelected = onPlaceSelected,
        onDrawerItemSelected = onDrawerItemSelected
    )
}

@Composable
private fun NearbyPlacesDestination(
    screen: AppScreen.NearbyPlaces,
    onBack: () -> Unit,
    onPlaceSelected: (Place) -> Unit,
    onDrawerItemSelected: (DrawerMenuItem) -> Unit
) {
    NearbyPlacesScreen(
        center = screen.center,
        onBack = onBack,
        onPlaceSelected = onPlaceSelected,
        onDrawerItemSelected = onDrawerItemSelected
    )
}
