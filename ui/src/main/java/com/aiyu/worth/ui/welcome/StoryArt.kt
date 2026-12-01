package com.aiyu.worth.ui.welcome

import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.ShapeIcon
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.MoneyTones
import com.aiyu.worth.ui.theme.Tone
import com.aiyu.worth.ui.theme.ToneKey
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The animated scene of each welcome page. [play] runs 0..1 once when the page opens; [loop] repeats for ambient
 * motion. Both are fixed (1 and 0) with reduced motion, which leaves a complete still picture.
 */
@Composable
internal fun StoryArt(page: Int, play: Float, loop: Float, size: Dp) {
    when (page) {
        0 -> VanishingSalary(play, loop, size)
        1 -> EmiBite(play, size)
        2 -> RunOutDate(play, loop, size)
        else -> OnlyYou(play, loop, size)
    }
}

/** Days 1 to 20: the salary ring drains while small spends pop out around it. */
@Composable
private fun VanishingSalary(play: Float, loop: Float, size: Dp) {
    val c = MaterialTheme.colorScheme
    val drain = play.segment(0.1f, 1f)
    val ring = lerp(c.primary, c.error, drain)
    Canvas(Modifier.size(size * 0.58f)) {
        val stroke = Stroke(14.dp.toPx(), cap = StrokeCap.Round)
        val inset = stroke.width / 2
        val area = Size(this.size.width - stroke.width, this.size.height - stroke.width)
        drawArc(c.surfaceContainerHighest, 0f, 360f, false, Offset(inset, inset), area, style = stroke)
        drawArc(ring, -90f, 360f * (1f - 0.94f * drain), false, Offset(inset, inset), area, style = stroke)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.Payments, null, Modifier.size(size * 0.14f), tint = ring)
        Text(
            stringResource(R.string.onboarding_day, 1 + (19 * drain).roundToInt()),
            style = MaterialTheme.typography.titleLarge,
            color = c.onSurface,
        )
    }
    val spends = listOf(
        Triple(Icons.Rounded.Restaurant, ToneKey.ORANGE.tone, -140.0),
        Triple(Icons.Rounded.ShoppingBag, ToneKey.PINK.tone, -40.0),
        Triple(Icons.Rounded.LocalGasStation, ToneKey.TEAL.tone, 40.0),
        Triple(Icons.Rounded.Receipt, ToneKey.PURPLE.tone, 140.0),
    )
    spends.forEachIndexed { i, (icon, tone, degrees) ->
        val out = play.segment(0.15f + i * 0.17f, 0.45f + i * 0.17f, EaseOutBack)
        val bob = sin((loop + i * 0.25) * 2 * PI).toFloat()
        val radians = degrees * PI / 180
        val reach = size * (0.42f * out)
        Satellite(
            icon, tone, size * 0.17f,
            Modifier
                .offset(reach * cos(radians).toFloat(), reach * sin(radians).toFloat() + 4.dp * bob)
                .graphicsLayer { scaleX = out.coerceAtLeast(0f); scaleY = scaleX; alpha = out.coerceIn(0f, 1f) },
        )
    }
}

@Composable
private fun Satellite(icon: ImageVector, tone: Tone, size: Dp, modifier: Modifier) {
    ShapeIcon(icon, MaterialShapes.Cookie9Sided, tone.container, tone.onContainer, modifier, size = size, iconSize = size * 0.5f)
}

/** EMIs take their share first; what is left of the salary is yours. */
@Composable
private fun EmiBite(play: Float, size: Dp) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.size(size * 0.82f), verticalArrangement = Arrangement.spacedBy(Dimens.md, Alignment.CenterVertically)) {
        BarRow(Icons.Rounded.Home, R.string.onboarding_emi_home, 0.46f, MoneyTones.emi.accent, play.segment(0f, 0.4f))
        BarRow(Icons.Rounded.DirectionsCar, R.string.onboarding_emi_car, 0.22f, MoneyTones.emi.accent, play.segment(0.2f, 0.6f))
        Box(Modifier.fillMaxWidth().height(2.dp).background(c.outlineVariant))
        BarRow(Icons.Rounded.Wallet, R.string.onboarding_emi_yours, 0.32f, MoneyTones.income.accent, play.segment(0.55f, 1f, EaseOutBack))
    }
}

