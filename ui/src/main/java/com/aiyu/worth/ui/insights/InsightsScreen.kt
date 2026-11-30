package com.aiyu.worth.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.money.MonthKey
import com.aiyu.worth.core.money.monthSummary
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.charts.BarGroup
import com.aiyu.worth.ui.charts.DonutChart
import com.aiyu.worth.ui.charts.GroupedBarChart
import com.aiyu.worth.ui.charts.WaterfallChart
import com.aiyu.worth.ui.charts.WaterfallStep
import com.aiyu.worth.ui.components.LegendRow
import com.aiyu.worth.ui.components.LocalBottomBarInsets
import com.aiyu.worth.ui.components.MonthSwitcher
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.ui.components.sharedBoundsOrSelf
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.MoneyTones
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.tone
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Insights tab: month flow, category split, six-month trend, EMI load (05 §8). The only entry to Settings (D20). */
@Composable
fun InsightsScreen(ledger: Ledger, month: MonthKey, onMonth: (MonthKey) -> Unit, onOpenSettings: () -> Unit) {
    val money = LocalMoney.current
    val today = remember { LocalDate.now() }
    val s = remember(ledger, month) { monthSummary(month, today, ledger.sources, ledger.entries, ledger.loans, ledger.payments, ledger.expenses) }
    val trend = remember(ledger, month) {
        (5 downTo 0).map { back ->
            val m = month - back
            val sum = monthSummary(m, today, ledger.sources, ledger.entries, ledger.loans, ledger.payments, ledger.expenses)
            BarGroup(m.yearMonth.format(DateTimeFormatter.ofPattern("MMM")), sum.income, sum.spent + sum.emiDue)
        }
    }
    val categories = remember(ledger) { ledger.categories.associateBy { it.id } }
    val c = MaterialTheme.colorScheme
    val bottom = LocalBottomBarInsets.current.content

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.section_insights)) },
                actions = { IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, stringResource(R.string.section_settings)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = padding.calculateTopPadding()).padding(horizontal = Dimens.gutter).padding(bottom = bottom + Dimens.xxl),
            verticalArrangement = Arrangement.spacedBy(Dimens.md),
        ) {
            MonthSwitcher(month, onMonth, Modifier.align(Alignment.CenterHorizontally))

            ChartCard(stringResource(R.string.insights_flow), Modifier.sharedBoundsOrSelf(SharedKeys.MONTH_HERO, MaterialTheme.shapes.extraLarge)) {
                if (s.income == 0L && s.spent == 0L && s.emiDue == 0L) Empty()
                else {
                    WaterfallChart(
                        listOf(
                            WaterfallStep(s.income, MoneyTones.income.accent, true),
                            WaterfallStep(-s.emiDue, MoneyTones.emi.accent, false),
                            WaterfallStep(-s.spent, MoneyTones.spend.accent, false),
                            WaterfallStep(s.left, if (s.left < 0) c.error else c.primary, true),
                        ),
                        summary = stringResource(R.string.insights_flow_summary, money.whole(s.income), money.whole(s.emiDue), money.whole(s.spent), money.whole(s.left)),
                    )
                    Row(Modifier.fillMaxWidth().padding(top = Dimens.xs)) {
                        listOf(R.string.money_income to s.income, R.string.money_emis to -s.emiDue, R.string.money_spent to -s.spent, R.string.money_left to s.left).forEach { (label, v) ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
                                Text(money.short(v), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }

            ChartCard(stringResource(R.string.insights_categories)) {
                if (s.byCategory.isEmpty()) Empty()
                else {
                    val top = s.byCategory.take(4)
                    val rest = s.byCategory.drop(4).sumOf { it.second }
                    val slices = top.map { (id, v) -> Triple(categories[id]?.name ?: "", v, categories[id]?.tone?.tone?.accent ?: c.outline) } +
                        (if (rest > 0) listOf(Triple(stringResource(R.string.insights_other), rest, c.outline)) else emptyList())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DonutChart(slices.map { it.second to it.third }, stringResource(R.string.insights_categories_summary, slices[0].first, money.whole(slices[0].second)), size = 132.dp)
                        Spacer(Modifier.width(Dimens.lg))
                        Column(Modifier.weight(1f)) { slices.forEach { LegendRow(it.third, it.first, money.whole(it.second)) } }
                    }
                }
            }

            ChartCard(stringResource(R.string.insights_trend)) {
                GroupedBarChart(trend, MoneyTones.income.accent, MoneyTones.spend.accent, stringResource(R.string.insights_trend_summary))
                Row(Modifier.fillMaxWidth().padding(top = Dimens.xs)) {
                    trend.forEach { Text(it.label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
                }
                LegendRow(MoneyTones.income.accent, stringResource(R.string.money_income), money.whole(s.income))
                LegendRow(MoneyTones.spend.accent, stringResource(R.string.insights_spend), money.whole(s.spent + s.emiDue))
            }

            if (s.income > 0 && s.emiDue > 0) {
                val ratio = (s.emiDue * 100 / s.income).toInt()
                ChartCard(stringResource(R.string.insights_emi_ratio, ratio)) {
                    Text(stringResource(if (ratio < 50) R.string.insights_emi_ratio_ok else R.string.insights_emi_ratio_high), style = MaterialTheme.typography.bodyLarge, color = if (ratio < 50) c.onSurfaceVariant else c.error)
                }
            }
        }
    }
}

@Composable
private fun ChartCard(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), shape = MaterialTheme.shapes.extraLarge, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.lg), verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun Empty() = Text(stringResource(R.string.insights_no_data), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
