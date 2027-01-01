package org.s3m4su.accesspath.navigation

import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.location.Location
import org.s3m4su.accesspath.map.MapBounds
import org.s3m4su.accesspath.ui.landing.PlaceFilter
import org.s3m4su.accesspath.ui.place.ContributeEntry

/** Pantallas registradas en el stack de navegacion. */
sealed interface AppScreen {
    data object Auth : AppScreen
    data object Landing : AppScreen
    data object Home : AppScreen
    data class Detail(val place: Place) : AppScreen
    data class Contribute(
        val place: Place,
        val entry: ContributeEntry = ContributeEntry.Rating
    ) : AppScreen
    data object Profile : AppScreen
    data object Priorities : AppScreen
    data object Settings : AppScreen
    data object SavedPlaces : AppScreen
    data object MyReviews : AppScreen
    data class NearbyPlaces(
        val center: Location,
        val bounds: MapBounds? = null,
        val filter: PlaceFilter = PlaceFilter()
    ) : AppScreen
}

/** Pantallas que entran deslizando de abajo arriba (modal sobre la anterior). */
val AppScreen.isModal: Boolean
    get() = when (this) {
        is AppScreen.Detail,
        is AppScreen.Contribute,
        is AppScreen.Profile,
        is AppScreen.Priorities,
        is AppScreen.Settings,
        is AppScreen.SavedPlaces,
        is AppScreen.Home,
        is AppScreen.MyReviews -> true

        is AppScreen.Auth,
        is AppScreen.Landing,
        is AppScreen.NearbyPlaces -> false
    }
