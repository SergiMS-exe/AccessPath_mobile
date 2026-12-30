package org.s3m4su.accesspath.ui.place

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.api.AutocompleteItemDto
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.data.api.PlacePrefillDto
import org.s3m4su.accesspath.data.api.ResolvedLinkDto
import org.s3m4su.accesspath.ui.components.FormField
import org.s3m4su.accesspath.ui.components.LinkText
import org.s3m4su.accesspath.ui.components.PrimaryButton
import org.s3m4su.accesspath.ui.components.SecondaryButton
import org.s3m4su.accesspath.ui.components.SectionTitle
import org.s3m4su.accesspath.ui.theme.AccessPathTheme
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
@Composable
fun AddPlaceSheet(
    onDismiss: () -> Unit,
    onPlaceAdded: (Place) -> Unit
) {
    val colors = AccessPathTheme.colors
    val scope = rememberCoroutineScope()

    val sessionToken = remember { Uuid.random().toString() }
    var query by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<AutocompleteItemDto>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // Fallback: el sitio no esta en el catalogo.
    var showLinkInput by remember { mutableStateOf(false) }
    var linkUrl by remember { mutableStateOf("") }
    var isResolving by remember { mutableStateOf(false) }
    var resolved by remember { mutableStateOf<ResolvedLinkDto?>(null) }
    var community by remember { mutableStateOf<PlacePrefillDto?>(null) }
    var communityName by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var isCreating by remember { mutableStateOf(false) }
    var pendingName by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query) {
        // Un cambio de texto invalida el enlace/formulario anteriores.
        resolved = null
        community = null
        if (query.length < 3) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(300)
        isSearching = true
        error = null
        PlaceApi.search(query, sessionToken)
            .onSuccess { suggestions = it }
            .onFailure { error = "Error al buscar. Intenta de nuevo." }
        isSearching = false
    }

    fun resolveLink() {
        val url = linkUrl.trim()
        if (url.isEmpty()) {
            error = "Pega un enlace de Google Maps"
            return
        }
        scope.launch {
            isResolving = true
            error = null
            resolved = null
            community = null
            PlaceApi.resolveLink(url)
                .onSuccess { link ->
                    resolved = link
                    if (!link.matched) {
                        val prefill = link.prefill ?: PlacePrefillDto(sourceUrl = url)
                        community = prefill
                        communityName = prefill.name
                        address = prefill.address.orEmpty()
                        if (link.message != null) error = link.message
                    }
                }
                .onFailure { error = it.message ?: "No se pudo leer el enlace" }
            isResolving = false
        }
    }

    fun submitCommunity() {
        val prefill = community ?: return
        val lat = prefill.latitude
        val lng = prefill.longitude
        if (communityName.isBlank()) {
            error = "Escribe el nombre del sitio"
            return
        }
        if (address.isBlank()) {
            error = "Escribe la dirección del sitio"
            return
        }
        if (lat == null || lng == null) {
            error = "Abre el sitio en Google Maps y comparte su enlace, no el del mapa"
            return
        }

        scope.launch {
            isCreating = true
            error = null
            PlaceApi.createCommunity(
                name = communityName.trim(),
                address = address.trim(),
                latitude = lat,
                longitude = lng,
                category = prefill.category,
                sourceUrl = prefill.sourceUrl,
                googleFtid = prefill.googleFtid
            )
                .onSuccess { pendingName = it.name }
                .onFailure { error = it.message ?: "No se pudo crear el sitio" }
            isCreating = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        // Sheet
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .navigationBarsPadding(),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            color = colors.surface,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                // Handle
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.lineStrong)
                        .align(Alignment.CenterHorizontally)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (pendingName == null) "Añadir lugar" else "Enviado a revisión",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.semantics { heading() }
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (pendingName != null) {
                    Text(
                        text = "\"$pendingName\" se ha enviado para revisar. " +
                            "Aparecerá en el mapa cuando lo verifiquemos.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    PrimaryButton(
                        text = "Cerrar",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    FormField(
                        label = "Busca un lugar",
                        value = query,
                        onValueChange = { query = it },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Borrar la búsqueda", tint = colors.iconTint)
                                }
                            }
                        } else null
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    if (error != null) {
                        Text(
                            text = error!!,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.error,
                            modifier = Modifier
                                .padding(vertical = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }

                    when {
                        isSearching -> {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = colors.primary, modifier = Modifier.size(28.dp))
                            }
                        }
                        suggestions.isNotEmpty() -> {
                            // Column simple (no LazyColumn): el sheet ya es
                            // scrollable y anidar scroll vertical en la misma
                            // direccion rompe la medida en Compose.
                            Column {
                                suggestions.forEach { item ->
                                    SuggestionRow(
                                        item = item,
                                        enabled = !isImporting,
                                        onClick = {
                                            scope.launch {
                                                isImporting = true
                                                error = null
                                                // El backend resuelve este id contra el
                                                // catalogo activo (o contra el lugar local).
                                                PlaceApi.importPlace(item.source, item.externalId, item.localPlaceId)
                                                    .onSuccess { place ->
                                                        onPlaceAdded(place)
                                                        onDismiss()
                                                    }
                                                    .onFailure {
                                                        error = if (it.message?.contains("429") == true) {
                                                            "Demasiadas peticiones. Espera un momento."
                                                        } else {
                                                            "Error al añadir el lugar"
                                                        }
                                                    }
                                                isImporting = false
                                            }
                                        }
                                    )
                                    HorizontalDivider(color = colors.line)
                                }
                            }
                        }
                        query.length >= 3 -> {
                            Text(
                                text = "No encontramos ese sitio",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Puedes pegar su enlace de Google Maps y lo añadimos.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )

                            if (!showLinkInput) {
                                LinkText(
                                    text = "Pegar enlace de Google Maps",
                                    onClick = { showLinkInput = true }
                                )
                            } else {
                                Spacer(modifier = Modifier.height(8.dp))
                                FormField(
                                    label = "Enlace de Google Maps",
                                    value = linkUrl,
                                    onValueChange = { linkUrl = it }
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                SecondaryButton(
                                    text = "Buscar el sitio",
                                    onClick = { resolveLink() },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !isResolving
                                )
                            }
                        }
                    }

                    // El enlace coincide con una ficha del catalogo.
                    resolved?.catalog?.let { item ->
                        HorizontalDivider(color = colors.line, modifier = Modifier.padding(vertical = 12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = item.address.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        PrimaryButton(
                            text = "Usar este sitio",
                            onClick = {
                                scope.launch {
                                    isImporting = true
                                    error = null
                                    PlaceApi.importPlace(item.source, item.externalId)
                                        .onSuccess { place ->
                                            onPlaceAdded(place)
                                            onDismiss()
                                        }
                                        .onFailure { error = it.message ?: "No se pudo añadir el lugar" }
                                    isImporting = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isImporting
                        )
                    }

                    // No esta en el catalogo: formulario prerellenado.
                    community?.let { prefill ->
                        HorizontalDivider(color = colors.line, modifier = Modifier.padding(vertical = 12.dp))
                        SectionTitle(text = "Añadir este sitio")
                        Text(
                            text = "No está en el catálogo. Se publicará cuando lo revisemos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        FormField(
                            label = "Nombre",
                            value = communityName,
                            onValueChange = { communityName = it }
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        FormField(
                            label = "Dirección",
                            value = address,
                            onValueChange = { address = it }
                        )
                        val lat = prefill.latitude
                        val lng = prefill.longitude
                        if (lat != null && lng != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Coordenadas: $lat, $lng",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textTertiary
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        PrimaryButton(
                            text = "Enviar a revisión",
                            onClick = { submitCommunity() },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isCreating
                        )
                    }

                    if (isImporting || isResolving || isCreating) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = colors.primary, modifier = Modifier.size(28.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Datos de lugares: © Overture Maps Foundation, CDLA-Permissive 2.0",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary
                )
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    item: AutocompleteItemDto,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = AccessPathTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Place,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.mainText,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Text(
                text = item.secondaryText,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
    }
}
