package org.s3m4su.accesspath.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Accessible
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.PlaceCategory
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.data.api.AutocompleteItemDto
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.ui.landing.PlaceFilter
import org.s3m4su.accesspath.ui.theme.AccessPathTheme
import kotlin.math.roundToInt
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onMenuClick: () -> Unit,
    filter: PlaceFilter,
    onCategoriesChange: (Set<PlaceCategory>) -> Unit,
    onStatesChange: (Set<AccessibilityState>) -> Unit,
    onCriterionToggle: (String) -> Unit = {},
    onIncludePartialChange: (Boolean) -> Unit = {},
    onConfirmedOnlyChange: (Boolean) -> Unit = {},
    onClearFilters: () -> Unit,
    places: List<Place>,
    onPlaceSelected: (Place) -> Unit,
    onPlaceAdded: (Place) -> Unit,
    onActiveChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var showFilters by remember { mutableStateOf(false) }
    var isActive by remember { mutableStateOf(false) }
    var catalogMode by remember { mutableStateOf(false) }
    var catalogSuggestions by remember { mutableStateOf<List<AutocompleteItemDto>>(emptyList()) }
    var isCatalogSearching by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    var sessionToken by remember { mutableStateOf(Uuid.random().toString()) }

    val showDropdown = isActive && query.isNotEmpty()

    val filteredPlaces = remember(places, query) {
        if (query.isBlank()) emptyList()
        else places.filter {
            it.name.contains(query, ignoreCase = true) ||
            it.address.contains(query, ignoreCase = true)
        }.take(5)
    }

    LaunchedEffect(query, catalogMode) {
        if (!catalogMode || query.length < 3) {
            catalogSuggestions = emptyList()
            return@LaunchedEffect
        }
        delay(300)
        isCatalogSearching = true
        catalogError = null
        PlaceApi.search(query, sessionToken)
            .onSuccess { catalogSuggestions = it }
            .onFailure { catalogError = "Error al buscar. Intenta de nuevo." }
        isCatalogSearching = false
    }

    fun dismiss() {
        focusManager.clearFocus()
        isActive = false
        catalogMode = false
        catalogSuggestions = emptyList()
        catalogError = null
    }

    val shape = if (showDropdown) RoundedCornerShape(16.dp) else RoundedCornerShape(28.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .shadow(8.dp, shape),
        shape = shape,
        color = colors.surface,
        tonalElevation = 2.dp
    ) {
        Column {
            // --- Fila de búsqueda ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (catalogMode) {
                    IconButton(onClick = {
                        catalogMode = false
                        catalogSuggestions = emptyList()
                        catalogError = null
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = colors.iconTint
                        )
                    }
                } else {
                    // Menu hamburguesa a la izquierda de la barra de busqueda.
                    IconButton(onClick = onMenuClick) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Abrir menu",
                            modifier = Modifier.size(24.dp),
                            tint = colors.iconTint
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    label = { Text("Buscar lugares accesibles") },
                    textStyle = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                isActive = true
                                onActiveChange(true)
                            } else {
                                scope.launch {
                                    delay(100)
                                    isActive = false
                                    onActiveChange(false)
                                    catalogMode = false
                                    catalogSuggestions = emptyList()
                                }
                            }
                        },
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = colors.primary,
                        focusedLabelColor = colors.primary,
                        unfocusedLabelColor = colors.textTertiary
                    )
                )

                if (query.isNotEmpty()) {
                    IconButton(onClick = {
                        onQueryChange("")
                        dismiss()
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Limpiar", tint = colors.iconTint)
                    }
                }

                if (!catalogMode) {
                    IconButton(
                        onClick = {
                            focusManager.clearFocus()
                            isActive = false
                            onActiveChange(false)
                            catalogMode = false
                            catalogSuggestions = emptyList()
                            showFilters = !showFilters
                        },
                        modifier = Modifier.semantics {
                            stateDescription = if (filter.activeCount > 0) {
                                "${filter.activeCount} filtros activos"
                            } else {
                                "Sin filtros activos"
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterAlt,
                            contentDescription = "Filtros",
                            tint = if (showFilters || filter.activeCount > 0) colors.primary else colors.iconTint
                        )
                    }
                }
            }

            // --- Dropdown de resultados ---
            AnimatedVisibility(
                visible = showDropdown,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = colors.divider)

                    if (catalogMode) {
                        when {
                            isImporting -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = colors.primary,
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "Añadiendo lugar...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            isCatalogSearching -> {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = colors.primary,
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                            catalogError != null -> {
                                Text(
                                    text = catalogError!!,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                )
                            }
                            catalogSuggestions.isNotEmpty() -> {
                                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                                    items(catalogSuggestions) { item ->
                                        GoogleSuggestionRow(
                                            item = item,
                                            enabled = !isImporting,
                                            onClick = {
                                                scope.launch {
                                                    isImporting = true
                                                    catalogError = null
                                                    PlaceApi.importPlace(item.source, item.externalId, item.localPlaceId)
                                                        .onSuccess { place ->
                                                            onPlaceAdded(place)
                                                            dismiss()
                                                        }
                                                        .onFailure {
                                                            catalogError = when {
                                                                it.message?.contains("429") == true ->
                                                                    "Demasiadas peticiones. Espera un momento."
                                                                // Mensaje del backend (p.ej. sitio cerrado permanentemente).
                                                                !it.message.isNullOrBlank() && it is IllegalStateException ->
                                                                    it.message
                                                                else -> "Error al añadir el lugar"
                                                            }
                                                        }
                                                    isImporting = false
                                                }
                                            }
                                        )
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 20.dp),
                                            color = colors.divider
                                        )
                                    }
                                }
                            }
                            query.length >= 3 -> {
                                Text(
                                    text = "No se encontraron resultados",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textTertiary,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                )
                            }
                        }
                    } else {
                        // Resultados de AccessPath
                        if (filteredPlaces.isNotEmpty()) {
                            LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                                items(filteredPlaces) { place ->
                                    AccessPathPlaceRow(place = place) {
                                        dismiss()
                                        onPlaceSelected(place)
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 20.dp),
                                        color = colors.divider
                                    )
                                }
                            }
                        }

                        // Fila para buscar en el catalogo
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple()
                                ) { catalogMode = true }
                                .padding(horizontal = 20.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Buscar \"$query\" en el catalogo",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // --- Hoja de filtros (criterio, categoria y semaforo) ---
            PlaceFilterSheet(
                visible = showFilters,
                filter = filter,
                resultCount = filteredPlacesForCount(places, filter),
                onDismiss = { showFilters = false },
                onCriterionToggle = onCriterionToggle,
                onIncludePartialChange = onIncludePartialChange,
                onConfirmedOnlyChange = onConfirmedOnlyChange,
                onCategoriesChange = onCategoriesChange,
                onStatesChange = onStatesChange,
                onClearFilters = onClearFilters
            )
        }
    }
}

