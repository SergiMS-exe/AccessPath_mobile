package org.s3m4su.accesspath.ui.saved

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.ui.components.AccessibilityStateChip
import org.s3m4su.accesspath.ui.components.getIcon
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Pantalla de sitios guardados (favoritos) del usuario.
 *
 * Lista los sitios guardados con su semaforo de accesibilidad (mismo chip que
 * el resto de la app: etiqueta + color, nunca solo color). Al tocar una fila
 * se avisa con [onPlaceSelected] para que quien la llama abra el detalle del
 * lugar; el corazonFilled de la fila quita el sitio de los guardados.
 */
@Composable
fun SavedPlacesScreen(
    onBack: () -> Unit,
    onPlaceSelected: (Place) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val viewModel: SavedPlacesViewModel = viewModel(key = "saved-places") { SavedPlacesViewModel() }
    val state by viewModel.state.collectAsState()

    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            // Cabecera con boton de volver
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = colors.iconTint
                    )
                }
                Text(
                    text = "Sitios guardados",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }

            val error = state.error
            val hasPlaces = state.places.isNotEmpty()

            when {
                state.loading && !hasPlaces -> LoadingSavedPlaces()

                error != null && !hasPlaces -> ErrorSavedPlaces(
                    message = error,
                    onRetry = { viewModel.load() }
                )

                !hasPlaces -> EmptySavedPlaces()

                else -> {
                    // Error puntual (p.ej. al quitar un sitio): se muestra sobre
                    // la lista sin perder los sitios ya cargados.
                    error?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.error,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.places) { place ->
                            SavedPlaceRow(
                                place = place,
                                onClick = { onPlaceSelected(place) },
                                onUnsave = { viewModel.unsave(place) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fila de un sitio guardado: icono de categoria, nombre, direccion y el
 * semaforo de accesibilidad con el estado global del lugar.
 */
@Composable
private fun SavedPlaceRow(
    place: Place,
    onClick: () -> Unit,
    onUnsave: () -> Unit
) {
    val colors = AccessPathTheme.colors

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = place.category.getIcon(),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary
                )
                if (place.address.isNotEmpty()) {
                    Text(
                        text = place.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                AccessibilityStateChip(state = place.overallState)
            }

            IconButton(onClick = onUnsave) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = "Quitar de sitios guardados",
                    tint = colors.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/** Estado de carga: indicador mientras llegan los sitios guardados. */
@Composable
private fun LoadingSavedPlaces() {
    val colors = AccessPathTheme.colors

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = colors.primary)
    }
}

/**
 * Estado vacio: el usuario todavia no ha guardado ningun sitio. No es un
 * error, asi que el tono es el mismo que el resto de la app.
 */
@Composable
private fun EmptySavedPlaces() {
    val colors = AccessPathTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(48.dp)
        )
        Text(
            text = "Todavía no has guardado ningún sitio",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Guarda desde el mapa los sitios que te interesan para volver a ellos cuando quieras.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}

/** Estado de error: mensaje del backend y boton para reintentar la carga. */
@Composable
private fun ErrorSavedPlaces(
    message: String,
    onRetry: () -> Unit
) {
    val colors = AccessPathTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.error,
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
        ) {
            Text(text = "Reintentar", fontWeight = FontWeight.SemiBold)
        }
    }
}
