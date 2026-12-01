package com.aiyu.worth.ui.income

import com.aiyu.worth.core.money.monthlyCost
import com.aiyu.worth.ui.components.committedLabel
import com.aiyu.worth.core.money.todayBudget
import com.aiyu.worth.ui.components.LocalToday
import com.aiyu.worth.ui.components.TabScrollEffects
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.db.IncomeType
import com.aiyu.worth.core.db.Recurrence
import com.aiyu.worth.core.money.MonthKey
import com.aiyu.worth.core.money.monthSummary
import com.aiyu.worth.core.money.payCycle
import com.aiyu.worth.core.money.takeHome
import com.aiyu.worth.core.money.upcomingEmis
import com.aiyu.worth.ui.AppViewModel
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.charts.SplitBar
import com.aiyu.worth.ui.components.EmptyState
import com.aiyu.worth.ui.components.LocalBottomBarInsets
import com.aiyu.worth.ui.components.MoneyText
import com.aiyu.worth.ui.components.SectionHeader
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.components.sharedBoundsOrSelf
import com.aiyu.worth.ui.components.shortDate
import com.aiyu.worth.ui.navigation.Tab
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.MoneyTones
import com.aiyu.worth.ui.theme.ToneKey
import com.aiyu.worth.ui.theme.tabular
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.tone
import com.aiyu.worth.ui.util.toneOf
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Income tab as a bento board (05-SCREENS-AND-MOTION.md §5): what is safe to spend, what was credited, what the EMIs
 * (Loans) and spending (Expenses) take this month, then every income source with its EMI split.
 */