@Composable
fun PlaceBottomSheet(
    place: Place,
    onDismiss: () -> Unit,
    onDetailsClick: () -> Unit,
    onNavigateClick: () -> Unit,
    isSaved: Boolean = false,
    onToggleSaved: (() -> Unit)? = null,
    fit: FitDto? = null,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val offsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val dismissThreshold = 180f
    val dismissOffset = 800f

    Surface(
        modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .offset { IntOffset(0, offsetY.value.roundToInt()) }
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            if (offsetY.value + delta >= 0f) {
                                offsetY.snapTo(offsetY.value + delta)
                            }
                        }
                    },
                    onDragStopped = {
                        scope.launch {
                            if (offsetY.value > dismissThreshold) {
                                offsetY.animateTo(
                                    targetValue = dismissOffset,
                                    animationSpec = tween(250)
                                )
                                onDismiss()
                            } else {
                                offsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(250)
                                )
                            }
                        }
                    }
                ),
            shape = RoundedCornerShape(24.dp),
            color = colors.surface,
            tonalElevation = 4.dp,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.textTertiary.copy(alpha = 0.55f))
                            .align(Alignment.Center)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar ficha",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.primary.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = place.category.getIcon(),
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = place.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        CategoryChip(category = place.category.getDisplayName())
                    }

                    // Guardar en favoritos. Solo si el sitio viene del
                    // catalogo importado (id numerico) tiene sentido.
                    if (onToggleSaved != null && place.id.toLongOrNull() != null) {
                        IconButton(
                            onClick = onToggleSaved,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isSaved) {
                                    Icons.Filled.Favorite
                                } else {
                                    Icons.Outlined.FavoriteBorder
                                },
                                contentDescription = if (isSaved) {
                                    "Quitar de sitios guardados"
                                } else {
                                    "Guardar sitio"
                                },
                                tint = if (isSaved) colors.primary else colors.textSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                if (place.address.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = colors.textTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = place.address,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Estado global del semaforo (sin nota media ni estrellas: la
                // accesibilidad nunca se colapsa a un numero).
                AccessibilityStateChip(state = place.overallState)
                FitBadge(fit = fit, modifier = Modifier.padding(top = 8.dp))

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDetailsClick,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = colors.primary
                        )
                    ) {
                        Text(
                            text = "Detalles",
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Button(
                        onClick = onNavigateClick,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(
                            text = "Ir ahora",
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
}

@Composable
fun CategoryChip(
    category: String,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = colors.primary.copy(alpha = 0.12f)
    ) {
        Text(
            text = category,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = colors.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * Chip del semaforo de accesibilidad: etiqueta de texto + color por estado
 * (nunca solo color, requisito de accesibilidad). Gris = sin datos, con la
 * misma dignidad visual que el resto de estados.
 */
@Composable
fun AccessibilityStateChip(
    state: AccessibilityState,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = state.getBgColor()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Accessible,
                contentDescription = null,
                tint = state.getColor(),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = state.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = state.getColor()
            )
        }
    }
}

@Composable
fun MapControlButtons(
    onMyLocationClick: () -> Unit,
    onZoomInClick: () -> Unit,
    onZoomOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FloatingActionButton(
            onClick = onMyLocationClick,
            containerColor = colors.surface,
            contentColor = colors.primary,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 4.dp,
                pressedElevation = 8.dp
            )
        ) {
            Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = "Mi ubicación"
            )
        }

        // Grupo +/- con la misma silueta cuadrada y el mismo radio que el FAB
        // de arriba (56dp, RoundedCornerShape 28dp = circular). Antes los
        // IconButton tenian 48dp y el Surface esquinas de 28dp con botones
        // internos, lo que dejaba el conjunto visiblemente mas pequeno y
        // desalineado con el FAB de centrar. Se anade role=Button y
        // contentDescription en el Box para que TalkBack siga anunciando el
        // boton (perdemos la semantica que daba IconButton al cambiar a Box).
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surface,
            tonalElevation = 4.dp,
            shadowElevation = 4.dp
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clickable(onClick = onZoomInClick)
                        .semantics { role = Role.Button },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Acercar mapa",
                        tint = colors.iconTint
                    )
                }
                HorizontalDivider(
                    modifier = Modifier
                        .width(40.dp)
                        .align(Alignment.CenterHorizontally),
                    color = colors.divider
                )
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clickable(onClick = onZoomOutClick)
                        .semantics { role = Role.Button },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Alejar mapa",
                        tint = colors.iconTint
                    )
                }
            }
        }
    }
}


