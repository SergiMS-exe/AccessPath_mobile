package org.s3m4su.accesspath.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.api.PriorityDto
import org.s3m4su.accesspath.data.api.PriorityLevel
import org.s3m4su.accesspath.ui.components.GroupCard
import org.s3m4su.accesspath.ui.components.LinkText
import org.s3m4su.accesspath.ui.components.PrimaryButton
import org.s3m4su.accesspath.ui.components.ScreenHeader
import org.s3m4su.accesspath.ui.components.SkeletonBlock
import org.s3m4su.accesspath.ui.components.SkeletonLayout
import org.s3m4su.accesspath.ui.components.rememberDelayedLoading
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Pantalla "Mis prioridades": que criterios son imprescindibles, preferibles o
 * no afectan. "Apto para mi" usa estas prioridades; se borran si se retira el
 * perfil.
 */
@Composable
fun PrioritiesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenProfile: (() -> Unit)? = null
) {
    val colors = AccessPathTheme.colors
    val viewModel: PrioritiesViewModel = viewModel(key = "priorities") { PrioritiesViewModel() }
    val state by viewModel.state.collectAsState()
    val showSkeleton = rememberDelayedLoading(state.loading)

    Column(modifier = modifier.fillMaxSize().background(colors.background)) {
        ScreenHeader(title = "Mis prioridades", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "Si falla algo imprescindible, el sitio no encaja. Si falla algo preferible, " +
                    "te avisamos. Se borran si retiras tu perfil.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(20.dp))

            state.error?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.error,
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Assertive }
                )
            }

            when {
                state.loading || showSkeleton -> {
                    SkeletonLayout(
                        show = showSkeleton,
                        loadingLabel = "Cargando prioridades",
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        GroupCard {
                            repeat(5) { index ->
                                if (index > 0) HorizontalDivider(color = colors.line)
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SkeletonBlock(modifier = Modifier.weight(1f).height(17.dp))
                                    SkeletonBlock(modifier = Modifier.width(158.dp).height(48.dp))
                                }
                            }
                        }
                    }
                }
                state.items.isEmpty() -> {
                    // Con un fallo de carga no se sabe si hay prioridades.
                    if (state.error != null) {
                        LinkText(text = "Reintentar", onClick = { viewModel.load() })
                    } else {
                        Text(
                            text = "Aún no hay prioridades: elige tus necesidades en tu perfil de accesibilidad.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary
                        )
                        if (onOpenProfile != null) {
                            Spacer(modifier = Modifier.height(16.dp))
                            PrimaryButton(
                                text = "Ir a mi perfil de accesibilidad",
                                onClick = onOpenProfile,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                else -> {
                    GroupCard {
                        state.items.forEachIndexed { index, item ->
                            if (index > 0) HorizontalDivider(color = colors.line)
                            PriorityRow(
                                item = item,
                                updating = item.criterionKey in state.updating,
                                onLevelChange = { level -> viewModel.setLevel(item, level) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    LinkText(
                        text = if (state.resetting) "Restableciendo…" else "Volver a la propuesta inicial",
                        onClick = { viewModel.reset() }
                    )
                }
            }

            state.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            Spacer(modifier = Modifier.navigationBarsPadding().height(32.dp))
        }
    }
}

@Composable
private fun PriorityRow(
    item: PriorityDto,
    updating: Boolean,
    onLevelChange: (String) -> Unit
) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.prompt,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            if (item.custom) {
                Text(
                    text = "Cambiado por ti",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
        LevelSelector(item = item, enabled = !updating, onLevelChange = onLevelChange)
    }
}

/** Desplegable con los tres niveles. Se anuncia con el criterio y su nivel actual. */
@Composable
private fun LevelSelector(
    item: PriorityDto,
    enabled: Boolean,
    onLevelChange: (String) -> Unit
) {
    val colors = AccessPathTheme.colors
    var open by remember { mutableStateOf(false) }
    val currentLabel = PriorityLevel.fromKey(item.level)?.label ?: item.level

    Box {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, if (enabled) colors.lineStrong else colors.line)
        ) {
            Row(
                modifier = Modifier
                    .width(164.dp)
                    .clickable(
                        enabled = enabled,
                        role = Role.DropdownList,
                        onClick = { open = true }
                    )
                    .semantics {
                        contentDescription = item.prompt
                        stateDescription = currentLabel
                    }
                    .heightIn(min = 48.dp)
                    .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = currentLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            PriorityLevel.entries.forEach { level ->
                val isCurrent = level.key == item.level
                DropdownMenuItem(
                    text = { Text(text = level.label, style = MaterialTheme.typography.bodyLarge) },
                    onClick = {
                        open = false
                        onLevelChange(level.key)
                    },
                    modifier = Modifier.semantics { selected = isCurrent },
                    trailingIcon = if (isCurrent) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = colors.primary
                            )
                        }
                    } else {
                        null
                    }
                )
            }
        }
    }
}
