package org.s3m4su.accesspath

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.russhwolf.settings.Settings
import org.s3m4su.accesspath.navigation.AppNavHost
import org.s3m4su.accesspath.navigation.SyncNavigationWithAuth
import org.s3m4su.accesspath.navigation.rememberAppNavigationState
import org.s3m4su.accesspath.ui.PlatformBackHandler
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

private const val KEY_DARK_MODE = "theme_dark_mode"

/**
 * Raiz de la app: tema, estado de navegacion y host de pantallas. La logica de
 * cada destino y las transiciones viven en el paquete `navigation`.
 *
 * La preferencia de modo oscuro se persiste en Settings para sobrevivir
 * reinicios; si el usuario nunca la ha cambiado se sigue el tema del sistema.
 */
@Composable
fun App(
    onRequestPermission: (suspend () -> Boolean)? = null
) {
    val settings = remember { Settings() }
    val systemDarkTheme = isSystemInDarkTheme()
    var isDarkMode by remember {
        mutableStateOf(settings.getBooleanOrNull(KEY_DARK_MODE) ?: systemDarkTheme)
    }

    AccessPathTheme(
        darkTheme = isDarkMode,
        onDarkThemeChange = { enabled ->
            isDarkMode = enabled
            settings.putBoolean(KEY_DARK_MODE, enabled)
        }
    ) {
        val navigation = rememberAppNavigationState()
        SyncNavigationWithAuth(navigation)

        // Back fisico/gesto solo activo cuando hay algo a lo que volver.
        PlatformBackHandler(enabled = navigation.canPop) {
            navigation.pop()
        }

        AppNavHost(
            nav = navigation,
            onRequestPermission = onRequestPermission
        )
    }
}
