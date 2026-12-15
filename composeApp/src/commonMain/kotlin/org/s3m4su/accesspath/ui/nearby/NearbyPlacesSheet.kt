package org.s3m4su.accesspath.ui.nearby

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.NearbyPlace
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.location.Location
import org.s3m4su.accesspath.ui.components.AccessibilityStateChip
import org.s3m4su.accesspath.ui.theme.AccessPathTheme
import kotlin.math.roundToInt

/**
 * Hoja modal con los sitios cercanos YA VALORADOS alrededor de [center].
 *
 * La carga la hace [NearbyPlacesViewModel] al abrirse; si el centro cambia se
 * vuelve a pedir (el mapa no se puede mover con la hoja abierta, asi que en la
 * practica es una sola peticion).
 *
 * Al tocar un sitio se llama [onPlaceSelected] y se cierra la hoja, para que el
 * mapa pueda mostrar la ficha del sitio sin que esta hoja la tape.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyPlacesSheet(
    center: Location,
    radiusKm: Double,
    onDismiss: () -> Unit,
    onPlaceSelected: (Place) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val viewModel: NearbyPlacesViewModel = viewModel(key = "nearby-places") { NearbyPlacesViewModel() }
    val state by viewModel.state.collectAsState()

    LaunchedEffect(center.latitude, center.longitude, radiusKm) {
        viewModel.load(center.latitude, center.longitude, radiusKm)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = modifier,
        containerColor = colors.surface,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Sitios cercanos",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Sitios ya valorados en un radio de ${formatDistanceKm(radiusKm)}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )

            Spacer(modifier = Modifier.height(16.dp))

            when {
                state.loading -> LoadingState()

                state.error != null -> ErrorState(
                    message = state.error!!,
                    onRetry = { viewModel.retry() }
                )

                state.places.isEmpty() -> EmptyState()

                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                ) {
                    items(state.places, key = { it.place.id }) { nearby ->
                        NearbyPlaceRow(nearby = nearby) {
                            onPlaceSelected(nearby.place)
                            onDismiss()
                        }
                        HorizontalDivider(color = colors.divider.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingState() {
    val colors = AccessPathTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(color = colors.primary, strokeWidth = 2.dp)
        Text(
            text = "Buscando sitios valorados cerca...",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    val colors = AccessPathTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onRetry,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "Reintentar", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun EmptyState() {
    val colors = AccessPathTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "No hay sitios valorados cerca de aqui",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = "En cuanto alguien valore un sitio de esta zona aparecera aqui. " +
                    "Tambien puedes anadir tu propia valoracion desde la ficha del sitio.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NearbyPlaceRow(nearby: NearbyPlace, onClick: () -> Unit) {
    val colors = AccessPathTheme.colors
    val place = nearby.place

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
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

        Text(
            text = formatDistanceKm(nearby.distanceKm),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.primary
        )
    }
}

/**
 * Distancia legible en espanol: "350 m" por debajo del kilometro y "1,2 km" a
 * partir de ahi (coma decimal).
 */
fun formatDistanceKm(distanceKm: Double): String {
    if (distanceKm <= 0.0) return "0 m"
    if (distanceKm < 1.0) return "${(distanceKm * 1000).roundToInt()} m"
    val tenths = (distanceKm * 10).roundToInt()
    val whole = tenths / 10
    val decimal = tenths % 10
    return if (decimal == 0) "$whole km" else "$whole,$decimal km"
}
