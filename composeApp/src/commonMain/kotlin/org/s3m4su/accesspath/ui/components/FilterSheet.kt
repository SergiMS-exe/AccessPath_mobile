package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.PlaceCategory
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.data.api.FormApi
import org.s3m4su.accesspath.data.api.PlaceFilters
import org.s3m4su.accesspath.ui.landing.PlaceFilter
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

private data class CatalogCriterion(val token: String, val label: String)

/** Criterios que ya cubren los filtros rapidos; no se repiten en "Mas filtros". */
private val QuickCriterionKeys: Set<String> =
    PlaceFilters.QUICK.flatMap { it.second.split("|") }.toSet()

private val QuickTokens: Set<String> = PlaceFilters.QUICK.map { it.second }.toSet()

private val ChipShape = RoundedCornerShape(10.dp)

/**
 * Hoja de filtros. Los cambios se aplican al instante sobre [PlaceFilter]; el
 * boton del pie solo cierra la hoja y dice cuantos sitios quedan.
 *
 * [resultCount] es el numero de sitios que cumplen todo, o null si aun se
 * estan cargando. [moreResults] indica que quedan paginas por pedir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceFilterSheet(
    visible: Boolean,
    filter: PlaceFilter,
    resultCount: Int? = null,
    moreResults: Boolean = false,
    fitAvailable: Boolean = false,
    showStates: Boolean = true,
    onDismiss: () -> Unit,
    onOnlyFitChange: (Boolean) -> Unit,
    onCriterionToggle: (String) -> Unit,
    onIncludePartialChange: (Boolean) -> Unit,
    onConfirmedOnlyChange: (Boolean) -> Unit,
    onCategoriesChange: (Set<PlaceCategory>) -> Unit,
    onStatesChange: (Set<AccessibilityState>) -> Unit,
    onClearFilters: () -> Unit
) {
    if (!visible) return
    val colors = AccessPathTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Filtros",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() }
                )
                SecondaryButton(text = "Cerrar", onClick = onDismiss, icon = Icons.Filled.Close)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp)
            ) {
                // Si el filtro ya esta puesto se ofrece siempre, para poder quitarlo.
                if (fitAvailable || filter.onlyFit) {
                    FilterCheckRow(
                        label = "Solo los que encajan conmigo",
                        hint = "Según tu perfil. Incluye los que tienen salvedades",
                        checked = filter.onlyFit,
                        onCheckedChange = onOnlyFitChange
                    )
                }

                FilterHeading("Tipo de sitio")
                CategoryRow(selected = filter.categories, onChange = onCategoriesChange)

                FilterHeading("Tiene que tener")
                PlaceFilters.QUICK.forEach { (label, token) ->
                    FilterCheckRow(
                        label = label,
                        checked = token in filter.criteria,
                        onCheckedChange = { onCriterionToggle(token) }
                    )
                }

                if (filter.criteria.isNotEmpty()) {
                    FilterCheckRow(
                        label = "Me vale también con salvedades",
                        checked = filter.includePartial,
                        onCheckedChange = onIncludePartialChange,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceVariant),
                        horizontalPadding = true
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(top = 16.dp),
                    color = colors.line
                )
                MoreFilters(
                    filter = filter,
                    showStates = showStates,
                    onCriterionToggle = onCriterionToggle,
                    onConfirmedOnlyChange = onConfirmedOnlyChange,
                    onStatesChange = onStatesChange
                )
            }

            FilterFooter(
                resultCount = resultCount,
                moreResults = moreResults,
                canClear = filter.activeCount > 0,
                onClearFilters = onClearFilters,
                onDismiss = onDismiss
            )
        }
    }
}

/** "Mas filtros": resto del catalogo, estado general y datos confirmados. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoreFilters(
    filter: PlaceFilter,
    showStates: Boolean,
    onCriterionToggle: (String) -> Unit,
    onConfirmedOnlyChange: (Boolean) -> Unit,
    onStatesChange: (Set<AccessibilityState>) -> Unit
) {
    val colors = AccessPathTheme.colors
    var catalog by remember { mutableStateOf<List<CatalogCriterion>?>(null) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    // Abierto de entrada si algo de dentro esta puesto: asi nunca queda oculto.
    var expanded by remember {
        mutableStateOf(
            filter.criteria.any { it !in QuickTokens } ||
                (showStates && filter.states.isNotEmpty()) ||
                (filter.confirmedOnly && filter.criteria.isNotEmpty())
        )
    }

    LaunchedEffect(expanded) {
        if (!expanded || catalog != null) return@LaunchedEffect
        catalogError = null
        FormApi.dimensions()
            .onSuccess { dimensions ->
                catalog = dimensions
                    .flatMap { it.criteria }
                    .filter { it.key !in QuickCriterionKeys }
                    .map { CatalogCriterion(it.key, it.shortLabel.ifBlank { it.prompt }) }
            }
            .onFailure { err ->
                catalogError = err.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudieron cargar más filtros."
            }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { expanded = !expanded }
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) {
                heading()
                stateDescription = if (expanded) "Desplegado" else "Plegado"
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Más filtros",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = colors.textSecondary
        )
    }

    if (!expanded) return

    val items = catalog
    val error = catalogError
    when {
        items != null -> items.forEach { item ->
            FilterCheckRow(
                label = item.label,
                checked = item.token in filter.criteria,
                onCheckedChange = { onCriterionToggle(item.token) }
            )
        }
        error != null -> Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.error,
            modifier = Modifier
                .padding(vertical = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
        else -> Text(
            text = "Cargando más filtros…",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier
                .padding(vertical = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
    }

    if (showStates) {
        FilterHeading("Estado general del sitio")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AccessibilityState.entries.forEach { state ->
                val isSelected = state in filter.states
                ChoiceChip(
                    label = state.label,
                    selected = isSelected,
                    onClick = {
                        onStatesChange(
                            if (isSelected) filter.states - state else filter.states + state
                        )
                    }
                )
            }
        }
    }

    // Sin criterios el servidor no tiene nada que confirmar.
    val hasCriteria = filter.criteria.isNotEmpty()
    FilterCheckRow(
        label = "Solo datos confirmados",
        hint = "Dos respuestas o más en el último año",
        checked = filter.confirmedOnly && hasCriteria,
        enabled = hasCriteria,
        onCheckedChange = onConfirmedOnlyChange,
        modifier = Modifier.padding(top = 8.dp)
    )
}

/** Pie fijo: recuento en vivo y quitar filtros. */
@Composable
private fun FilterFooter(
    resultCount: Int?,
    moreResults: Boolean,
    canClear: Boolean,
    onClearFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AccessPathTheme.colors
    HorizontalDivider(color = colors.line)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (resultCount == 0 && !moreResults) {
            Text(
                text = "Ningún sitio cumple todo. Prueba a quitar algún filtro.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (canClear) {
                LinkText(text = "Quitar filtros", onClick = onClearFilters)
            }
            PrimaryButton(
                text = resultButtonText(resultCount, moreResults),
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

private fun resultButtonText(count: Int?, moreResults: Boolean): String = when {
    count == null || (count == 0 && moreResults) -> "Ver sitios"
    moreResults -> "Ver $count sitios o más"
    count == 1 -> "Ver 1 sitio"
    else -> "Ver $count sitios"
}

@Composable
private fun FilterHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = AccessPathTheme.colors.textPrimary,
        modifier = Modifier
            .padding(top = 20.dp, bottom = 8.dp)
            .semantics { heading() }
    )
}

@Composable
private fun FilterCheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    enabled: Boolean = true,
    horizontalPadding: Boolean = false
) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onCheckedChange
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = if (horizontalPadding) 14.dp else 0.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = colors.primary,
                uncheckedColor = colors.lineStrong,
                checkmarkColor = colors.onPrimary
            )
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) colors.textPrimary else colors.textTertiary
            )
            if (hint != null) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) colors.textSecondary else colors.textTertiary
                )
            }
        }
    }
}

