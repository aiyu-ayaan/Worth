package com.aiyu.worth.ui.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import kotlin.math.roundToInt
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
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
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
fun GroupedBarChart(groups: List<BarGroup>, colorA: Color, colorB: Color, summary: String, modifier: Modifier = Modifier, height: Dp = 160.dp, scaleLabel: ((Long) -> String)? = null, tooltip: ((Int) -> String)? = null) {
    val progress = rememberDrawIn(groups)
    var sel by remember(groups) { mutableStateOf<Int?>(null) }
    val tipStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.inverseOnSurface)
    val tipBg = MaterialTheme.colorScheme.inverseSurface
    val tipLine = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val stub = MaterialTheme.colorScheme.surfaceContainerHighest
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    Canvas(
        modifier.fillMaxWidth().height(height).semantics { contentDescription = summary }
            .chartSelect(groups, tooltip != null && groups.isNotEmpty(), { x, w -> (x / (w / groups.size)).toInt().coerceIn(0, groups.lastIndex) }, { sel = it }, { sel }),
    ) {
        if (groups.isEmpty()) return@Canvas
        val peak = max(1L, groups.maxOf { max(it.a, it.b) })
        val maxV = peak.toFloat() * 1.1f
        listOf(0f, 0.5f, 1f).forEach { f ->
            val gy = size.height * (1f - f / 1.1f)
            drawLine(grid, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx(), pathEffect = if (f == 0f) null else PathEffect.dashPathEffect(floatArrayOf(4f, 8f)))
            // Scale on the dashed gridlines (one axis, text ink): the bars read as amounts, not just shapes.
            if (f > 0f && scaleLabel != null) {
                val t = measurer.measure(scaleLabel((peak * f).toLong()), labelStyle)
                drawText(t, topLeft = Offset(0f, gy - t.size.height - 2.dp.toPx()))
            }
        }
        val slot = size.width / groups.size
        val bar = (slot * 0.26f).coerceAtMost(16.dp.toPx())
        groups.forEachIndexed { i, g ->
            val cx = slot * i + slot / 2
            val strong = if (sel != null) i == sel else i == groups.lastIndex
            listOf(g.a to colorA, g.b to colorB).forEachIndexed { j, (v, c) ->
                val x = cx + (if (j == 0) -bar - 2.dp.toPx() else 2.dp.toPx())
                val h = size.height * (v / maxV) * progress
                if (v <= 0L) drawRoundRect(stub, Offset(x, size.height - 4.dp.toPx()), Size(bar, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
                else drawRoundRect(if (strong) c else c.copy(alpha = 0.45f), Offset(x, size.height - h), Size(bar, h), CornerRadius(bar / 2))
            }
        }
        sel?.let { i -> if (tooltip != null) drawTooltip(measurer.measure(tooltip(i), tipStyle), slot * i + slot / 2, size.height, tipBg, tipLine) }
    }
}

/** Outstanding balance over installments; [marker] = index of the last paid installment. */
@Composable
fun BalanceLineChart(points: List<Long>, marker: Int, color: Color, summary: String, modifier: Modifier = Modifier, height: Dp = 140.dp, tooltip: ((Int) -> String)? = null) {
    val progress = rememberDrawIn(points.size)
    var sel by remember(points) { mutableStateOf<Int?>(null) }
    val measurer = rememberTextMeasurer()
    val tipStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.inverseOnSurface)
    val tipBg = MaterialTheme.colorScheme.inverseSurface
    val tipLine = MaterialTheme.colorScheme.onSurfaceVariant
    val fill = color.copy(alpha = 0.16f)
    val dot = MaterialTheme.colorScheme.tertiary
    Canvas(
        modifier.fillMaxWidth().height(height).semantics { contentDescription = summary }
            .chartSelect(points, tooltip != null && points.size >= 2, { x, w -> (x / (w / (points.size - 1))).roundToInt().coerceIn(0, points.lastIndex) }, { sel = it }, { sel }),
    ) {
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
        sel?.let { i -> if (tooltip != null) { drawTooltip(measurer.measure(tooltip(i), tipStyle), pt(i).x, size.height, tipBg, tipLine); drawCircle(color, 5.dp.toPx(), pt(i)) } }
    }
}

/**
 * Value over time with x spaced by date (not by index), so uneven updates read honestly. [todayEpoch] draws a hairline
 * (growth items project past today: the line after it is dashed). Tap / drag for the nearest point's tooltip.
 */
