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
import platform.CoreGraphics.kCGLineCapRound
import platform.CoreGraphics.kCGLineJoinRound
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.MapKit.*
import platform.darwin.NSObject
import platform.UIKit.UIBezierPath
import platform.UIKit.UIColor
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIImage
import platform.UIKit.setAccessibilityElementsHidden
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.PlaceCategory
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
    onMapClick: (() -> Unit)?,
    selectedPlaceId: String?,
    hiddenFromScreenReader: Boolean
) {
    val metersPerZoom = remember(zoom) {
        val baseMeters = 1000.0
        baseMeters * (15.0 / zoom)
    }

    // Pins identicos a los marcadores SVG de la web (mismos colores y forma).
    val markerImages = remember { mutableMapOf<Pair<AccessibilityState, PlaceCategory>, UIImage>() }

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
                val place = currentPlaces.value.find { it.name == annotation.title() }
                val state = place?.overallState ?: AccessibilityState.NO_DATA
                val category = place?.category ?: PlaceCategory.OTHER
                annotationView.image = markerImages.getOrPut(state to category) {
                    markerPinImage(state, category)
                }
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
                // Sin iconos de comercios ni monumentos: solo calles y nombres.
                showsPointsOfInterest = false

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
            mapView.setAccessibilityElementsHidden(hiddenFromScreenReader)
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
        onMapClick = null,
        selectedPlaceId = null
    )
}

/** Dibuja el mismo pin que la web: 27x43, color markerHex, borde blanco y figura. */
@OptIn(ExperimentalForeignApi::class)
private fun markerPinImage(state: AccessibilityState, category: PlaceCategory): UIImage {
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

        // Circulo blanco con la figura de accesibilidad (svg/marcador-*.svg).
        val disc = UIBezierPath.bezierPathWithOvalInRect(CGRectMake(4.9, 4.6, 17.2, 17.2))
        UIColor.whiteColor.setFill()
        disc.fill()

        val ink = UIColor.colorWithRed(31.0 / 255.0, green = 31.0 / 255.0, blue = 31.0 / 255.0, alpha = 1.0)
        val symbol = categorySymbol(category)?.let { UIImage.systemImageNamed(it) }
        if (symbol != null) {
            // Encaja el simbolo en 12x12 sin deformarlo, centrado en el circulo.
            val (width, height) = symbol.size.useContents { width to height }
            val scale = 12.0 / maxOf(width, height)
            symbol.imageWithTintColor(ink).drawInRect(
                CGRectMake(
                    13.5 - width * scale / 2.0,
                    13.2 - height * scale / 2.0,
                    width * scale,
                    height * scale
                )
            )
            return@imageWithActions
        }

        val head = UIBezierPath.bezierPathWithOvalInRect(CGRectMake(11.95, 6.55, 3.1, 3.1))
        ink.setFill()
        head.fill()

        val figure = UIBezierPath.bezierPath()
        figure.moveToPoint(CGPointMake(8.8, 11.2))
        figure.addLineToPoint(CGPointMake(13.5, 12.0))
        figure.addLineToPoint(CGPointMake(18.2, 11.2))
        figure.moveToPoint(CGPointMake(13.5, 12.0))
        figure.addLineToPoint(CGPointMake(13.5, 14.6))
        figure.addLineToPoint(CGPointMake(11.6, 18.8))
        figure.moveToPoint(CGPointMake(13.5, 14.6))
        figure.addLineToPoint(CGPointMake(15.4, 18.8))
        figure.lineWidth = 1.7
        figure.lineCapStyle = kCGLineCapRound
        figure.lineJoinStyle = kCGLineJoinRound
        ink.setStroke()
        figure.stroke()
    }
}

/** Simbolo de SF Symbols por tipo; null conserva la figura de accesibilidad. */
private fun categorySymbol(category: PlaceCategory): String? = when (category) {
    PlaceCategory.RESTAURANT -> "fork.knife"
    PlaceCategory.CAFE -> "cup.and.saucer.fill"
    PlaceCategory.HOTEL -> "bed.double.fill"
    PlaceCategory.MUSEUM -> "building.columns.fill"
    PlaceCategory.THEATER -> "theatermasks.fill"
    PlaceCategory.LIBRARY -> "books.vertical.fill"
    PlaceCategory.SHOP -> "bag.fill"
    PlaceCategory.MALL -> "cart.fill"
    PlaceCategory.HOSPITAL -> "cross.fill"
    PlaceCategory.PHARMACY -> "pills.fill"
    PlaceCategory.PARK -> "leaf.fill"
    PlaceCategory.TRANSPORT -> "bus.fill"
    PlaceCategory.OTHER -> null
}

private fun markerColor(state: AccessibilityState): UIColor = when (state) {
    AccessibilityState.GREEN -> UIColor.colorWithRed(52.0 / 255.0, green = 168.0 / 255.0, blue = 83.0 / 255.0, alpha = 1.0)
    AccessibilityState.YELLOW -> UIColor.colorWithRed(251.0 / 255.0, green = 188.0 / 255.0, blue = 4.0 / 255.0, alpha = 1.0)
    AccessibilityState.RED -> UIColor.colorWithRed(234.0 / 255.0, green = 67.0 / 255.0, blue = 53.0 / 255.0, alpha = 1.0)
    AccessibilityState.NO_DATA -> UIColor.colorWithRed(117.0 / 255.0, green = 117.0 / 255.0, blue = 117.0 / 255.0, alpha = 1.0)
}
