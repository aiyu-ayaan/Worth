package com.aiyu.worth.ui.insights

import androidx.compose.foundation.layout.FlowRow
import com.aiyu.worth.ui.components.isTightWidth
import com.aiyu.worth.ui.components.flowSummary
import com.aiyu.worth.ui.components.committedLabel
import com.aiyu.worth.ui.components.LocalToday
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import com.aiyu.worth.ui.navigation.Tab
import com.aiyu.worth.ui.components.TabScrollEffects
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.money.MonthKey
import com.aiyu.worth.core.money.monthSummary
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.charts.BarGroup
import com.aiyu.worth.ui.charts.DonutChart
import com.aiyu.worth.ui.charts.GaugeChart
import com.aiyu.worth.ui.charts.GroupedBarChart
import com.aiyu.worth.ui.charts.PaceChart
import com.aiyu.worth.ui.charts.PaceLabels
import com.aiyu.worth.core.money.spendForecast
import androidx.compose.material.icons.rounded.Warning
import com.aiyu.worth.ui.charts.SplitBar
import com.aiyu.worth.ui.components.EmptyState
import com.aiyu.worth.ui.components.LocalBottomBarInsets
import com.aiyu.worth.ui.components.MoneyText
import com.aiyu.worth.ui.components.MonthSwitcher
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.components.sharedBoundsOrSelf
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.MoneyTones
import com.aiyu.worth.ui.theme.ToneKey
import com.aiyu.worth.ui.theme.tabular
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.tone
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Insights tab (05 §8): where the month stands, how fast money goes, where it went, the trend, and EMI load.
 * The only entry to Settings (D20).
 */
