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

/** Donut with rounded, gapped slices that sweep in clockwise; [center] draws inside the hole (total, label). */
@Composable
fun DonutChart(
    values: List<Pair<Long, Color>>,
    summary: String,
    modifier: Modifier = Modifier,
    size: Dp = 160.dp,
    thickness: Dp = 22.dp,
    center: (@Composable () -> Unit)? = null,
) {
    val progress = rememberDrawIn(values.map { it.first })
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    androidx.compose.foundation.layout.Box(modifier.size(size).semantics { contentDescription = summary }, contentAlignment = androidx.compose.ui.Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = thickness.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            val total = values.sumOf { it.first }.toFloat()
            if (total <= 0f) return@Canvas
            // Round caps eat into the next slice; leave a gap of about one cap width in degrees.
            val capDeg = if (values.count { it.first > 0 } > 1) Math.toDegrees((stroke / (arcSize.width / 2)).toDouble()).toFloat() else 0f
            var start = -90f
            values.forEach { (v, color) ->
                val sweep = 360f * v / total * progress
                val drawn = sweep - capDeg
                if (drawn > 0.5f) drawArc(color, start + capDeg / 2, drawn, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                else if (sweep > 0f && capDeg == 0f) drawArc(color, start, sweep, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                start += sweep
            }
        }
        center?.invoke()
    }
}

data class BarGroup(val label: String, val a: Long, val b: Long)

/**
 * Grouped bars (income vs spend per month), growing from the baseline. The last group is the selected month and is
 * drawn at full strength; earlier months are softer. Months without data show a faint stub so gaps read as "nothing".
 */
@Composable
fun GroupedBarChart(groups: List<BarGroup>, colorA: Color, colorB: Color, summary: String, modifier: Modifier = Modifier, height: Dp = 160.dp) {
    val progress = rememberDrawIn(groups)
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val stub = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = summary }) {
        if (groups.isEmpty()) return@Canvas
        val maxV = max(1L, groups.maxOf { max(it.a, it.b) }).toFloat() * 1.1f
        listOf(0f, 0.5f, 1f).forEach { f ->
            val gy = size.height * (1f - f / 1.1f)
            drawLine(grid, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx(), pathEffect = if (f == 0f) null else PathEffect.dashPathEffect(floatArrayOf(4f, 8f)))
        }
        val slot = size.width / groups.size
        val bar = (slot * 0.26f).coerceAtMost(16.dp.toPx())
        groups.forEachIndexed { i, g ->
            val cx = slot * i + slot / 2
            val strong = i == groups.lastIndex
            listOf(g.a to colorA, g.b to colorB).forEachIndexed { j, (v, c) ->
                val x = cx + (if (j == 0) -bar - 2.dp.toPx() else 2.dp.toPx())
                val h = size.height * (v / maxV) * progress
                if (v <= 0L) drawRoundRect(stub, Offset(x, size.height - 4.dp.toPx()), Size(bar, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
                else drawRoundRect(if (strong) c else c.copy(alpha = 0.45f), Offset(x, size.height - h), Size(bar, h), CornerRadius(bar / 2))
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

/** Income split into proportional rounded segments (EMIs | Spent | Left); grows in from the start. */
@Composable
fun SplitBar(segments: List<Pair<Long, Color>>, summary: String, modifier: Modifier = Modifier, height: Dp = 20.dp) {
    val progress = rememberDrawIn(segments.map { it.first })
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = summary }) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, size = size, cornerRadius = r)
        val total = segments.sumOf { it.first.coerceAtLeast(0) }.toFloat()
        if (total <= 0f) return@Canvas
        val gap = 3.dp.toPx()
        var x = 0f
        val visible = segments.filter { it.first > 0 }
        visible.forEachIndexed { i, (v, c) ->
            val w = (size.width - gap * (visible.size - 1)) * (v / total) * progress
            if (w > 0f) drawRoundRect(c, Offset(x, 0f), Size(w, size.height), CornerRadius(minOf(r.x, w / 2)))
            x += w + gap
        }
    }
}

/**
 * Cumulative spend through the month against a dashed straight "safe pace" line from 0 to [budget] on the last day.
 * Above the line = spending faster than the money lasts. Gridlines at 0/50/100 % of the max.
 */
@Composable
fun PaceChart(cumulative: List<Long>, daysInMonth: Int, budget: Long, color: Color, paceColor: Color, summary: String, modifier: Modifier = Modifier, height: Dp = 170.dp) {
    val progress = rememberDrawIn(cumulative)
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val fill = color.copy(alpha = 0.18f)
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = summary }) {
        val maxV = max(1L, max(budget, cumulative.maxOrNull() ?: 0L)).toFloat() * 1.08f
        fun x(day: Int) = size.width * (day.toFloat() / (daysInMonth - 1).coerceAtLeast(1))
        fun y(v: Long) = size.height * (1f - v / maxV)
        listOf(0f, 0.5f, 1f).forEach { f ->
            val gy = size.height * (1f - f / 1.08f)
            drawLine(grid, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx(), pathEffect = if (f == 0f) null else PathEffect.dashPathEffect(floatArrayOf(4f, 8f)))
        }
        if (budget > 0) drawLine(paceColor, Offset(0f, y(0)), Offset(size.width, y(budget)), 2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        if (cumulative.isEmpty()) return@Canvas
        val shown = ((cumulative.size - 1) * progress).toInt().coerceIn(0, cumulative.size - 1)
        val line = Path().apply {
            moveTo(x(0), y(cumulative[0]))
            for (i in 1..shown) { lineTo(x(i), y(cumulative[i - 1])); lineTo(x(i), y(cumulative[i])) }
        }
        val area = Path().apply { addPath(line); lineTo(x(shown), size.height); lineTo(x(0), size.height); close() }
        drawPath(area, fill)
        drawPath(line, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawCircle(color, 6.dp.toPx(), Offset(x(shown), y(cumulative[shown])))
        drawCircle(Color.White.copy(alpha = 0.9f), 2.5.dp.toPx(), Offset(x(shown), y(cumulative[shown])))
    }
}

/** Semicircle gauge 0..1 (EMI load); [mark] draws a tick at a threshold such as 0.5. */
@Composable
fun GaugeChart(fraction: Float, color: Color, summary: String, modifier: Modifier = Modifier, mark: Float = 0.5f, size: Dp = 160.dp) {
    val progress = rememberDrawIn(fraction)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val tick = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier.size(size, size / 2 + 12.dp).semantics { contentDescription = summary }) {
        val stroke = 18.dp.toPx()
        val d = this.size.width - stroke
        val tl = Offset(stroke / 2, stroke / 2)
        drawArc(track, 180f, 180f, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
        val sweep = 180f * fraction.coerceIn(0f, 1f) * progress
        if (sweep > 0.5f) drawArc(color, 180f, sweep, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
        val a = Math.toRadians(180.0 + 180.0 * mark)
        val c = Offset(this.size.width / 2, stroke / 2 + d / 2)
        val r1 = d / 2 - stroke * 0.9f
        val r2 = d / 2 + stroke * 0.9f
        drawLine(tick, Offset(c.x + (r1 * kotlin.math.cos(a)).toFloat(), c.y + (r1 * kotlin.math.sin(a)).toFloat()), Offset(c.x + (r2 * kotlin.math.cos(a)).toFloat(), c.y + (r2 * kotlin.math.sin(a)).toFloat()), 2.dp.toPx(), cap = StrokeCap.Round)
    }
}
