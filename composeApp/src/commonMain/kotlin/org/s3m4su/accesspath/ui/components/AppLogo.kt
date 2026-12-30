package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Trazados del icono de la app (los mismos que el logo de la web), en un
// lienzo de 64 x 64. El cuerpo baja de 64 y se recorta con el cuadrado.
private const val LOGO_VIEWPORT = 64f
private const val LOGO_CORNER = 15f

private const val ARMS_PATH =
    "M14.5 22.4C20.5 24.8 26 25.6 32 25.6C38 25.6 43.5 24.8 49.5 22.4"

private const val BODY_PATH =
    "M27.8 25.5C27.8 25.9 27.7 27.2 27.9 28.0C28.0 28.9 28.2 29.7 28.4 30.6" +
    "C28.7 31.4 29.2 32.2 29.5 33.1C29.9 33.9 30.3 34.8 30.4 35.6C30.6 36.5 30.6 37.3 30.3 38.2" +
    "C30.1 39.0 29.6 39.8 28.8 40.7C28.1 41.5 27.0 42.4 26.0 43.2C24.9 44.1 23.5 44.9 22.4 45.8" +
    "C21.3 46.6 20.1 47.4 19.2 48.3C18.2 49.1 17.4 50.0 16.7 50.8C16.0 51.7 15.4 52.5 15.0 53.3" +
    "C14.6 54.2 14.4 55.0 14.2 55.9C14.1 56.7 14.2 57.6 14.3 58.4C14.4 59.2 14.6 60.1 14.9 60.9" +
    "C15.2 61.8 15.6 62.6 15.9 63.5C16.3 64.3 16.8 65.6 17.0 66.0L47.0 66.0" +
    "C46.4 65.6 44.5 64.3 43.3 63.5C42.1 62.6 40.9 61.8 39.8 60.9C38.8 60.1 37.8 59.2 36.9 58.4" +
    "C36.1 57.6 35.3 56.7 34.8 55.9C34.2 55.0 33.8 54.2 33.6 53.3C33.4 52.5 33.4 51.7 33.5 50.8" +
    "C33.6 50.0 34.0 49.1 34.4 48.3C34.9 47.4 35.5 46.6 36.2 45.8C36.9 44.9 37.8 44.1 38.5 43.2" +
    "C39.2 42.4 39.9 41.5 40.3 40.7C40.7 39.8 40.9 39.0 40.9 38.2C40.8 37.3 40.5 36.5 40.2 35.6" +
    "C39.8 34.8 39.2 33.9 38.7 33.1C38.2 32.2 37.6 31.4 37.2 30.6C36.8 29.7 36.5 28.9 36.3 28.0" +
    "C36.2 27.2 36.2 25.9 36.2 25.5Z"

private const val ROAD_LINE_PATH =
    "M35.3 35.6C35.4 36.0 35.7 37.3 35.6 38.2C35.5 39.0 35.1 39.8 34.5 40.7" +
    "C34.0 41.5 33.1 42.4 32.2 43.2C31.3 44.1 30.2 44.9 29.3 45.8C28.4 46.6 27.5 47.4 26.8 48.3" +
    "C26.1 49.1 25.5 50.0 25.1 50.8C24.7 51.7 24.4 52.5 24.3 53.3C24.2 54.2 24.3 55.0 24.5 55.9" +
    "C24.7 56.7 25.1 57.6 25.6 58.4C26.1 59.2 26.7 60.1 27.4 60.9C28.0 61.8 28.8 62.6 29.6 63.5" +
    "C30.4 64.3 31.6 65.6 32.0 66.0"

/** El color de marca es fijo: el logo es el mismo en claro y en oscuro. */
private val LogoPurple = Color(0xFF6200EE)

private fun parsePath(data: String): Path = PathParser().parsePathString(data).toPath()

/**
 * Logo de AccessPath: persona de brazos abiertos cuyo cuerpo es un camino. La
 * linea discontinua del camino solo se dibuja desde 48 dp, como en la web. Es
 * decorativo: el nombre de la app va siempre al lado en texto.
 */
@Composable
fun AppLogo(size: Dp, modifier: Modifier = Modifier) {
    val arms = remember { parsePath(ARMS_PATH) }
    val body = remember { parsePath(BODY_PATH) }
    val roadLine = remember { parsePath(ROAD_LINE_PATH) }
    val frame = remember {
        Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(Offset.Zero, Size(LOGO_VIEWPORT, LOGO_VIEWPORT)),
                    cornerRadius = CornerRadius(LOGO_CORNER, LOGO_CORNER)
                )
            )
        }
    }
    val showRoadLine = size >= 48.dp

    Canvas(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics {}
    ) {
        scale(scale = this.size.width / LOGO_VIEWPORT, pivot = Offset.Zero) {
            drawPath(frame, LogoPurple)
            clipPath(frame) {
                drawCircle(color = Color.White, radius = 5.3f, center = Offset(32f, 12f))
                drawPath(
                    path = arms,
                    color = Color.White,
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
                drawPath(body, Color.White)
                if (showRoadLine) {
                    drawPath(
                        path = roadLine,
                        color = LogoPurple,
                        style = Stroke(
                            width = 1.9f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.6f, 3.4f))
                        )
                    )
                }
            }
        }
    }
}
