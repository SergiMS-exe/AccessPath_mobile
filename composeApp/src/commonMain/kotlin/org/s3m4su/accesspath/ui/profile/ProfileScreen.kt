package org.s3m4su.accesspath.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.ui.components.ScreenHeader
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Pantalla del perfil funcional de accesibilidad: cabecera con volver y el
 * contenido de [AccessibilityProfileContent].
 */
@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpenPriorities: () -> Unit = {}
) {
    Column(modifier = modifier.fillMaxSize().background(AccessPathTheme.colors.background)) {
        ScreenHeader(title = "Perfil de accesibilidad", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(22.dp))
            AccessibilityProfileContent(onOpenPriorities = onOpenPriorities)
            Spacer(modifier = Modifier.navigationBarsPadding().height(32.dp))
        }
    }
}