@Composable
fun ValueLineChart(points: List<Pair<Long, Long>>, color: Color, summary: String, modifier: Modifier = Modifier, height: Dp = 160.dp, todayEpoch: Long? = null, tooltip: ((Int) -> String)? = null) {
    val progress = rememberDrawIn(points.size)
    var sel by remember(points) { mutableStateOf<Int?>(null) }
    val measurer = rememberTextMeasurer()
    val tipStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.inverseOnSurface)
    val tipBg = MaterialTheme.colorScheme.inverseSurface
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    if (points.size < 2) return
    val d0 = points.first().first
    val span = (points.last().first - d0).coerceAtLeast(1)
    Canvas(
        modifier.fillMaxWidth().height(height).semantics { contentDescription = summary }
            .chartSelect(points, tooltip != null, { x, w -> val day = d0 + (x / w * span).toLong(); points.indices.minBy { abs(points[it].first - day) } }, { sel = it }, { sel }),
    ) {
        val top = 32.dp.toPx() // room for the tooltip
        val lo = points.minOf { it.second }
        val hi = max(lo + 1, points.maxOf { it.second })
        fun x(day: Long) = size.width * ((day - d0).toFloat() / span)
        fun y(v: Long) = top + (size.height - top) * (1f - (v - lo).toFloat() / (hi - lo)) * 0.9f
        drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        val shown = ((points.size - 1) * progress).toInt().coerceIn(1, points.size - 1)
        val splitAt = todayEpoch?.let { t -> points.indexOfLast { it.first <= t }.coerceAtLeast(0) } ?: (points.size - 1)
        val past = Path().apply { moveTo(x(points[0].first), y(points[0].second)); for (i in 1..minOf(shown, splitAt)) lineTo(x(points[i].first), y(points[i].second)) }
        val area = Path().apply { addPath(past); lineTo(x(points[minOf(shown, splitAt)].first), size.height); lineTo(x(points[0].first), size.height); close() }
        drawPath(area, color.copy(alpha = 0.15f))
        drawPath(past, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        if (shown > splitAt) {
            val future = Path().apply { moveTo(x(points[splitAt].first), y(points[splitAt].second)); for (i in splitAt + 1..shown) lineTo(x(points[i].first), y(points[i].second)) }
            drawPath(future, color.copy(alpha = 0.7f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))))
        }
        todayEpoch?.takeIf { it in d0..points.last().first }?.let { t -> drawLine(grid, Offset(x(t), top), Offset(x(t), size.height), 1.dp.toPx()) }
        val last = points[minOf(shown, splitAt)]
        drawCircle(color, 4.dp.toPx(), Offset(x(last.first), y(last.second)))
        sel?.let { i -> if (tooltip != null) { val p = Offset(x(points[i].first), y(points[i].second)); drawTooltip(measurer.measure(tooltip(i), tipStyle), p.x, size.height, tipBg, ink); drawCircle(color, 5.dp.toPx(), p) } }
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

/** Text drawn on a [PaceChart]; all in the theme's text ink, never the series color. */
/**
 * Tap or drag sideways on a chart to select the nearest data index (tooltip). Horizontal drag only, so the screen's
 * vertical scroll keeps working. Tapping the selected index again clears it. [indexAt] maps x (px) and width to an index.
 */
private fun Modifier.chartSelect(key: Any?, enabled: Boolean, indexAt: (x: Float, width: Float) -> Int?, onSelect: (Int?) -> Unit, selected: () -> Int?): Modifier =
    if (!enabled) this else this
        .pointerInput(key) { detectTapGestures { o -> val i = indexAt(o.x, size.width.toFloat()); onSelect(if (i == selected()) null else i) } }
        .pointerInput(key) {
            detectHorizontalDragGestures(
                onDragStart = { o -> onSelect(indexAt(o.x, size.width.toFloat())) },
                onHorizontalDrag = { change, _ -> onSelect(indexAt(change.position.x, size.width.toFloat())) },
            )
        }

/** Inverse-surface tooltip chip centred on [x], clamped inside the chart, plus a hairline down to the baseline. */
private fun DrawScope.drawTooltip(text: TextLayoutResult, x: Float, bottom: Float, bg: Color, line: Color) {
    drawLine(line, Offset(x, text.size.height + 12.dp.toPx()), Offset(x, bottom), 1.dp.toPx())
    val pad = 8.dp.toPx()
    val w = text.size.width + pad * 2
    val h = text.size.height + pad
    val left = (x - w / 2).coerceIn(0f, size.width - w)
    drawRoundRect(bg, Offset(left, 0f), Size(w, h), CornerRadius(h / 2))
    drawText(text, topLeft = Offset(left + pad, pad / 2))
}

data class PaceLabels(val budget: String, val start: String, val today: String?, val end: String)

/**
 * Burn-up chart: cumulative spend (solid, steps per day) up to [today] (1-based day, 0 = no days yet), then a dashed
 * projection at the current daily average to [projected] on the last day, against a horizontal [budget] ceiling.
 * [runsOutDay] draws a dotted marker where the money is gone. Single axis, recessive grid, direct labels only on the
 * budget line and the x ends (dataviz: thin marks, labels in text ink).
 */
