package com.aiyu.worth.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph

/**
 * The Worth mark: a scalloped coin (`MaterialShapes.Cookie12Sided`) with a W drawn as one rounded stroke.
 * [morph] 0 = circle, 1 = cookie, so the landing screen can animate the coin into shape (M3).
 */
@Composable
fun WorthMark(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    morph: Float = 1f,
    coin: Color = MaterialTheme.colorScheme.primaryContainer,
    glyph: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    val shapeMorph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie12Sided) }
    Canvas(modifier.size(size).clip(MorphShape(shapeMorph, morph))) {
        drawRect(coin)
        // W on a 0..1 grid, same proportions as the launcher icon.
        val w = this.size.width
        val path = Path().apply {
            moveTo(0.26f * w, 0.30f * w)
            lineTo(0.38f * w, 0.70f * w)
            lineTo(0.50f * w, 0.42f * w)
            lineTo(0.62f * w, 0.70f * w)
            lineTo(0.74f * w, 0.30f * w)
        }
        drawPath(path, glyph, style = Stroke(width = 0.085f * w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

