package org.s3m4su.accesspath.location

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.Foundation.NSError
import platform.darwin.NSObject
import kotlin.coroutines.resume

@OptIn(ExperimentalForeignApi::class)
private class LocationPermissionDelegate(
    private val onResult: (Boolean) -> Unit
) : NSObject(), CLLocationManagerDelegateProtocol {
    private var completed = false

    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        if (completed) return
        val status = CLLocationManager.authorizationStatus()
        if (status != kCLAuthorizationStatusNotDetermined) {
            completed = true
            onResult(
                status == kCLAuthorizationStatusAuthorizedWhenInUse ||
                    status == kCLAuthorizationStatusAuthorizedAlways
            )
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class SingleLocationDelegate(
    private val onResult: (Location?) -> Unit
) : NSObject(), CLLocationManagerDelegateProtocol {
    private var completed = false

    override fun locationManager(
        manager: CLLocationManager,
        didUpdateLocations: List<*>
    ) {
        if (completed) return
        val location = didUpdateLocations.lastOrNull() as? CLLocation ?: return
        completed = true
        manager.stopUpdatingLocation()
        val coord = location.coordinate.useContents {
            Location(latitude = latitude, longitude = longitude)
        }
        onResult(coord)
    }

    override fun locationManager(
        manager: CLLocationManager,
        didFailWithError: NSError
    ) {
        if (completed) return
        completed = true
        manager.stopUpdatingLocation()
        onResult(null)
    }
}

@OptIn(ExperimentalForeignApi::class)
actual open class LocationService {
    private val locationManager = CLLocationManager()

    // Los delegates de CLLocationManager son weak: hay que retenerlos
    // explicitamente mientras la peticion esta viva o Kotlin/Native los libera.
    private var permissionDelegate: LocationPermissionDelegate? = null
    private var locationDelegate: SingleLocationDelegate? = null

    actual open fun hasLocationPermission(): Boolean {
        val status = CLLocationManager.authorizationStatus()
        return status == kCLAuthorizationStatusAuthorizedWhenInUse ||
            status == kCLAuthorizationStatusAuthorizedAlways
    }

    actual open fun isLocationEnabled(): Boolean {
        return CLLocationManager.locationServicesEnabled()
    }

    actual open suspend fun requestLocationPermission(): Boolean {
        if (hasLocationPermission()) {
            return true
        }

        val granted = withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine { continuation ->
                val delegate = LocationPermissionDelegate { allowed ->
                    if (continuation.isActive) {
                        permissionDelegate = null
                        locationManager.delegate = null
                        continuation.resume(allowed)
                    }
                }
                permissionDelegate = delegate
                locationManager.delegate = delegate
                locationManager.requestWhenInUseAuthorization()
                continuation.invokeOnCancellation {
                    if (permissionDelegate === delegate) {
                        permissionDelegate = null
                        locationManager.delegate = null
                    }
                }
            }
        }
        if (granted != null) return granted
        // Timeout: limpiamos y devolvemos el estado real actual.
        permissionDelegate = null
        locationManager.delegate = null
        return hasLocationPermission()
    }

    actual open suspend fun getCurrentLocation(): Location? {
        if (!hasLocationPermission()) {
            return null
        }

        locationManager.desiredAccuracy = kCLLocationAccuracyBest
        val loc = withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine { continuation ->
                val delegate = SingleLocationDelegate { location ->
                    if (continuation.isActive) {
                        locationDelegate = null
                        locationManager.delegate = null
                        continuation.resume(location)
                    }
                }
                locationDelegate = delegate
                locationManager.delegate = delegate
                locationManager.startUpdatingLocation()
                continuation.invokeOnCancellation {
                    locationManager.stopUpdatingLocation()
                    if (locationDelegate === delegate) {
                        locationDelegate = null
                        locationManager.delegate = null
                    }
                }
            }
        }
        if (loc == null) {
            locationManager.stopUpdatingLocation()
            locationDelegate = null
            locationManager.delegate = null
        }
        return loc
    }
}

actual fun createLocationService(): LocationService = LocationService()
