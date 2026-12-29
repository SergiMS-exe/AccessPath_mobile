package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/** Color de marcador del estado: misma paleta en claro y en oscuro. */
@Composable
fun AccessibilityState.markerColor(): Color {
    val colors = AccessPathTheme.colors
    return when (this) {
        AccessibilityState.GREEN -> colors.markerGreen
        AccessibilityState.YELLOW -> colors.markerYellow
        AccessibilityState.RED -> colors.markerRed
        AccessibilityState.NO_DATA -> colors.markerGrey
    }
}

/**
 * Marcador unico de AccessPath: mismo dibujo que svg/marcador-*.svg, solo
 * cambia el color. Es decorativo: el estado siempre va tambien en texto.
 */
@Composable
fun PlacePin(
    state: AccessibilityState,
    modifier: Modifier = Modifier,
    width: Dp = 24.dp
) {
    val fillColor = state.markerColor()
    val height = width * (40.6f / 28f)
    Canvas(
        modifier = modifier
            .size(width = width, height = height)
            .clearAndSetSemantics {}
    ) {
        val scale = size.width / 28f
        // El viewBox empieza en -0.5: desplazamos x para dibujar en 0..28.
        fun x(value: Float) = (value + 0.5f) * scale
        fun y(value: Float) = value * scale

        val pin = Path().apply {
            moveTo(x(13.5f), y(1f))
            cubicTo(x(6.6f), y(1f), x(1f), y(6.6f), x(1f), y(13.5f))
            cubicTo(x(1f), y(22.9f), x(13.5f), y(39.2f), x(13.5f), y(39.2f))
            cubicTo(x(13.5f), y(39.2f), x(26f), y(22.9f), x(26f), y(13.5f))
            cubicTo(x(26f), y(6.6f), x(20.4f), y(1f), x(13.5f), y(1f))
            close()
        }
        drawPath(pin, fillColor)
        drawPath(
            path = pin,
            color = Color.White,
            style = Stroke(
                width = 1.5f * scale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        drawCircle(
            color = Color.White,
            radius = 8.6f * scale,
            center = Offset(x(13.5f), y(13.2f))
        )

        val ink = Color(0xFF1F1F1F)
        drawCircle(
            color = ink,
            radius = 1.55f * scale,
            center = Offset(x(13.5f), y(8.1f))
        )

        val figure = Path().apply {
            moveTo(x(8.8f), y(11.2f))
            lineTo(x(13.5f), y(12f))
            lineTo(x(18.2f), y(11.2f))
            moveTo(x(13.5f), y(12f))
            lineTo(x(13.5f), y(14.6f))
            lineTo(x(11.6f), y(18.8f))
            moveTo(x(13.5f), y(14.6f))
            lineTo(x(15.4f), y(18.8f))
        }
        drawPath(
            path = figure,
            color = ink,
            style = Stroke(
                width = 1.7f * scale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
