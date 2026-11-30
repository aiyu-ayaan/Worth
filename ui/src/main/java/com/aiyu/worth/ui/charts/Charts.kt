package com.aiyu.worth.ui.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aiyu.worth.ui.theme.rememberReducedMotion
import kotlin.math.abs
import kotlin.math.max

/** 0 → 1 draw-in progress; restarts when [key] changes; instant with reduced motion (04-DESIGN-SYSTEM.md §5). */
@Composable
private fun rememberDrawIn(key: Any?): Float {
    val reduced = rememberReducedMotion()
    val p = remember { Animatable(if (reduced) 1f else 0f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(key) {
        if (reduced) p.snapTo(1f) else { p.snapTo(0f); p.animateTo(1f, spec) }
    }
    // Spatial springs overshoot past 1; charts index by progress, so clamp.
    return p.value.coerceIn(0f, 1f)
}

data class WaterfallStep(val value: Long, val color: Color, val isTotal: Boolean)

/**
 * Income → −EMIs → −spent → left. Totals rise from the baseline, deltas float from the running total;
 * the bars step in one after another. [summary] is read by TalkBack.
 */
@Composable
fun WaterfallChart(steps: List<WaterfallStep>, summary: String, modifier: Modifier = Modifier, height: Dp = 160.dp) {
    val progress = rememberDrawIn(steps)
    val axis = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = summary }) {
        if (steps.isEmpty()) return@Canvas
        var running = 0L
        val tops = steps.map { s ->
            val from = if (s.isTotal) 0L else running
            val to = if (s.isTotal) s.value else running + s.value
            running = to
            from to to
        }
        val maxV = max(1L, tops.maxOf { max(abs(it.first), abs(it.second)) })
        val minV = tops.minOf { minOf(it.first, it.second) }.coerceAtMost(0)
        val range = (maxV - minV).toFloat()
        val gap = 16.dp.toPx()
        val w = (size.width - gap * (steps.size - 1)) / steps.size
        fun y(v: Long) = size.height * (1f - (v - minV) / range)
        drawLine(axis, Offset(0f, y(0)), Offset(size.width, y(0)), 1.dp.toPx())
        steps.forEachIndexed { i, s ->
            val local = ((progress * steps.size) - i).coerceIn(0f, 1f)
            if (local <= 0f) return@forEachIndexed
            val (a, b) = tops[i]
            val top = y(maxOf(a, b))
            val bottom = y(minOf(a, b))
            val h = (bottom - top) * local
            val x = i * (w + gap)
            drawRoundRect(s.color, Offset(x, if (b >= a) bottom - h else top), Size(w, h.coerceAtLeast(2.dp.toPx())), CornerRadius(8.dp.toPx()))
            if (i < steps.size - 1) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                drawLine(axis, Offset(x + w, y(b)), Offset(x + w + gap, y(b)), 1.dp.toPx(), pathEffect = dash)
            }
        }
    }
}

/** Donut, slices sweep in clockwise. Values must be ≥ 0. */
@Composable
fun DonutChart(values: List<Pair<Long, Color>>, summary: String, modifier: Modifier = Modifier, size: Dp = 160.dp, thickness: Dp = 22.dp) {
    val progress = rememberDrawIn(values.map { it.first })
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.size(size).semantics { contentDescription = summary }) {
        val stroke = thickness.toPx()
        val inset = stroke / 2
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
        val total = values.sumOf { it.first }.toFloat()
        if (total <= 0f) return@Canvas
        var start = -90f
        val gapDeg = if (values.size > 1) 2f else 0f
        values.forEach { (v, color) ->
            val sweep = 360f * v / total * progress
            if (sweep > gapDeg) drawArc(color, start + gapDeg / 2, sweep - gapDeg, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
            start += sweep
        }
    }
}

data class BarGroup(val label: String, val a: Long, val b: Long)

/** Grouped bars (income vs spend per month), growing from the baseline. */
@Composable
fun GroupedBarChart(groups: List<BarGroup>, colorA: Color, colorB: Color, summary: String, modifier: Modifier = Modifier, height: Dp = 160.dp) {
    val progress = rememberDrawIn(groups)
    val axis = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = summary }) {
        if (groups.isEmpty()) return@Canvas
        val maxV = max(1L, groups.maxOf { max(it.a, it.b) }).toFloat()
        val slot = size.width / groups.size
        val bar = (slot * 0.28f).coerceAtMost(18.dp.toPx())
        val r = CornerRadius(bar / 2)
        drawLine(axis, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        groups.forEachIndexed { i, g ->
            val cx = slot * i + slot / 2
            listOf(g.a to colorA, g.b to colorB).forEachIndexed { j, (v, c) ->
                val h = size.height * (v / maxV) * progress
                val x = cx + (if (j == 0) -bar - 2.dp.toPx() else 2.dp.toPx())
                if (h > 0f) drawRoundRect(c, Offset(x, size.height - h), Size(bar, h), r)
            }
        }
    }
}

/** Outstanding balance over installments; [marker] = index of the last paid installment. */
@Composable
fun BalanceLineChart(points: List<Long>, marker: Int, color: Color, summary: String, modifier: Modifier = Modifier, height: Dp = 140.dp) {
    val progress = rememberDrawIn(points.size)
    val fill = color.copy(alpha = 0.16f)
    val dot = MaterialTheme.colorScheme.tertiary
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = summary }) {
        if (points.size < 2) return@Canvas
        val maxV = max(1L, points.max()).toFloat()
        val dx = size.width / (points.size - 1)
        fun pt(i: Int) = Offset(i * dx, size.height * (1f - points[i] / maxV))
        val shown = ((points.size - 1) * progress).toInt().coerceIn(1, points.size - 1)
        val line = Path().apply { moveTo(pt(0).x, pt(0).y); for (i in 1..shown) lineTo(pt(i).x, pt(i).y) }
        val area = Path().apply { addPath(line); lineTo(pt(shown).x, size.height); lineTo(0f, size.height); close() }
        drawPath(area, fill)
        drawPath(line, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        if (marker in 0..shown) drawCircle(dot, 6.dp.toPx(), pt(marker))
    }
}
