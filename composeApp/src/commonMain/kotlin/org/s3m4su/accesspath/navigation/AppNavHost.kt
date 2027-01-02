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
import org.s3m4su.accesspath.map.MapBounds
import org.s3m4su.accesspath.ui.LandingScreen
import org.s3m4su.accesspath.ui.auth.AuthScreen
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.home.HomeScreen
import org.s3m4su.accesspath.ui.landing.PlaceFilter
import org.s3m4su.accesspath.ui.nearby.NearbyPlacesScreen
import org.s3m4su.accesspath.ui.place.ContributeEntry
import org.s3m4su.accesspath.ui.place.ContributeScreen
import org.s3m4su.accesspath.ui.place.PlaceDetailScreen
import org.s3m4su.accesspath.ui.profile.PrioritiesScreen
import org.s3m4su.accesspath.ui.profile.ProfileScreen
import org.s3m4su.accesspath.ui.reviews.MyReviewsScreen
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
    // La lista se abre sola una vez; despues "Ver mapa" vuelve al mapa de verdad.
    var listAutoOpened by remember { mutableStateOf(false) }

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
                onOpenNearbyPlaces = { center, bounds, filter ->
                    nav.push(AppScreen.NearbyPlaces(center = center, bounds = bounds, filter = filter))
                },
                onDrawerItemSelected = nav::onDrawerItemSelected,
                onMapCenterChange = { nav.mapCenter = it },
                onOpenPlacesAroundMe = { location, filter ->
                    listAutoOpened = true
                    nav.push(AppScreen.NearbyPlaces(center = location, filter = filter))
                },
                autoOpenList = !listAutoOpened
            )

            AppScreen.Home -> HomeDestination(
                onDrawerItemSelected = nav::onDrawerItemSelected,
                onOpenProfile = { nav.push(AppScreen.Profile) },
                onOpenPriorities = { nav.push(AppScreen.Priorities) },
                onPlaceSelected = openPlaceDetails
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
                onBack = nav::pop,
                onOpenPriorities = { nav.push(AppScreen.Priorities) }
            )

            AppScreen.Priorities -> PrioritiesDestination(
                onBack = nav::pop,
                onOpenProfile = { nav.push(AppScreen.Profile) }
            )

            AppScreen.Settings -> SettingsDestination(
                onDrawerItemSelected = nav::onDrawerItemSelected,
                onOpenProfile = { nav.push(AppScreen.Profile) },
                onOpenPriorities = { nav.push(AppScreen.Priorities) }
            )

            AppScreen.MyReviews -> MyReviewsDestination(
                onDrawerItemSelected = nav::onDrawerItemSelected,
                onPlaceSelected = openPlaceDetails,
                onEditReview = { place -> nav.push(AppScreen.Contribute(place)) }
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
    onOpenNearbyPlaces: (Location, MapBounds?, PlaceFilter) -> Unit,
    onDrawerItemSelected: (DrawerMenuItem) -> Unit,
    onMapCenterChange: (Location) -> Unit,
    onOpenPlacesAroundMe: (Location, PlaceFilter) -> Unit,
    autoOpenList: Boolean
) {
    LandingScreen(
        onRequestPermission = onRequestPermission,
        selectedPlace = selectedPlace,
        onSelectedPlaceChange = onSelectedPlaceChange,
        onPlaceDetails = onPlaceDetails,
        onOpenNearbyPlaces = onOpenNearbyPlaces,
        onDrawerItemSelected = onDrawerItemSelected,
        onMapCenterChange = onMapCenterChange,
        onOpenPlacesAroundMe = onOpenPlacesAroundMe,
        autoOpenList = autoOpenList
    )
}

@Composable
private fun HomeDestination(
    onDrawerItemSelected: (DrawerMenuItem) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenPriorities: () -> Unit,
    onPlaceSelected: (Place) -> Unit
) {
    HomeScreen(
        onDrawerItemSelected = onDrawerItemSelected,
        onOpenProfile = onOpenProfile,
        onOpenPriorities = onOpenPriorities,
        onPlaceSelected = onPlaceSelected
    )
}

@Composable
private fun MyReviewsDestination(
    onDrawerItemSelected: (DrawerMenuItem) -> Unit,
    onPlaceSelected: (Place) -> Unit,
    onEditReview: (Place) -> Unit
) {
    MyReviewsScreen(
        onDrawerItemSelected = onDrawerItemSelected,
        onPlaceSelected = onPlaceSelected,
        onEditReview = onEditReview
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
    onBack: () -> Unit,
    onOpenPriorities: () -> Unit
) {
    ProfileScreen(
        onBack = onBack,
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
    onOpenProfile: () -> Unit,
    onOpenPriorities: () -> Unit
) {
    SettingsScreen(
        onDrawerItemSelected = onDrawerItemSelected,
        onOpenProfile = onOpenProfile,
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
        bounds = screen.bounds,
        initialFilter = screen.filter,
        onBack = onBack,
        onPlaceSelected = onPlaceSelected,
        onDrawerItemSelected = onDrawerItemSelected
    )
}