@Composable
fun InsightsScreen(ledger: Ledger, month: MonthKey, onMonth: (MonthKey) -> Unit, onOpenSettings: () -> Unit) {
    val money = LocalMoney.current
    val today = LocalToday.current
    val s = remember(today, ledger, month) { monthSummary(month, today, ledger.sources, ledger.entries, ledger.loans, ledger.payments, ledger.expenses, ledger.incomeOverrides, ledger.subscriptions) }
    val trend = remember(today, ledger, month) {
        (5 downTo 0).map { back ->
            val m = month - back
            val sum = monthSummary(m, today, ledger.sources, ledger.entries, ledger.loans, ledger.payments, ledger.expenses, ledger.incomeOverrides, ledger.subscriptions)
            BarGroup(m.yearMonth.format(DateTimeFormatter.ofPattern("MMM")), sum.income, sum.spent + sum.committed)
        }
    }
    val days = month.yearMonth.lengthOfMonth()
    val lastDay = when {
        MonthKey.of(today) == month -> today.dayOfMonth
        month < MonthKey.of(today) -> days
        else -> 0
    }
    // One total per elapsed day (index 0 = day 1), then the running total for the chart.
    val perDay = remember(today, ledger, month, lastDay) {
        val all = LongArray(days)
        ledger.expenses.filter { it.month == month.value }.forEach { all[LocalDate.ofEpochDay(it.spentEpochDay).dayOfMonth - 1] += it.amountMinor }
        all.take(lastDay)
    }
    val cumulative = remember(perDay) { perDay.runningReduce { a, b -> a + b } }
    val categories = remember(today, ledger) { ledger.categories.associateBy { it.id } }
    val c = MaterialTheme.colorScheme
    val bottom = LocalBottomBarInsets.current.content
    val nothing = s.income == 0L && s.spent == 0L && s.committed == 0L

    val bar = TopAppBarDefaults.pinnedScrollBehavior()
    val scroll = rememberScrollState()
    TabScrollEffects(Tab.Insights, bar, key = month.value) { animate -> if (animate) scroll.animateScrollTo(0) else scroll.scrollTo(0) }
    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.section_insights)) },
                actions = { IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, stringResource(R.string.section_settings)) } },
                scrollBehavior = bar,
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(top = padding.calculateTopPadding()).padding(horizontal = Dimens.gutter).padding(bottom = bottom + Dimens.xxl),
            verticalArrangement = Arrangement.spacedBy(Dimens.md),
        ) {
            MonthSwitcher(month, onMonth)
            if (nothing) {
                InsightCard { EmptyState(Icons.Rounded.Insights, ToneKey.AMBER, stringResource(R.string.insights_empty_title), stringResource(R.string.insights_no_data), null, {}) }
                return@Column
            }

            // 1. Where the month stands: one number, one bar.
            InsightCard(Modifier.sharedBoundsOrSelf(SharedKeys.MONTH_HERO, MaterialTheme.shapes.extraLarge)) {
                val over = s.left < 0
                Text(stringResource(if (over) R.string.insights_over else R.string.insights_left), style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
                MoneyText(if (over) -s.left else s.left, style = MaterialTheme.typography.displaySmallEmphasized, color = if (over) c.error else c.primary)
                Text(stringResource(R.string.insights_of_income, money.whole(s.income)), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                Spacer(Modifier.height(Dimens.sm))
                val emi = MoneyTones.emi.accent
                val spend = MoneyTones.spend.accent
                SplitBar(
                    listOf(s.committed to emi, s.spent to spend, s.left.coerceAtLeast(0) to c.primary),
                    flowSummary(money.whole(s.income), money.whole(s.committed), money.whole(s.spent), money.whole(s.left), s.subscriptions),
                )
                FlowRow(maxItemsInEachRow = if (isTightWidth()) 1 else 3, modifier = Modifier.fillMaxWidth().padding(top = Dimens.sm), horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                    val base = s.income.coerceAtLeast(1)
                    Stat(emi, committedLabel(s.subscriptions), money.whole(s.committed), (s.committed * 100 / base).toInt(), Modifier.weight(1f))
                    Stat(spend, stringResource(R.string.money_spent), money.whole(s.spent), (s.spent * 100 / base).toInt(), Modifier.weight(1f))
                    Stat(c.primary, stringResource(R.string.money_left), money.whole(s.left.coerceAtLeast(0)), (s.left.coerceAtLeast(0) * 100 / base).toInt(), Modifier.weight(1f))
                }
            }

            // 2. Will it last? Burn-up against the spending budget with a daily-average projection (D24).
            if (lastDay > 0) InsightCard {
                val budget = (s.income - s.committed).coerceAtLeast(0)
                val f = remember(perDay, budget) { spendForecast(perDay, days, budget) }
                val current = MonthKey.of(today) == month
                val dayFmt = remember { DateTimeFormatter.ofPattern("d MMM") }
                val tipPace = stringResource(R.string.chart_tip_pace)
                fun dayLabel(d: Int) = month.yearMonth.atDay(d).format(dayFmt)
                Text(stringResource(R.string.insights_pace), style = MaterialTheme.typography.titleMedium)
                val headline = when {
                    !current -> stringResource(R.string.insights_pace_past, money.whole(f.spentSoFar), money.whole(budget))
                    !f.reliable -> stringResource(R.string.insights_pace_early)
                    f.runsOutDay != null -> stringResource(R.string.insights_pace_runs_out, money.whole(f.dailyAverage), dayLabel(f.runsOutDay!!))
                    else -> stringResource(R.string.insights_pace_lasts, money.whole(f.dailyAverage), money.whole(f.projectedLeft))
                }
                val warn = current && f.reliable && f.runsOutDay != null
                Row(Modifier.padding(top = Dimens.xs), verticalAlignment = Alignment.Top) {
                    if (warn) Icon(Icons.Rounded.Warning, null, tint = c.error, modifier = Modifier.padding(end = Dimens.xs).size(18.dp))
                    Text(headline, style = MaterialTheme.typography.bodyMedium, color = if (warn) c.error else c.onSurfaceVariant)
                }
                Spacer(Modifier.height(Dimens.md))
                val showProjection = current && f.reliable
                PaceChart(
                    cumulative, days, budget,
                    projected = if (showProjection) f.projected else null,
                    runsOutDay = if (current && !f.reliable) null else f.runsOutDay,
                    color = MoneyTones.spend.accent, budgetColor = c.primary,
                    labels = PaceLabels(
                        budget = stringResource(R.string.insights_pace_budget, money.short(budget)),
                        start = dayLabel(1),
                        today = if (current) stringResource(R.string.insights_today) else null,
                        end = dayLabel(days),
                    ),
                    summary = stringResource(R.string.insights_pace_summary, money.whole(f.spentSoFar), money.whole(budget), money.whole(f.projected)),
                    tooltip = { i -> tipPace.format(dayLabel(i + 1), money.whole(cumulative[i])) },
                )
                FlowRow(maxItemsInEachRow = if (isTightWidth()) 1 else 3, modifier = Modifier.fillMaxWidth().padding(top = Dimens.md), horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                    Figure(stringResource(R.string.insights_spent_so_far), money.whole(f.spentSoFar), Modifier.weight(1f))
                    Figure(stringResource(R.string.insights_per_day), money.whole(f.dailyAverage), Modifier.weight(1f))
                    Figure(stringResource(R.string.insights_month_end), if (showProjection || !current) money.whole(f.projected) else "—", Modifier.weight(1f))
                }
                Row(Modifier.padding(top = Dimens.sm), horizontalArrangement = Arrangement.spacedBy(Dimens.lg)) {
                    Key(MoneyTones.spend.accent, stringResource(R.string.insights_pace_you))
                    if (showProjection) Key(MoneyTones.spend.accent.copy(alpha = 0.7f), stringResource(R.string.insights_pace_projection), dashed = true)
                    Key(c.primary, stringResource(R.string.insights_pace_budget_key), dashed = true)
                }
                Text(stringResource(R.string.chart_hint), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = Dimens.xs))
            }

            // 3. Where it went.
            if (s.byCategory.isNotEmpty()) InsightCard {
                Text(stringResource(R.string.insights_categories), style = MaterialTheme.typography.titleMedium)
                val top = s.byCategory.take(5)
                val rest = s.byCategory.drop(5).sumOf { it.second }
                val slices: List<Pair<Long, Color>> = top.map { (id, v) -> v to (categories[id]?.tone?.tone?.accent ?: c.outline) } +
                    (if (rest > 0) listOf(rest to c.outline) else emptyList())
                Box(Modifier.fillMaxWidth().padding(vertical = Dimens.md), contentAlignment = Alignment.Center) {
                    DonutChart(slices, stringResource(R.string.insights_categories_summary, categories[top[0].first]?.name ?: "", money.whole(top[0].second)), size = 184.dp, thickness = 26.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            MoneyText(s.spent, style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.money_spent), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                        }
                    }
                }
                top.forEach { (id, v) ->
                    val cat = categories[id] ?: return@forEach
                    val pct = (v * 100 / s.spent.coerceAtLeast(1)).toInt()
                    Row(Modifier.fillMaxWidth().padding(vertical = Dimens.xs), verticalAlignment = Alignment.CenterVertically) {
                        ToneIcon(cat.icon, cat.tone, size = 36.dp)
                        Spacer(Modifier.width(Dimens.md))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(cat.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Text("$pct%", style = MaterialTheme.typography.labelLarge.tabular(), color = c.onSurfaceVariant)
                                Spacer(Modifier.width(Dimens.md))
                                Text(money.whole(v), style = MaterialTheme.typography.bodyLarge.tabular())
                            }
                            LinearProgressIndicator(progress = { pct / 100f }, color = cat.tone.tone.accent, trackColor = c.surfaceContainerHighest, gapSize = 0.dp, drawStopIndicator = {}, modifier = Modifier.fillMaxWidth().padding(top = Dimens.xs))
                        }
                    }
                }
            }

            // 4. Six-month trend.
            InsightCard {
                val tipMonth = stringResource(R.string.chart_tip_month)
                Text(stringResource(R.string.insights_trend), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.insights_trend_hint), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                Spacer(Modifier.height(Dimens.sm))
                GroupedBarChart(trend, MoneyTones.income.accent, MoneyTones.spend.accent, stringResource(R.string.insights_trend_summary), height = 180.dp, scaleLabel = { money.short(it) }, tooltip = { i -> trend[i].let { g -> tipMonth.format(g.label, money.whole(g.a), money.whole(g.b)) } })
                Row(Modifier.fillMaxWidth().padding(top = Dimens.xs)) {
                    trend.forEachIndexed { i, g ->
                        Text(g.label, style = if (i == trend.lastIndex) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
                            color = if (i == trend.lastIndex) c.onSurface else c.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    }
                }
                Row(Modifier.padding(top = Dimens.sm), horizontalArrangement = Arrangement.spacedBy(Dimens.lg)) {
                    Key(MoneyTones.income.accent, stringResource(R.string.money_income))
                    Key(MoneyTones.spend.accent, stringResource(R.string.insights_spend))
                }
                // Exact figures for the selected month; the bars give the shape, these give the numbers.
                val sel = trend.last()
                val diff = sel.a - sel.b
                FlowRow(maxItemsInEachRow = if (isTightWidth()) 1 else 3, modifier = Modifier.fillMaxWidth().padding(top = Dimens.md), horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                    Figure(stringResource(R.string.money_income), money.whole(sel.a), Modifier.weight(1f))
                    Figure(stringResource(R.string.insights_spend), money.whole(sel.b), Modifier.weight(1f))
                    Figure(stringResource(if (diff >= 0) R.string.insights_saved else R.string.insights_overspent), (if (diff >= 0) "+" else "−") + money.whole(kotlin.math.abs(diff)), Modifier.weight(1f))
                }
            }

            // 5. EMI load.
            if (s.income > 0 && s.emiDue > 0) InsightCard {
                val ratio = (s.emiDue * 100 / s.income).toInt()
                val high = ratio >= 50
                Text(stringResource(R.string.insights_emi_load), style = MaterialTheme.typography.titleMedium)
                Box(Modifier.fillMaxWidth().padding(top = Dimens.md), contentAlignment = Alignment.BottomCenter) {
                    GaugeChart(ratio / 100f, if (high) c.error else MoneyTones.emi.accent, stringResource(R.string.insights_emi_ratio, ratio), size = 200.dp)
                    Text("$ratio%", style = MaterialTheme.typography.headlineMediumEmphasized.tabular(), color = if (high) c.error else c.onSurface)
                }
                Text(stringResource(R.string.insights_emi_ratio, ratio), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth().padding(top = Dimens.md), textAlign = TextAlign.Center)
                Text(stringResource(if (high) R.string.insights_emi_ratio_high else R.string.insights_emi_ratio_ok), style = MaterialTheme.typography.bodyMedium,
                    color = if (high) c.error else c.onSurfaceVariant, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun InsightCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.extraLarge, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.xl)) { content() }
    }
}

/** Label over a tabular value, in text ink. */
@Composable
private fun Figure(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleMedium.tabular(), maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = MaterialTheme.typography.titleMedium.fontSize))
    }
}

/** Dot + label above value + percent: one segment of the split bar. */
@Composable
private fun Stat(color: Color, label: String, value: String, percent: Int, modifier: Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Spacer(Modifier.width(Dimens.xs))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = MaterialTheme.typography.titleSmall.tabular(), maxLines = 1)
        Text("$percent%", style = MaterialTheme.typography.labelSmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Key(color: Color, label: String, dashed: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (dashed) Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { repeat(3) { Box(Modifier.size(5.dp, 3.dp).background(color, CircleShape)) } }
        else Box(Modifier.size(width = 16.dp, height = 3.dp).background(color, CircleShape))
        Spacer(Modifier.width(Dimens.xs))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
