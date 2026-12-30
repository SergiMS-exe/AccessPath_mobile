package org.s3m4su.accesspath.ui.components

import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState

/**
 * Envoltura comun del menu lateral (drawer) para todas las vistas de nivel
 * superior. Mantiene el mismo DrawerMenu en listados, inicio, guardados,
 * valoraciones y configuracion, para poder saltar entre destinos sin volver
 * al mapa. El contenido recibe [content] con la accion para abrir el drawer.
 */
@Composable
fun AppDrawer(
    selectedItem: DrawerMenuItem,
    onItemSelected: (DrawerMenuItem) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (openDrawer: () -> Unit) -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val authState by AuthRepository.state.collectAsState()
    val username = (authState as? AuthState.Authenticated)?.user?.username ?: ""
    val userProfile = remember(username) { UserProfile(name = username) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        modifier = modifier,
        drawerContent = {
            DrawerMenu(
                userProfile = userProfile,
                selectedItem = selectedItem,
                onItemSelected = { item ->
                    scope.launch { drawerState.close() }
                    onItemSelected(item)
                },
                onLogout = {
                    scope.launch { drawerState.close() }
                    AuthRepository.logout()
                },
                onClose = { scope.launch { drawerState.close() } }
            )
        },
        gesturesEnabled = drawerState.isOpen
    ) {
        content { scope.launch { drawerState.open() } }
    }
}