@Composable
private fun BarRow(icon: ImageVector, label: Int, share: Float, color: Color, progress: Float) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.riseIn(progress), verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.sm), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), tint = color)
            Text(stringResource(label), style = MaterialTheme.typography.titleSmall, color = c.onSurface)
        }
        Box(Modifier.fillMaxWidth().height(16.dp).clip(CircleShape).background(c.surfaceContainerHighest)) {
            Box(Modifier.fillMaxWidth((share * progress).coerceIn(0f, 1f)).height(16.dp).clip(CircleShape).background(color))
        }
    }
}

/** The spend line climbs, its projection crosses the budget line, and the warning pill drops in. */
@Composable
private fun RunOutDate(play: Float, loop: Float, size: Dp) {
    val c = MaterialTheme.colorScheme
    val spent = play.segment(0f, 0.55f, LinearEasing)
    val ahead = play.segment(0.55f, 0.82f, LinearEasing)
    val pill = play.segment(0.82f, 1f, EaseOutBack)
    Canvas(Modifier.size(size * 0.76f, size * 0.52f)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 6.dp.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 8.dp.toPx()))
        val budgetY = h * 0.28f
        drawLine(c.outline, Offset(0f, budgetY), Offset(w, budgetY), stroke / 3, pathEffect = dash)
        drawLine(c.outlineVariant, Offset(0f, h), Offset(w, h), stroke / 3)

        val line = Path().apply {
            moveTo(0f, h)
            lineTo(w * 0.14f, h * 0.84f)
            lineTo(w * 0.24f, h * 0.82f)
            lineTo(w * 0.38f, h * 0.60f)
            lineTo(w * 0.52f, h * 0.52f)
        }
        val drawn = Path()
        PathMeasure().apply { setPath(line, false) }.let { it.getSegment(0f, it.length * spent, drawn, true) }
        drawPath(drawn, c.primary, style = Stroke(stroke, cap = StrokeCap.Round))

        if (ahead > 0f) {
            val from = Offset(w * 0.52f, h * 0.52f)
            val to = Offset(w * 0.98f, h * 0.02f)
            drawLine(c.error, from, from + (to - from) * ahead, stroke * 0.7f, StrokeCap.Round, pathEffect = dash)
        }
        // Where the projection meets the budget: the day the money runs out.
        val cross = Offset(w * 0.52f + w * 0.46f * ((0.52f - 0.28f) / 0.50f), budgetY)
        if (ahead >= (0.52f - 0.28f) / 0.50f) {
            drawCircle(c.error, stroke * (1.2f + 2f * loop), cross, alpha = (1f - loop) * 0.5f)
            drawCircle(c.error, stroke * 1.1f, cross)
        }
    }
    Row(
        Modifier
            .offset(y = size * 0.34f)
            .graphicsLayer { scaleX = pill.coerceAtLeast(0f); scaleY = scaleX; alpha = pill.coerceIn(0f, 1f) }
            .clip(CircleShape)
            .background(c.errorContainer)
            .padding(horizontal = Dimens.lg, vertical = Dimens.sm),
        horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Warning, null, Modifier.size(18.dp), tint = c.onErrorContainer)
        Text(stringResource(R.string.onboarding_limit_pill), style = MaterialTheme.typography.labelLarge, color = c.onErrorContainer)
    }
}

/** A fingerprint in the middle of rings that keep rippling out. */
@Composable
private fun OnlyYou(play: Float, loop: Float, size: Dp) {
    val c = MaterialTheme.colorScheme
    val pop = play.segment(0f, 0.45f, EaseOutBack)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            repeat(3) { ring ->
                val t = (loop + ring / 3f) % 1f
                drawCircle(
                    c.primary,
                    radius = this.size.minDimension * (0.2f + 0.24f * t),
                    alpha = (1f - t) * 0.45f * play.segment(0.3f, 0.8f),
                    style = Stroke(2.dp.toPx()),
                )
            }
        }
        ShapeIcon(
            Icons.Rounded.Fingerprint,
            MaterialShapes.Cookie12Sided,
            c.primary,
            c.onPrimary,
            Modifier.graphicsLayer { scaleX = pop.coerceAtLeast(0f); scaleY = scaleX },
            size = size * 0.42f,
            iconSize = size * 0.24f,
        )
    }
}
