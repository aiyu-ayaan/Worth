package com.aiyu.worth.ui.expenses

import androidx.compose.foundation.lazy.rememberLazyListState
import com.aiyu.worth.ui.navigation.Tab
import com.aiyu.worth.ui.components.TabScrollEffects
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.db.Expense
import com.aiyu.worth.core.money.DueEmi
import com.aiyu.worth.core.money.EmiState
import com.aiyu.worth.core.money.MonthKey
import com.aiyu.worth.core.money.monthSummary
import com.aiyu.worth.core.money.upcomingEmis
import com.aiyu.worth.ui.AppViewModel
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.EmiStateChip
import com.aiyu.worth.ui.components.EmptyState
import com.aiyu.worth.ui.components.LocalBottomBarInsets
import com.aiyu.worth.ui.components.LocalSnackbar
import com.aiyu.worth.ui.components.MoneyText
import com.aiyu.worth.ui.components.MonthSwitcher
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.components.isSharedTransitionRunning
import com.aiyu.worth.ui.components.mediumDate
import com.aiyu.worth.ui.components.sharedBoundsOrSelf
import com.aiyu.worth.ui.components.shortDate
import com.aiyu.worth.ui.income.IncomeSheet
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.MoneyTones
import com.aiyu.worth.ui.theme.ToneKey
import com.aiyu.worth.ui.theme.tabular
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.ReceiptIcon
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.label
import com.aiyu.worth.ui.util.tone
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Start tab: month summary on top (05-SCREENS-AND-MOTION.md §4), then the day-grouped list (§7). */
@Composable
fun ExpensesScreen(
    vm: AppViewModel,
    ledger: Ledger,
    lastPaidFrom: Long?,
    month: MonthKey,
    onMonth: (MonthKey) -> Unit,
    onOpenLoan: (Long) -> Unit,
    onAddLoan: () -> Unit,
) {
    val today = remember { LocalDate.now() }
    val summary = remember(ledger, month) { monthSummary(month, today, ledger.sources, ledger.entries, ledger.loans, ledger.payments, ledger.expenses) }
    val upcoming = remember(ledger) { upcomingEmis(ledger.loans, ledger.payments, today) }
    val days = remember(ledger, month) {
        ledger.expenses.filter { it.month == month.value }.groupBy { it.spentEpochDay }.toSortedMap(compareByDescending { it })
    }
    val categories = remember(ledger) { ledger.categories.associateBy { it.id } }
    val incomes = remember(ledger) { ledger.sources.associateBy { it.id } }

    var editing by remember { mutableStateOf<Expense?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var addingIncome by rememberSaveable { mutableStateOf(false) }
    var fabOpen by rememberSaveable { mutableStateOf(false) }
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val deletedLabel = stringResource(R.string.expense_deleted)
    val undoLabel = stringResource(R.string.common_undo)
    val haptics = LocalHapticFeedback.current
    val bottom = LocalBottomBarInsets.current.content

    fun delete(e: Expense) {
        vm.act { deleteExpense(e) }
        scope.launch {
            if (snackbar.showSnackbar(deletedLabel, undoLabel, withDismissAction = true) == SnackbarResult.ActionPerformed) vm.act { restoreExpense(e) }
        }
    }

    val bar = TopAppBarDefaults.pinnedScrollBehavior()
    val list = rememberLazyListState()
    TabScrollEffects(Tab.Expenses, bar, key = month.value) { animate -> if (animate) list.animateScrollToItem(0) else list.scrollToItem(0) }
    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.section_expenses)) }, actions = { MonthSwitcher(month, onMonth, Modifier.padding(end = Dimens.sm)) }, scrollBehavior = bar) },
        floatingActionButton = {
            AddFab(
                visible = !isSharedTransitionRunning(),
                open = fabOpen,
                onToggle = { fabOpen = it },
                bottom = bottom,
                onExpense = { fabOpen = false; adding = true },
                onIncome = { fabOpen = false; addingIncome = true },
                onLoan = { fabOpen = false; onAddLoan() },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(
                start = Dimens.gutter, end = Dimens.gutter,
                top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + bottom + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            item(key = "hero") {
                if (ledger.sources.isEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh), shape = MaterialTheme.shapes.extraLargeIncreased) {
                        EmptyState(Icons.Rounded.Payments, ToneKey.GREEN, stringResource(R.string.expense_no_income_title), stringResource(R.string.expense_no_income_body), stringResource(R.string.expense_add_income), { addingIncome = true })
                    }
                } else MonthHero(summary)
            }
            if (upcoming.isNotEmpty() && month == MonthKey.of(today)) {
                item(key = "upcomingHeader") { com.aiyu.worth.ui.components.SectionHeader(stringResource(R.string.expense_upcoming)) }
                item(key = "upcoming") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        items(upcoming, key = { "${it.loan.id}-${it.installment.number}" }) { due ->
                            UpcomingEmiCard(due, onClick = { onOpenLoan(due.loan.id) }, onMarkPaid = {
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                vm.act { markPaid(due.loan, due.installment.number, due.installment.amount, today) }
                            })
                        }
                    }
                }
            }
            if (days.isEmpty()) {
                item(key = "empty") {
                    EmptyState(ReceiptIcon, ToneKey.ROSE, stringResource(R.string.expense_empty_title), stringResource(R.string.expense_empty_body), stringResource(R.string.expense_add), { adding = true })
                }
            }
            days.forEach { (day, list) ->
                item(key = "d$day") {
                    Row(Modifier.fillMaxWidth().padding(top = Dimens.lg, bottom = Dimens.sm, start = Dimens.xs, end = Dimens.xs)) {
                        Text(LocalDate.ofEpochDay(day).let { if (it == today) stringResource(R.string.common_today) else it.format(mediumDate) }, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        MoneyText(list.sumOf { it.amountMinor }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, animate = false)
                    }
                }
                items(list.size, key = { list[it].id }) { i ->
                    val e = list[i]
                    ExpenseRow(
                        e, categories[e.categoryId], e.incomeId?.let { incomes[it]?.name }, groupedShape(i, list.size),
                        onClick = { editing = e }, onDelete = { delete(e) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (adding || editing != null) {
        ExpenseSheet(
            initial = editing,
            categories = ledger.categories,
            incomes = ledger.sources,
            lastPaidFrom = lastPaidFrom,
            addIncome = { vm.repo.saveIncome(it) },
            onSave = { e ->
                vm.act { saveExpense(e) }
                vm.settings { setLastPaidFrom(e.incomeId) }
                adding = false; editing = null
            },
            onDismiss = { adding = false; editing = null },
        )
    }
    if (addingIncome) IncomeSheet(initial = null, onSave = { s -> vm.act { saveIncome(s) }; addingIncome = false }, onDismiss = { addingIncome = false })
}

@Composable
private fun MonthHero(s: com.aiyu.worth.core.money.MonthSummary) {
    val money = LocalMoney.current
    val c = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        modifier = Modifier.fillMaxWidth().sharedBoundsOrSelf(SharedKeys.MONTH_HERO, MaterialTheme.shapes.extraLargeIncreased),
    ) {
        Column(Modifier.padding(Dimens.xl), verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
            val safe = s.safeToSpendPerDay
            Text(stringResource(if (safe != null) R.string.money_safe_today else R.string.money_left), style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
            MoneyText(safe ?: s.left, style = MaterialTheme.typography.displayMediumEmphasized, color = if (s.left < 0) c.error else c.primary)
            if (s.left < 0) {
                Row(Modifier.clip(MaterialTheme.shapes.medium).background(c.errorContainer).padding(Dimens.sm), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = c.onErrorContainer)
                    Spacer(Modifier.width(Dimens.sm))
                    Text(stringResource(R.string.money_over_by, money.whole(-s.left)) + " · " + stringResource(R.string.money_over_hint), color = c.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                }
            } else if (safe != null) {
                Text(stringResource(R.string.money_left_this_month, money.whole(s.left)), style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
            }
            LinearWavyProgressIndicator(progress = { s.usedFraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = Dimens.xs))
            Text(stringResource(R.string.money_month_used, (s.usedFraction * 100).toInt()), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            // Equal-height tiles; meaning from icon + sign + label, the tone only accents (hard rule 3).
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = Dimens.sm), horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                Tile(Icons.Rounded.Payments, MoneyTones.income, stringResource(R.string.money_income), "+" + money.whole(s.income),
                    if (s.incomeIsExpected) stringResource(R.string.common_expected) else null, Modifier.weight(1f))
                Tile(Icons.Rounded.AccountBalance, MoneyTones.emi, stringResource(R.string.money_emis), money.negative(s.emiDue), null, Modifier.weight(1f))
                Tile(ReceiptIcon, MoneyTones.spend, stringResource(R.string.money_spent), money.negative(s.spent), null, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Tile(icon: androidx.compose.ui.graphics.vector.ImageVector, tone: com.aiyu.worth.ui.theme.Tone, label: String, value: String, note: String?, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxHeight().clip(MaterialTheme.shapes.large).background(c.surfaceContainerHighest).padding(Dimens.md),
        verticalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        Box(Modifier.size(28.dp).background(tone.container, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tone.onContainer, modifier = Modifier.size(16.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleMedium.tabular(), color = c.onSurface, maxLines = 1)
        if (note != null) Text(note, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UpcomingEmiCard(due: DueEmi, onClick: () -> Unit, onMarkPaid: () -> Unit) {
    val money = LocalMoney.current
    Card(
        colors = CardDefaults.cardColors(containerColor = if (due.state == EmiState.OVERDUE) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.largeIncreased,
        modifier = Modifier.width(200.dp).clip(MaterialTheme.shapes.largeIncreased).combinedClickable(onClick = onClick, onLongClick = onMarkPaid)
            .sharedBoundsOrSelf(SharedKeys.loan(due.loan.id), MaterialTheme.shapes.largeIncreased),
    ) {
        Column(Modifier.padding(Dimens.lg), verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ToneIcon(due.loan.type.icon, com.aiyu.worth.ui.util.toneOf(due.loan.toneKey), size = 32.dp)
                Spacer(Modifier.width(Dimens.sm))
                Text(due.loan.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, modifier = Modifier.weight(1f))
            }
            MoneyText(due.installment.amount, style = MaterialTheme.typography.titleLarge, animate = false)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(due.installment.dueDate.format(shortDate), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                EmiStateChip(due.state)
            }
            androidx.compose.material3.TextButton(onClick = onMarkPaid, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.expense_mark_paid)) }
        }
    }
}

@Composable
private fun ExpenseRow(
    e: Expense,
    category: com.aiyu.worth.core.db.Category?,
    paidFrom: String?,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier,
) {
    val money = LocalMoney.current
    val state = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onDelete() },
        modifier = modifier.clip(shape),
        backgroundContent = {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = Dimens.xl), contentAlignment = Alignment.CenterEnd) {
                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.common_delete), tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
    ) {
        val supporting = listOfNotNull(e.note.takeIf { it.isNotBlank() }, stringResource(e.method.label), paidFrom).joinToString(" · ")
        ListItem(
            headlineContent = { Text(category?.name ?: "") },
            supportingContent = { Text(supporting, maxLines = 1) },
            leadingContent = { if (category != null) ToneIcon(category.icon, category.tone, size = 40.dp) },
            trailingContent = { Text("−" + money.exact(e.amountMinor), style = MaterialTheme.typography.titleSmall) },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.clip(shape).clickable(onClick = onClick),
        )
    }
}


@Composable
private fun AddFab(visible: Boolean, open: Boolean, onToggle: (Boolean) -> Unit, bottom: androidx.compose.ui.unit.Dp, onExpense: () -> Unit, onIncome: () -> Unit, onLoan: () -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible,
        modifier = Modifier.padding(bottom = bottom),
        enter = fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.6f),
        exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.6f),
    ) {
        FloatingActionButtonMenu(
            expanded = open,
            button = {
                ToggleFloatingActionButton(checked = open, onCheckedChange = onToggle, modifier = Modifier.sharedBoundsOrSelf(SharedKeys.ADD_LOAN, MaterialTheme.shapes.large)) {
                    Icon(if (open) Icons.Rounded.Close else Icons.Rounded.Add, contentDescription = stringResource(if (open) R.string.cd_close_menu else R.string.cd_add))
                }
            },
        ) {
            FloatingActionButtonMenuItem(onClick = onLoan, text = { Text(stringResource(R.string.fab_add_loan)) }, icon = { Icon(com.aiyu.worth.core.db.LoanType.HOME.icon, contentDescription = null) })
            FloatingActionButtonMenuItem(onClick = onIncome, text = { Text(stringResource(R.string.fab_add_income)) }, icon = { Icon(Icons.Rounded.Payments, contentDescription = null) })
            FloatingActionButtonMenuItem(onClick = onExpense, text = { Text(stringResource(R.string.fab_add_expense)) }, icon = { Icon(ReceiptIcon, contentDescription = null) })
        }
    }
}
