package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Espera [delayMillis] antes de mostrar un skeleton para evitar parpadeos en
 * respuestas rapidas y, una vez visible, lo mantiene al menos
 * [minVisibleMillis]. Debe llamarse en el mismo punto donde se pinta el
 * estado de carga.
 */
@Composable
fun rememberDelayedLoading(
    loading: Boolean,
    delayMillis: Long = 250L,
    minVisibleMillis: Long = 450L
): Boolean {
    var show by remember { mutableStateOf(false) }
    var shownAt by remember { mutableStateOf<TimeMark?>(null) }

    LaunchedEffect(loading, delayMillis, minVisibleMillis) {
        if (loading) {
            if (!show) {
                delay(delayMillis)
                shownAt = TimeSource.Monotonic.markNow()
                show = true
            }
        } else if (show) {
            val elapsed = shownAt?.elapsedNow()?.inWholeMilliseconds ?: minVisibleMillis
            val remaining = minVisibleMillis - elapsed
            if (remaining > 0) {
                delay(remaining)
            }
            show = false
            shownAt = null
        }
    }

    return show
}

/**
 * Bloque decorativo de un skeleton. El tamano y la forma se pasan desde el
 * componente que imita la pantalla real (filas, tarjetas, chips...).
 * Usa el color de divisor del tema con alfa para ser visible en claro y
 * oscuro sin anadir tokens nuevos.
 */
@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val colors = AccessPathTheme.colors
    val base = colors.divider.copy(alpha = if (colors.isDark) 0.55f else 0.22f)
    Box(modifier = modifier.clip(shape).background(base))
}

/**
 * Envuelve un grupo de bloques skeleton: reserva el espacio exacto aunque
 * aun no toque mostrarlo (alpha 0 durante el retraso), oculta los bloques
 * decorativos al lector de pantalla y anuncia la carga como region viva.
 */
@Composable
fun SkeletonLayout(
    show: Boolean,
    loadingLabel: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .alpha(if (show) 1f else 0f)
            .clearAndSetSemantics {
                if (show) {
                    contentDescription = loadingLabel
                    liveRegion = LiveRegionMode.Polite
                }
            }
    ) {
        Column(content = content)
    }
}
