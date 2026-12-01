package com.aiyu.worth.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.DisposableEffect
import android.app.Dialog
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.money.EmiState
import com.aiyu.worth.core.money.MonthKey
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.Tone
import com.aiyu.worth.ui.theme.ToneKey
import com.aiyu.worth.ui.theme.rememberReducedMotion
import com.aiyu.worth.ui.theme.tabular
import com.aiyu.worth.ui.util.LocalMoney
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Grouped list rows: 16dp outer corners on the ends, 4dp inner corners (04-DESIGN-SYSTEM.md §4). */
fun groupedShape(index: Int, count: Int): RoundedCornerShape {
    val outer = Dimens.lg
    val inner = Dimens.xs
    val top = if (index == 0) outer else inner
    val bottom = if (index == count - 1) outer else inner
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    // The action drops under the title when both do not fit one line, so the title never breaks mid-word.
    FlowRow(
        modifier.fillMaxWidth().padding(top = Dimens.lg, bottom = Dimens.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = Dimens.xs))
        action?.invoke()
    }
}

/**
 * Figures side by side at one height, or stacked when the screen is too narrow for that: under 300 dp of width per unit
 * of font scale (04-DESIGN-SYSTEM.md §7a). Give each figure the [content] modifier.
 */
@Composable
fun FigureGroup(modifier: Modifier = Modifier, content: @Composable (item: Modifier) -> Unit) {
    val screen = LocalConfiguration.current
    val gap = Arrangement.spacedBy(Dimens.sm)
    if (screen.screenWidthDp / screen.fontScale < 300f) {
        Column(modifier.fillMaxWidth(), verticalArrangement = gap) { content(Modifier.fillMaxWidth()) }
    } else {
        Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = gap) { content(Modifier.weight(1f).fillMaxHeight()) }
    }
}

/** Icon in a cookie shape with a fixed tone (category, loan, income). */
@Composable
fun ToneIcon(icon: ImageVector, tone: ToneKey, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val t = tone.tone
    ShapeIcon(icon, MaterialShapes.Cookie9Sided, t.container, t.onContainer, modifier, size = size, iconSize = size * 0.5f)
}

/**
 * Amount in the current currency, tabular figures. Counts up to a new value with the expressive effects spring;
 * shows the exact value once settled (floats are not exact for large paise values).
 */
@Composable
fun MoneyText(
    minor: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
    exact: Boolean = false,
    animate: Boolean = true,
) {
    val money = LocalMoney.current
    val reduced = rememberReducedMotion()
    val anim = remember { Animatable(if (animate && !reduced) 0f else minor.toFloat()) }
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    LaunchedEffect(minor) { if (animate && !reduced) anim.animateTo(minor.toFloat(), spec) else anim.snapTo(minor.toFloat()) }
    val shown = if (anim.isRunning) anim.value.toLong() else minor
    // Shrinks instead of wrapping or colliding: large amounts must fit narrow screens and large fonts.
    Text(
        if (exact) money.exact(shown) else money.whole(shown), modifier, style = style.tabular(), color = color, maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
    )
}

/** `‹ November 2026 ›` pill. */
@Composable
fun MonthSwitcher(month: MonthKey, onChange: (MonthKey) -> Unit, modifier: Modifier = Modifier) {
    // Short month name when width in text units is tight, so the screen title beside it stays readable.
    val roomy = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale >= 360
    val label = remember(month, roomy) { month.yearMonth.format(DateTimeFormatter.ofPattern(if (roomy) "MMMM yyyy" else "MMM yyyy")) }
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange(month - 1) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.cd_previous_month))
            }
            Text(label, style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = { onChange(month + 1) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.cd_next_month))
            }
        }
    }
}

/** Paid / due / overdue / upcoming as icon-free text chip with a tone (state is in the words, not only the color). */
@Composable
fun EmiStateChip(state: EmiState, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val (bg, fg, label) = when (state) {
        EmiState.PAID -> Triple(c.secondaryContainer, c.onSecondaryContainer, R.string.emi_state_paid)
        EmiState.DUE -> Triple(c.tertiaryContainer, c.onTertiaryContainer, R.string.emi_state_due)
        EmiState.OVERDUE -> Triple(c.errorContainer, c.onErrorContainer, R.string.emi_state_overdue)
        EmiState.UPCOMING -> Triple(c.surfaceContainerHighest, c.onSurfaceVariant, R.string.emi_state_upcoming)
    }
    Text(
        stringResource(label),
        style = MaterialTheme.typography.labelMedium,
        color = fg,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.background(bg, CircleShape).padding(horizontal = Dimens.sm, vertical = Dimens.xxs),
    )
}

@Composable
fun EmptyState(icon: ImageVector, tone: ToneKey, title: String, body: String, action: String?, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(Dimens.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.md),
    ) {
        ToneIcon(icon, tone, size = 88.dp)
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) FilledTonalButton(onClick = onAction) { Text(action) }
    }
}

/** A colored dot + label + value line used in chart legends and tiles. */
@Composable
fun LegendRow(color: Color, label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = Dimens.xs), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.size(Dimens.sm))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium.tabular())
    }
}

/**
 * One directly labelled part of a whole (04-DESIGN-SYSTEM.md §8): tone icon, label, signed amount and its share.
 * The icon and the words carry the meaning; the tone only matches the bar segment above it.
 */
@Composable
fun BreakdownRow(icon: ImageVector, tone: Tone, label: String, value: String, share: Float?, modifier: Modifier = Modifier, valueColor: Color = Color.Unspecified) {
    Row(modifier.fillMaxWidth().heightIn(min = Dimens.minTouch).padding(vertical = Dimens.xs), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).background(tone.container, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tone.onContainer, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(Dimens.md))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(end = Dimens.sm))
        Column(horizontalAlignment = Alignment.End) {
            Text(value, style = MaterialTheme.typography.titleMedium.tabular(), color = valueColor)
            if (share != null) Text(
                stringResource(R.string.common_percent, kotlin.math.round(share * 100).toInt()),
                style = MaterialTheme.typography.labelMedium.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

val shortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
val mediumDate: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

/**
 * Shows a platform dialog (date / time picker) and closes it with the screen that opened it. It lives in its own
 * window, so without this it would stay on top of the lock screen (D28).
 */
@Composable
fun rememberDialogPresenter(): (Dialog) -> Unit {
    val open = remember { arrayOfNulls<Dialog>(1) }
    DisposableEffect(Unit) { onDispose { open[0]?.dismiss() } }
    return remember { { dialog -> open[0] = dialog; dialog.show() } }
}

/** The label for committed money: "EMIs" until subscriptions are part of the figure. */
@Composable
fun committedLabel(subscriptions: Long): String = stringResource(if (subscriptions > 0) R.string.money_committed else R.string.money_emis)

/** Screen-reader summary of the month or cycle flow bar. */
@Composable
fun flowSummary(income: String, committed: String, spent: String, left: String, subscriptions: Long): String =
    stringResource(if (subscriptions > 0) R.string.insights_flow_summary_committed else R.string.insights_flow_summary, income, committed, spent, left)
