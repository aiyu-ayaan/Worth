package com.aiyu.worth.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The Worth mark "Keep" (D27): a coin settling into a cupped pocket. Geometry on a 256 grid, same as
 * `development/brand/logo/keep.py` and the launcher icon. [drop] 0 = coin above the pocket, 1 = settled;
 * values past 1 are allowed so an overshoot easing can push the coin in and back.
 */
@Composable
fun WorthMark(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    drop: Float = 1f,
    pocket: Color = MaterialTheme.colorScheme.primary,
    coin: Color = MaterialTheme.colorScheme.tertiary,
) {
    Canvas(modifier.size(size)) {
        scale(this.size.width / GRID, pivot = Offset.Zero) {
            val cup = Path().apply {
                moveTo(38f, 106f)
                lineTo(68f, 106f)
                arcTo(Rect(Offset(128f, 106f), 60f), 180f, -180f, false)
                lineTo(218f, 106f)
                arcTo(Rect(Offset(128f, 106f), 90f), 0f, 180f, false)
                close()
            }
            drawPath(cup, pocket)
            translate(top = (drop - 1f) * COIN_FALL) {
                drawCircle(coin, radius = 46f, center = Offset(128f, 106f), alpha = drop.coerceIn(0f, 1f))
            }
        }
    }
}

private const val GRID = 256f
private const val COIN_FALL = 96f