@Composable
fun IncomeScreen(vm: AppViewModel, ledger: Ledger, onOpen: (Long) -> Unit, onLinkUnlinked: (Long) -> Unit, onOpenTab: (Tab) -> Unit) {
    val money = LocalMoney.current
    val today = LocalToday.current
    var adding by rememberSaveable { mutableStateOf(false) }
    val bottom = LocalBottomBarInsets.current.content
    val fabBottom = LocalBottomBarInsets.current.fab
    val month = MonthKey.of(today)
    val s = remember(today, ledger) { monthSummary(month, today, ledger.sources, ledger.entries, ledger.loans, ledger.payments, ledger.expenses, ledger.incomeOverrides, ledger.subscriptions) }
    val upcoming = remember(today, ledger) { upcomingEmis(ledger.loans, ledger.payments, today, days = 31) }
    val activeLoans = remember(today, ledger) { ledger.loans.filter { it.closedEpochDay == null } }
    val unlinked = activeLoans.count { it.linkedIncomeId == null }
    val main = ledger.sources.firstOrNull { it.type == IncomeType.SALARY && it.recurrence == Recurrence.MONTHLY } ?: ledger.sources.firstOrNull()
    val categories = remember(today, ledger) { ledger.categories.associateBy { it.id } }
    val addLabel = stringResource(R.string.income_add)
    val c = MaterialTheme.colorScheme

    val bar = TopAppBarDefaults.pinnedScrollBehavior()
    val scroll = rememberScrollState()
    TabScrollEffects(Tab.Income, bar) { animate -> if (animate) scroll.animateScrollTo(0) else scroll.scrollTo(0) }
    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.section_income)) }, scrollBehavior = bar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text(addLabel) },
                // The alpha ExtendedFAB does not expose its text to accessibility; label it explicitly.
                modifier = Modifier.padding(bottom = fabBottom).semantics { contentDescription = addLabel },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(top = padding.calculateTopPadding()).padding(horizontal = Dimens.gutter).padding(bottom = bottom + 96.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            if (ledger.sources.isEmpty()) {
                EmptyState(Icons.Rounded.Payments, ToneKey.GREEN, stringResource(R.string.income_empty_title), stringResource(R.string.income_empty_body), addLabel, { adding = true })
                return@Column
            }

            // Hero: safe to spend today + days to payday.
            Tile(c.primaryContainer, onClick = { main?.let { onOpen(it.id) } }, modifier = Modifier.sharedBoundsOrSelf(SharedKeys.MONTH_HERO, MaterialTheme.shapes.extraLargeIncreased), big = true) {
                // Same number as the Expenses hero (D24): one "today" figure everywhere.
                val spentToday = remember(today, ledger) { ledger.expenses.filter { it.spentEpochDay == today.toEpochDay() }.sumOf { it.amountMinor } }
                val t = todayBudget(s.left, spentToday, s.daysLeft)
                Text(stringResource(if (t.isOver) R.string.expense_over_today_title else R.string.expense_left_today), style = MaterialTheme.typography.titleSmall, color = c.onPrimaryContainer)
                MoneyText(if (t.isOver) -t.leftToday else t.leftToday, style = MaterialTheme.typography.displayMediumEmphasized, color = c.onPrimaryContainer)
                val payday = main?.takeIf { it.recurrence == Recurrence.MONTHLY }?.let { payCycle(it.payDay, today).endInclusive.plusDays(1) }
                if (payday != null) {
                    val daysTo = ChronoUnit.DAYS.between(today, payday).toInt()
                    Text(pluralStringResource(R.plurals.money_days_to_payday, daysTo, money.whole(s.left.coerceAtLeast(0)), daysTo), style = MaterialTheme.typography.bodyLarge, color = c.onPrimaryContainer)
                }
                Spacer(Modifier.height(Dimens.sm))
                LinearWavyProgressIndicator(progress = { s.usedFraction.coerceIn(0f, 1f) }, color = c.onPrimaryContainer, trackColor = c.onPrimaryContainer.copy(alpha = 0.2f), modifier = Modifier.fillMaxWidth())
            }

            // Row: credited | take-home.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                Tile(MoneyTones.income.container, onClick = { main?.let { onOpen(it.id) } }, modifier = Modifier.weight(1f)) {
                    Label(stringResource(R.string.income_credited), MoneyTones.income.onContainer)
                    MoneyText(if (s.incomeIsExpected) s.incomeExpected else s.incomeReceived, style = MaterialTheme.typography.titleLarge, color = MoneyTones.income.onContainer)
                    Text(
                        if (s.incomeIsExpected) stringResource(R.string.income_not_credited) else stringResource(R.string.income_expected_amount, money.whole(s.incomeExpected)),
                        style = MaterialTheme.typography.labelMedium, color = MoneyTones.income.onContainer,
                    )
                }
                Tile(c.surfaceContainerHigh, onClick = { main?.let { onOpen(it.id) } }, modifier = Modifier.weight(1f)) {
                    Label(stringResource(R.string.income_take_home_label), c.onSurfaceVariant)
                    MoneyText(ledger.sources.filter { it.recurrence == Recurrence.MONTHLY }.sumOf { takeHome(it, ledger.loans, ledger.subscriptions) }, style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(if (ledger.subscriptions.any { it.cancelledEpochDay == null }) R.string.income_after_committed else R.string.income_after_emis), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                }
            }

            // Row: EMIs this month (Loans) | spent this month (Expenses).
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                Tile(MoneyTones.emi.container, onClick = { onOpenTab(Tab.Loans) }, modifier = Modifier.weight(1f)) {
                    Label(committedLabel(s.subscriptions), MoneyTones.emi.onContainer, arrow = true)
                    MoneyText(s.committed, style = MaterialTheme.typography.titleLarge, color = MoneyTones.emi.onContainer)
                    val next = upcoming.firstOrNull()
                    Text(
                        if (s.subscriptions > 0) stringResource(R.string.money_subs_included, money.whole(s.subscriptions))
                        else next?.let { stringResource(R.string.income_next_emi_short, it.loan.name, it.installment.dueDate.format(shortDate)) } ?: stringResource(R.string.income_no_emis_due),
                        style = MaterialTheme.typography.labelMedium, color = MoneyTones.emi.onContainer, maxLines = 2,
                    )
                }
                Tile(MoneyTones.spend.container, onClick = { onOpenTab(Tab.Expenses) }, modifier = Modifier.weight(1f)) {
                    Label(stringResource(R.string.money_spent), MoneyTones.spend.onContainer, arrow = true)
                    MoneyText(s.spent, style = MaterialTheme.typography.titleLarge, color = MoneyTones.spend.onContainer)
                    val top = s.byCategory.firstOrNull()?.let { categories[it.first] }
                    if (top != null) Row(verticalAlignment = Alignment.CenterVertically) {
                        ToneIcon(top.icon, top.tone, size = 22.dp)
                        Spacer(Modifier.width(Dimens.xs))
                        Text(stringResource(R.string.income_top_spend, top.name), style = MaterialTheme.typography.labelMedium, color = MoneyTones.spend.onContainer, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    } else Text(stringResource(R.string.income_nothing_spent_short), style = MaterialTheme.typography.labelMedium, color = MoneyTones.spend.onContainer)
                }
            }

            if (unlinked > 0) {
                AssistChip(
                    onClick = { main?.let { onLinkUnlinked(it.id) } },
                    label = { Text(pluralStringResource(R.plurals.income_unlinked, unlinked, unlinked)) },
                    leadingIcon = { Icon(Icons.Rounded.LinkOff, null) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = c.tertiaryContainer),
                )
            }

            SectionHeader(stringResource(R.string.income_sources))
            ledger.sources.forEach { src ->
                val linked = activeLoans.filter { it.linkedIncomeId == src.id }
                val emi = linked.sumOf { it.emiMinor }
                val shape = MaterialTheme.shapes.extraLarge
                Card(
                    onClick = { onOpen(src.id) },
                    shape = shape,
                    colors = CardDefaults.cardColors(containerColor = c.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth().sharedBoundsOrSelf(SharedKeys.income(src.id), shape),
                ) {
                    Column(Modifier.padding(Dimens.lg), verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ToneIcon(src.type.icon, toneOf(src.toneKey), size = 44.dp)
                            Spacer(Modifier.width(Dimens.md))
                            Column(Modifier.weight(1f)) {
                                Text(src.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (linked.isEmpty()) stringResource(R.string.income_no_emis) else pluralStringResource(R.plurals.income_pays_emis, linked.size, linked.size, money.whole(emi)),
                                    style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
                                )
                                if (src.extraMinor > 0 && src.extraEveryMonths > 0) Text(
                                    pluralStringResource(R.plurals.income_extra_line, src.extraEveryMonths, money.whole(src.extraMinor), src.extraEveryMonths),
                                    style = MaterialTheme.typography.labelMedium, color = c.primary,
                                )
                            }
                            MoneyText(src.amountMinor, style = MaterialTheme.typography.titleMedium, animate = false)
                        }
                        if (src.recurrence == Recurrence.MONTHLY) {
                            val home = takeHome(src, ledger.loans, ledger.subscriptions)
                            val subs = ledger.subscriptions.filter { it.linkedIncomeId == src.id && it.cancelledEpochDay == null }.sumOf { it.monthlyCost }
                            SplitBar(listOf(emi + subs to MoneyTones.emi.accent, home.coerceAtLeast(0) to MoneyTones.income.accent), stringResource(R.string.income_take_home, money.whole(home)), height = 10.dp)
                            Row {
                                Text(committedLabel(subs) + " " + money.whole(emi + subs), style = MaterialTheme.typography.labelMedium.tabular(), color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                                Text(stringResource(R.string.income_take_home, money.whole(home)), style = MaterialTheme.typography.labelMedium.tabular(), color = if (home < 0) c.error else c.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
    if (adding) IncomeSheet(null, onSave = { vm.act { saveIncome(it) }; adding = false }, onDismiss = { adding = false })
}

@Composable
private fun Tile(color: Color, onClick: () -> Unit, modifier: Modifier = Modifier, big: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val shape = if (big) MaterialTheme.shapes.extraLargeIncreased else MaterialTheme.shapes.extraLarge
    Card(onClick = onClick, shape = shape, colors = CardDefaults.cardColors(containerColor = color), modifier = modifier.fillMaxHeight()) {
        Column(Modifier.padding(if (big) Dimens.xl else Dimens.lg), verticalArrangement = Arrangement.spacedBy(Dimens.xs), content = content)
    }
}

@Composable
private fun Label(text: String, color: Color, arrow: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = color, modifier = Modifier.weight(1f))
        if (arrow) Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = color, modifier = Modifier.padding(start = Dimens.xs).width(18.dp))
    }
}