@Composable
fun PaceChart(
    cumulative: List<Long>,
    daysInMonth: Int,
    budget: Long,
    projected: Long?,
    runsOutDay: Int?,
    color: Color,
    budgetColor: Color,
    labels: PaceLabels,
    summary: String,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
    /** Tooltip text for a 0-based day index (day 1 = 0); null disables selection. */
    tooltip: ((Int) -> String)? = null,
) {
    val progress = rememberDrawIn(cumulative)
    var sel by remember(cumulative) { mutableStateOf<Int?>(null) }
    val tipStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.inverseOnSurface)
    val tipBg = MaterialTheme.colorScheme.inverseSurface
    val c = MaterialTheme.colorScheme
    val grid = c.outlineVariant
    val ink = c.onSurfaceVariant
    val surface = c.surfaceContainerLow
    val danger = c.error
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = ink)
    Canvas(
        modifier.fillMaxWidth().height(height).semantics { contentDescription = summary }
            .chartSelect(cumulative, tooltip != null && cumulative.isNotEmpty(), { x, w -> ((x / w * daysInMonth).roundToInt()).coerceIn(1, cumulative.size) - 1 }, { sel = it }, { sel }),
    ) {
        val band = 20.dp.toPx()
        val plotH = size.height - band
        val top = max(1L, maxOf(budget, projected ?: 0L, cumulative.maxOrNull() ?: 0L)).toFloat() * 1.15f
        // Day d (1-based) sits at the end of its day slot, so day 1's spend is visible and the last day hits the edge.
        fun x(day: Int) = size.width * (day.toFloat() / daysInMonth)
        fun y(v: Long) = plotH * (1f - v / top)
        drawLine(grid, Offset(0f, plotH), Offset(size.width, plotH), 1.dp.toPx())

        // Budget ceiling + its direct label.
        if (budget > 0) {
            drawLine(budgetColor, Offset(0f, y(budget)), Offset(size.width, y(budget)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            val t = measurer.measure(labels.budget, labelStyle)
            drawText(t, topLeft = Offset(0f, y(budget) - t.size.height - 2.dp.toPx()))
        }
        val today = cumulative.size
        if (today > 0) drawLine(grid, Offset(x(today), 0f), Offset(x(today), plotH), 1.dp.toPx())
        runsOutDay?.let { d ->
            drawLine(danger, Offset(x(d), y(budget)), Offset(x(d), plotH), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 6f)), cap = StrokeCap.Round)
            drawCircle(danger, 4.dp.toPx(), Offset(x(d), y(budget)))
        }

        if (today > 0) {
            val shown = (today * progress).toInt().coerceIn(1, today)
            val line = Path().apply {
                moveTo(0f, y(0))
                for (d in 1..shown) { lineTo(x(d - 1), y(cumulative[d - 1])); lineTo(x(d), y(cumulative[d - 1])) }
            }
            val area = Path().apply { addPath(line); lineTo(x(shown), plotH); lineTo(0f, plotH); close() }
            drawPath(area, color.copy(alpha = 0.15f))
            drawPath(line, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            val end = Offset(x(shown), y(cumulative[shown - 1]))
            if (projected != null && shown == today && today < daysInMonth) {
                val p = Offset(x(daysInMonth), y(projected))
                drawLine(color.copy(alpha = 0.7f), end, p, 2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                drawCircle(surface, 5.dp.toPx(), p)
                drawCircle(color.copy(alpha = 0.7f), 4.dp.toPx(), p, style = Stroke(2.dp.toPx()))
            }
            drawCircle(surface, 6.dp.toPx(), end)
            drawCircle(color, 4.dp.toPx(), end)
        }

        // X labels: start, today, end; today wins when they would collide.
        val ly = plotH + 4.dp.toPx()
        val todayText = labels.today?.let { measurer.measure(it, labelStyle) }
        val todayLeft = todayText?.let { (x(today) - it.size.width / 2f).coerceIn(0f, size.width - it.size.width) }
        val start = measurer.measure(labels.start, labelStyle)
        val end = measurer.measure(labels.end, labelStyle)
        val gap = 8.dp.toPx()
        if (todayLeft == null || todayLeft > start.size.width + gap) drawText(start, topLeft = Offset(0f, ly))
        if (todayLeft == null || todayLeft + todayText.size.width + gap < size.width - end.size.width) drawText(end, topLeft = Offset(size.width - end.size.width, ly))
        if (todayText != null && todayLeft != null) drawText(todayText, topLeft = Offset(todayLeft, ly))
        sel?.let { i -> if (tooltip != null && i < cumulative.size) {
            val p = Offset(x(i + 1), y(cumulative[i]))
            drawTooltip(measurer.measure(tooltip(i), tipStyle), p.x, plotH, tipBg, ink)
            drawCircle(color, 5.dp.toPx(), p)
        } }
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