private fun filteredPlacesForCount(places: List<Place>, filter: PlaceFilter): Int? {
    if (filter.activeCount == 0 && filter.query.isBlank()) return null
    return places.count { filter.matches(it) }
}

@Composable
private fun AccessPathPlaceRow(place: Place, onClick: () -> Unit) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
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
        }
    }
}

@Composable
private fun GoogleSuggestionRow(
    item: AutocompleteItemDto,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Place,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.mainText,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            )
            Text(
                text = item.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}

/** Color de primer plano del semaforo (paleta WCAG AA del tema). */
@Composable
fun AccessibilityState.getColor() = when (this) {
    AccessibilityState.GREEN -> AccessPathTheme.colors.accessVeryEasy
    AccessibilityState.YELLOW -> AccessPathTheme.colors.accessModerate
    AccessibilityState.RED -> AccessPathTheme.colors.accessDifficult
    AccessibilityState.NO_DATA -> AccessPathTheme.colors.accessNoData
}

/** Color de fondo suave del semaforo (paleta WCAG AA del tema). */
@Composable
fun AccessibilityState.getBgColor() = when (this) {
    AccessibilityState.GREEN -> AccessPathTheme.colors.accessVeryEasyBg
    AccessibilityState.YELLOW -> AccessPathTheme.colors.accessModerateBg
    AccessibilityState.RED -> AccessPathTheme.colors.accessDifficultBg
    AccessibilityState.NO_DATA -> AccessPathTheme.colors.accessNoDataBg
}

/**
 * Color de texto/icono sobre [getColor] cuando se usa como fondo solido (por
 * ejemplo un chip seleccionado): blanco en claro (fondos oscuros) y negro en
 * oscuro (fondos claros). Asi todos los pares cumplen WCAG AA.
 */
@Composable
fun AccessibilityState.getOnColor(): Color =
    if (AccessPathTheme.isDark) Color.Black else Color.White

fun PlaceCategory.getIcon(): ImageVector = when (this) {
    PlaceCategory.RESTAURANT -> Icons.Default.Restaurant
    PlaceCategory.CAFE -> Icons.Default.LocalCafe
    PlaceCategory.HOTEL -> Icons.Default.Hotel
    PlaceCategory.MUSEUM -> Icons.Default.Museum
    PlaceCategory.THEATER -> Icons.Default.Theaters
    PlaceCategory.LIBRARY -> Icons.Default.LocalLibrary
    PlaceCategory.SHOP -> Icons.Default.Store
    PlaceCategory.MALL -> Icons.Default.ShoppingBag
    PlaceCategory.HOSPITAL -> Icons.Default.LocalHospital
    PlaceCategory.PHARMACY -> Icons.Default.LocalPharmacy
    PlaceCategory.PARK -> Icons.Default.Park
    PlaceCategory.TRANSPORT -> Icons.Default.DirectionsTransit
    PlaceCategory.OTHER -> Icons.Default.Place
}
