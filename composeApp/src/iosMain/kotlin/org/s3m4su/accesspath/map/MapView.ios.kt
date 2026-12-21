package org.s3m4su.accesspath.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.MapKit.*
import platform.darwin.NSObject
import platform.UIKit.UIColor
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.AccessibilityState

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun MapViewWithMarkers(
    modifier: Modifier,
    latitude: Double,
    longitude: Double,
    zoom: Float,
    places: List<Place>,
    onPlaceClick: (Place) -> Unit,
    onCameraIdle: ((MapCameraState) -> Unit)?,
    onMapClick: (() -> Unit)?
) {
    val metersPerZoom = remember(zoom) {
        val baseMeters = 1000.0
        baseMeters * (15.0 / zoom)
    }

    // Pins identicos a los marcadores SVG de la web (mismos colores y forma).
    val markerImages = remember {
        AccessibilityState.entries.associateWith { state -> markerPinImage(state) }
    }

    // Estado "vivo" que el delegate lee en cada callback: asi los closures no se
    // quedan con la lista de lugares de la primera composicion.
    val currentPlaces = rememberUpdatedState(places)
    val currentOnPlaceClick = rememberUpdatedState(onPlaceClick)
    val currentOnCameraIdle = rememberUpdatedState(onCameraIdle)

    // El delegate se crea UNA vez y se recuerda: si se creara dentro de factory
    // sin referencia fuerte, el GC de Kotlin/Native podria liberarlo (MKMapView
    // solo guarda una referencia debil a su delegate).
    val mapDelegate = remember {
        object : NSObject(), MKMapViewDelegateProtocol {
            // Cuando el usuario deja de mover el mapa, reporta la region visible.
            override fun mapView(
                mapView: MKMapView,
                regionDidChangeAnimated: Boolean
            ) {
                mapView.region.useContents {
                    val approxZoom = if (span.longitudeDelta > 0.0) {
                        kotlin.math.log2(360.0 / span.longitudeDelta).toFloat()
                    } else {
                        15f
                    }
                    currentOnCameraIdle.value?.invoke(
                        MapCameraState(
                            bounds = MapBounds(
                                minLat = center.latitude - span.latitudeDelta / 2.0,
                                maxLat = center.latitude + span.latitudeDelta / 2.0,
                                minLng = center.longitude - span.longitudeDelta / 2.0,
                                maxLng = center.longitude + span.longitudeDelta / 2.0
                            ),
                            latitude = center.latitude,
                            longitude = center.longitude,
                            zoom = approxZoom
                        )
                    )
                }
            }

            override fun mapView(
                mapView: MKMapView,
                didSelectAnnotation: MKAnnotationProtocol
            ) {
                val annotation = didSelectAnnotation as? MKPointAnnotation
                annotation?.let {
                    currentPlaces.value.find { place ->
                        place.name == annotation.title()
                    }?.let { place ->
                        currentOnPlaceClick.value(place)
                    }
                }
            }

            override fun mapView(
                mapView: MKMapView,
                viewForAnnotation: MKAnnotationProtocol
            ): MKAnnotationView? {
                if (viewForAnnotation is MKUserLocation) {
                    return null
                }
                val annotation = viewForAnnotation as? MKPointAnnotation ?: return null
                val identifier = "PlaceMarker"
                val annotationView = (mapView.dequeueReusableAnnotationViewWithIdentifier(identifier)
                    ?: MKAnnotationView(annotation, identifier)) as MKAnnotationView
                annotationView.annotation = annotation
                annotationView.canShowCallout = true
                val state = currentPlaces.value.find { it.name == annotation.title() }?.overallState
                    ?: AccessibilityState.NO_DATA
                annotationView.image = markerImages[state]
                // El icono mide 27x43: la punta inferior debe caer en la coordenada.
                annotationView.centerOffset = CGPointMake(0.0, -19.5)
                return annotationView
            }
        }
    }

    UIKitView(
        modifier = modifier,
        factory = {
            MKMapView().apply {
                showsUserLocation = true

                val region = MKCoordinateRegionMakeWithDistance(
                    CLLocationCoordinate2DMake(latitude, longitude),
                    metersPerZoom,
                    metersPerZoom
                )
                setRegion(region, animated = false)
                setDelegate(mapDelegate)
            }
        },
        update = { mapView ->
            // Centrar/zoom en cada actualizacion de estado.
            val region = MKCoordinateRegionMakeWithDistance(
                CLLocationCoordinate2DMake(latitude, longitude),
                metersPerZoom,
                metersPerZoom
            )
            mapView.setRegion(region, animated = true)

            // Sincronizar los marcadores con la lista actual (no solo en factory:
            // los lugares llegan async despues de crear el mapa).
            val existing = mapView.annotations.filterIsInstance<MKPointAnnotation>()
            mapView.removeAnnotations(existing)
            places.forEach { place ->
                val annotation = MKPointAnnotation().apply {
                    setCoordinate(CLLocationCoordinate2DMake(place.latitude, place.longitude))
                    setTitle(place.name)
                    setSubtitle(place.address)
                }
                mapView.addAnnotation(annotation)
            }
        }
    )
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun MapView(
    modifier: Modifier,
    latitude: Double,
    longitude: Double,
    zoom: Float
) {
    MapViewWithMarkers(
        modifier = modifier,
        latitude = latitude,
        longitude = longitude,
        zoom = zoom,
        places = emptyList(),
        onPlaceClick = {},
        onCameraIdle = null,
        onMapClick = null
    )
}

/** Dibuja el mismo pin que la web: 27x43, color markerHex, borde y punto blancos. */
@OptIn(ExperimentalForeignApi::class)
private fun markerPinImage(state: AccessibilityState): UIImage {
    val renderer = UIGraphicsImageRenderer(size = CGSizeMake(27.0, 43.0))
    return renderer.imageWithActions {
        val pin = UIBezierPath.bezierPath()
        pin.moveToPoint(CGPointMake(13.5, 1.0))
        pin.addCurveToPoint(
            CGPointMake(1.0, 13.5),
            controlPoint1 = CGPointMake(6.6, 1.0),
            controlPoint2 = CGPointMake(1.0, 6.6)
        )
        pin.addCurveToPoint(
            CGPointMake(13.5, 41.2),
            controlPoint1 = CGPointMake(1.0, 22.9),
            controlPoint2 = CGPointMake(13.5, 41.2)
        )
        pin.addCurveToPoint(
            CGPointMake(26.0, 13.5),
            controlPoint1 = CGPointMake(13.5, 41.2),
            controlPoint2 = CGPointMake(26.0, 22.9)
        )
        pin.addCurveToPoint(
            CGPointMake(13.5, 1.0),
            controlPoint1 = CGPointMake(26.0, 6.6),
            controlPoint2 = CGPointMake(20.4, 1.0)
        )
        pin.closePath()
        markerColor(state).setFill()
        pin.fill()
        UIColor.whiteColor.setStroke()
        pin.lineWidth = 1.5
        pin.stroke()
        val dot = UIBezierPath.bezierPathWithOvalInRect(CGRectMake(8.5, 8.5, 10.0, 10.0))
        UIColor.whiteColor.setFill()
        dot.fill()
    }
}

private fun markerColor(state: AccessibilityState): UIColor = when (state) {
    AccessibilityState.GREEN -> UIColor.colorWithRed(52.0 / 255.0, green = 168.0 / 255.0, blue = 83.0 / 255.0, alpha = 1.0)
    AccessibilityState.YELLOW -> UIColor.colorWithRed(251.0 / 255.0, green = 188.0 / 255.0, blue = 4.0 / 255.0, alpha = 1.0)
    AccessibilityState.RED -> UIColor.colorWithRed(234.0 / 255.0, green = 67.0 / 255.0, blue = 53.0 / 255.0, alpha = 1.0)
    AccessibilityState.NO_DATA -> UIColor.colorWithRed(66.0 / 255.0, green = 133.0 / 255.0, blue = 244.0 / 255.0, alpha = 1.0)
}