/** Opcion que se marca y desmarca. Marcada es un elemento seleccionado: morado. */
@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = AccessPathTheme.colors
    Box(
        modifier = Modifier
            .clip(ChipShape)
            .background(if (selected) colors.primary else colors.surface)
            .border(1.dp, if (selected) colors.primary else colors.lineStrong, ChipShape)
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = { onClick() }
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) colors.onPrimary else colors.textPrimary,
            maxLines = 1
        )
    }
}

/**
 * Tipos de sitio en una fila desplazable sin barra. El difuminado y la flecha
 * de cada extremo solo salen si queda contenido por ese lado.
 */
@Composable
private fun CategoryRow(
    selected: Set<PlaceCategory>,
    onChange: (Set<PlaceCategory>) -> Unit
) {
    // Al abrir la hoja, el primer tipo marcado queda a la vista (se deja uno
    // delante para que no lo tape el difuminado).
    val initialIndex = remember {
        (PlaceCategory.entries.indexOfFirst { it in selected } - 1).coerceAtLeast(0)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(PlaceCategory.entries, key = { it.name }) { category ->
                val isSelected = category in selected
                ChoiceChip(
                    label = category.getDisplayName(),
                    selected = isSelected,
                    onClick = {
                        onChange(if (isSelected) selected - category else selected + category)
                    }
                )
            }
        }
        if (listState.canScrollBackward) {
            RowEdge(
                start = true,
                modifier = Modifier.align(Alignment.CenterStart),
                onClick = {
                    scope.launch {
                        listState.animateScrollBy(-listState.layoutInfo.viewportSize.width * 0.6f)
                    }
                }
            )
        }
        if (listState.canScrollForward) {
            RowEdge(
                start = false,
                modifier = Modifier.align(Alignment.CenterEnd),
                onClick = {
                    scope.launch {
                        listState.animateScrollBy(listState.layoutInfo.viewportSize.width * 0.6f)
                    }
                }
            )
        }
    }
}

/** Extremo difuminado de la fila de tipos, con su flecha. */
@Composable
private fun RowEdge(
    start: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val solid: Color = colors.surface
    val clear: Color = solid.copy(alpha = 0f)
    val icon: ImageVector = if (start) {
        Icons.AutoMirrored.Filled.KeyboardArrowLeft
    } else {
        Icons.AutoMirrored.Filled.KeyboardArrowRight
    }
    Box(
        modifier = modifier
            .background(
                Brush.horizontalGradient(
                    if (start) listOf(solid, solid, clear) else listOf(clear, solid, solid)
                )
            )
            .clickable(role = Role.Button, onClick = onClick)
            .size(48.dp),
        contentAlignment = if (start) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (start) "Ver tipos anteriores" else "Ver más tipos",
            tint = colors.primary
        )
    }
}
