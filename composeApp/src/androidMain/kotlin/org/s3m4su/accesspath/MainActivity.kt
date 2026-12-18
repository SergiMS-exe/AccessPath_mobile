package org.s3m4su.accesspath

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.suspendCancellableCoroutine
import org.s3m4su.accesspath.location.initLocationService
import org.s3m4su.accesspath.map.initGoogleMapsLauncher
import kotlin.coroutines.resume

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        initLocationService(this)
        initGoogleMapsLauncher(this)

        setContent {
            var permissionCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { permissions ->
                val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                // Consumimos el callback una sola vez para no dejar referencias
                // colgadas ni invocar dos veces la continuacion.
                val callback = permissionCallback
                permissionCallback = null
                callback?.invoke(granted)
            }

            App(
                onRequestPermission = {
                    suspendCancellableCoroutine { continuation ->
                        // Si ya habia una peticion pendiente, completamos la
                        // anterior como denegada antes de sustituirla.
                        permissionCallback?.invoke(false)
                        permissionCallback = { granted ->
                            if (continuation.isActive) {
                                continuation.resume(granted)
                            }
                        }
                        continuation.invokeOnCancellation {
                            permissionCallback = null
                        }
                        try {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } catch (_: Throwable) {
                            permissionCallback = null
                            if (continuation.isActive) {
                                continuation.resume(false)
                            }
                        }
                    }
                }
            )
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
