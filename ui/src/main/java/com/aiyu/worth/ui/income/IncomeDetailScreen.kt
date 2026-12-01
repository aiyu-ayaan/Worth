package com.aiyu.worth.ui.income

import androidx.compose.material.icons.rounded.Autorenew
import com.aiyu.worth.core.money.chargesBetween
import com.aiyu.worth.ui.components.flowSummary
import com.aiyu.worth.ui.components.committedLabel
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.Edit
import com.aiyu.worth.core.money.todayBudget
import com.aiyu.worth.ui.components.LocalToday
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.aiyu.worth.core.db.Expense
import com.aiyu.worth.core.money.loanStatus
import com.aiyu.worth.ui.expenses.ExpenseSheet
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.money.incomeCycle
import com.aiyu.worth.ui.AppViewModel
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.charts.SplitBar
import com.aiyu.worth.ui.components.BreakdownRow
import com.aiyu.worth.ui.theme.Tone
import com.aiyu.worth.ui.util.ReceiptIcon
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Payments
import com.aiyu.worth.ui.components.EmiStateChip
import com.aiyu.worth.ui.components.MoneyText
import com.aiyu.worth.ui.components.SectionHeader
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.components.shortDate
import com.aiyu.worth.ui.components.sharedBoundsOrSelf
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.MoneyTones
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.tone
import com.aiyu.worth.ui.util.toneOf
import java.time.LocalDate

/**
 * One income, one pay cycle at a time (05-SCREENS-AND-MOTION.md §5): safe to spend per day, credited vs expected,
 * where the salary goes, EMIs reserved, and what was spent from it.
 */
@Composable
fun IncomeDetailScreen(
    vm: AppViewModel,
    ledger: Ledger,
    incomeId: Long,
    onBack: () -> Unit,
    onOpenLoan: (Long) -> Unit,
    onAddLoan: (incomeId: Long) -> Unit,
) {
    val source = ledger.sources.firstOrNull { it.id == incomeId }
    val money = LocalMoney.current
    val today = LocalToday.current
    var cycleDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var linking by rememberSaveable { mutableStateOf(false) }
    var receiving by rememberSaveable { mutableStateOf(false) }
    var editingMonth by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var addingExpense by rememberSaveable { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    val addExpenseLabel = stringResource(R.string.expense_add)

    Scaffold(
        modifier = Modifier.sharedBoundsOrSelf(SharedKeys.income(incomeId), MaterialTheme.shapes.large),
        topBar = {
            TopAppBar(
                title = { Text(source?.name ?: "") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back)) } },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.common_more)) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.common_edit)) }, onClick = { menu = false; editing = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.common_delete)) }, onClick = { menu = false; deleting = true })
                    }
                },
            )
        },
        floatingActionButton = {
            // Centralized: spend straight from this income; Paid from is preset to it.
            ExtendedFloatingActionButton(
                onClick = { addingExpense = true },
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text(addExpenseLabel) },
                modifier = Modifier.semantics { contentDescription = addExpenseLabel },
            )
        },
    ) { padding ->
        if (source == null) return@Scaffold
        val cycle = remember(today, ledger, cycleDay) {
            incomeCycle(source, LocalDate.ofEpochDay(cycleDay), today, ledger.entries, ledger.loans, ledger.payments, ledger.expenses, ledger.incomeOverrides, ledger.subscriptions)
        }
        val categories = remember(today, ledger) { ledger.categories.associateBy { it.id } }
        val linkedStatuses = remember(today, ledger, incomeId) {
            ledger.loans.filter { it.linkedIncomeId == incomeId && it.closedEpochDay == null }.map { loanStatus(it, ledger.payments, today) }
        }
        val cycleExpenses = remember(today, ledger, cycle) {
            ledger.expenses.filter { it.incomeId == incomeId && it.spentEpochDay in cycle.start.toEpochDay()..cycle.end.toEpochDay() }
        }
        val c = MaterialTheme.colorScheme
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Dimens.gutter, end = Dimens.gutter, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { cycleDay = cycle.start.minusDays(1).toEpochDay() }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.cd_previous_month)) }
                    Text(stringResource(R.string.income_cycle, cycle.start.format(shortDate), cycle.end.format(shortDate)), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    IconButton(onClick = { cycleDay = cycle.end.plusDays(1).toEpochDay() }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.cd_next_month)) }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh), shape = MaterialTheme.shapes.extraLargeIncreased, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Dimens.xl), verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        if (cycle.isCurrent && cycle.daysLeft > 0) {
                            // Fixed daily limit for this salary's pay cycle (D24); differs from the calendar-month hero on Expenses.
                            val spentToday = remember(today, ledger) {
                                ledger.expenses.filter { it.incomeId == cycle.source.id && it.spentEpochDay == today.toEpochDay() }.sumOf { it.amountMinor }
                            }
                            val t = todayBudget(cycle.left, spentToday, cycle.daysLeft)
                            Text(stringResource(if (t.isOver) R.string.income_cycle_over_today else R.string.income_cycle_left_today), style = MaterialTheme.typography.titleSmall, color = if (t.isOver) c.error else c.onSurfaceVariant)
                            MoneyText(if (t.isOver) -t.leftToday else t.leftToday, style = MaterialTheme.typography.displayMediumEmphasized, color = if (t.isOver) c.error else c.primary)
                            Text(stringResource(R.string.expense_today_limit, money.whole(t.allowance), money.whole(t.spentToday)), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                            if (t.isOver && t.tomorrowAllowance != null && cycle.left >= 0) Text(stringResource(R.string.expense_over_today, money.whole(t.tomorrowAllowance!!)), style = MaterialTheme.typography.bodyMedium, color = c.error)
                        } else {
                            Text(stringResource(R.string.money_left), style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
                            MoneyText(cycle.left, style = MaterialTheme.typography.displayMediumEmphasized, color = if (cycle.left < 0) c.error else c.primary)
                        }
                        if (cycle.left < 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Warning, null, tint = c.error)
                                Spacer(Modifier.width(Dimens.sm))
                                Text(stringResource(R.string.money_over_by, money.whole(-cycle.left)), color = c.error)
                            }
                        } else if (cycle.daysLeft > 0) {
                            Text(pluralStringResource(R.plurals.money_days_to_payday, cycle.daysLeft, money.whole(cycle.left), cycle.daysLeft), style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                        }
                        LinearWavyProgressIndicator(progress = { cycle.usedFraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        if (cycle.isCurrent) {
                            val used = (cycle.usedFraction * 100).toInt()
                            val time = (cycle.timeFraction * 100).toInt()
                            Text(
                                stringResource(if (cycle.paceWarning) R.string.money_pace_warning else R.string.money_pace_ok, used, time),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (cycle.paceWarning) c.tertiary else c.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = c.surfaceContainer), shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().padding(top = Dimens.md)) {
                    Column(Modifier.padding(Dimens.lg), verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                        Text(stringResource(R.string.income_credited), style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
                        val credited = cycle.credited
                        if (credited != null) {
                            MoneyText(credited, style = MaterialTheme.typography.headlineMedium)
                            val diff = credited - cycle.expected
                            if (diff != 0L) Text(stringResource(if (diff < 0) R.string.income_diff_less else R.string.income_diff_more, money.whole(kotlin.math.abs(diff))), style = MaterialTheme.typography.bodyMedium, color = if (diff < 0) c.tertiary else c.primary)
                            else Text(stringResource(R.string.income_expected_amount, money.whole(cycle.expected)), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        } else {
                            Text(stringResource(R.string.income_not_credited), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.income_expected_amount, money.whole(cycle.expected)), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                            Button(onClick = { receiving = true }, modifier = Modifier.padding(top = Dimens.xs)) { Text(stringResource(R.string.income_mark_received)) }
                        }
                        // Variable pay (D25): extra due this cycle, or a hand-set amount for this month.
                        if (cycle.isOverridden) Text(stringResource(R.string.income_set_by_you), style = MaterialTheme.typography.bodyMedium, color = c.tertiary)
                        else if (cycle.extra > 0) Text(stringResource(R.string.income_includes_extra, money.whole(cycle.extra)), style = MaterialTheme.typography.bodyMedium, color = c.primary)
                        if (source.recurrence == com.aiyu.worth.core.db.Recurrence.MONTHLY) {
                            TextButton(onClick = { editingMonth = true }, contentPadding = PaddingValues(0.dp)) {
                                Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(Dimens.xs))
                                Text(stringResource(R.string.income_edit_month))
                            }
                        }
                    }
                }
            }
            item {
                SectionHeader(stringResource(R.string.income_flow))
                val emiT = MoneyTones.emi
                val spendT = MoneyTones.spend
                val over = cycle.left < 0
                val leftT = if (over) Tone(c.errorContainer, c.onErrorContainer, c.error) else Tone(c.primaryContainer, c.onPrimaryContainer, c.primary)
                val base = cycle.base
                fun share(v: Long) = if (base > 0) v.toFloat() / base else null
                // 100 % stacked bar with direct labels: reads at any mix, including EMIs and spend at zero.
                Card(colors = CardDefaults.cardColors(containerColor = c.surfaceContainer), shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Dimens.lg)) {
                        SplitBar(
                            listOf(cycle.committed to emiT.accent, cycle.spent to spendT.accent, cycle.left.coerceAtLeast(0) to leftT.accent),
                            summary = flowSummary(money.whole(base), money.whole(cycle.committed), money.whole(cycle.spent), money.whole(cycle.left), cycle.subscriptions),
                            height = 16.dp,
                            modifier = Modifier.padding(bottom = Dimens.sm),
                        )
                        BreakdownRow(Icons.Rounded.Payments, MoneyTones.income, stringResource(R.string.money_income), "+" + money.whole(base), null)
                        BreakdownRow(Icons.Rounded.AccountBalance, emiT, committedLabel(cycle.subscriptions), money.negative(cycle.committed), share(cycle.committed))
                        BreakdownRow(ReceiptIcon, spendT, stringResource(R.string.money_spent), money.negative(cycle.spent), share(cycle.spent))
                        BreakdownRow(
                            if (over) Icons.Rounded.Warning else Icons.Rounded.AccountBalanceWallet, leftT,
                            stringResource(R.string.money_left), money.whole(cycle.left), share(cycle.left.coerceAtLeast(0)),
                            valueColor = if (over) c.error else c.primary,
                        )
                    }
                }
            }
            val charges = ledger.subscriptions.filter { it.linkedIncomeId == incomeId }
                .flatMap { s -> s.chargesBetween(cycle.start, cycle.end).map { s to it } }.sortedBy { it.second }
            if (charges.isNotEmpty()) {
                item(key = "subHeader") { SectionHeader(stringResource(R.string.income_subs_reserved)) }
                items(charges.size, key = { "sub" + charges[it].first.id + "-" + charges[it].second }) { i ->
                    val (sub, date) = charges[i]
                    ListItem(
                        headlineContent = { Text(sub.name) },
                        supportingContent = { Text(date.format(shortDate)) },
                        leadingContent = { ToneIcon(Icons.Rounded.Autorenew, toneOf(sub.toneKey), size = 40.dp) },
                        trailingContent = { MoneyText(sub.amountMinor, style = MaterialTheme.typography.titleSmall, animate = false) },
                        colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
                        modifier = Modifier.clip(groupedShape(i, charges.size)),
                    )
                }
            }
            item {
                SectionHeader(stringResource(R.string.income_emis_reserved)) {
                    FilledTonalButton(onClick = { linking = true }) {
                        Icon(Icons.Rounded.Link, null)
                        Spacer(Modifier.width(Dimens.xs))
                        Text(stringResource(R.string.income_link_emis))
                    }
                }
            }
            // Every linked EMI, not only those due in this cycle: an EMI due 5 Dec still belongs to this salary.
            if (linkedStatuses.isEmpty()) item { Text(stringResource(R.string.income_no_emis), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(Dimens.xs)) }
            items(linkedStatuses.size, key = { "loan" + linkedStatuses[it].loan.id }) { i ->
                val st = linkedStatuses[i]
                val inCycle = cycle.emis.firstOrNull { it.loan.id == st.loan.id }
                val shape = groupedShape(i, linkedStatuses.size)
                ListItem(
                    headlineContent = { Text(st.loan.name) },
                    supportingContent = {
                        Text(
                            when {
                                inCycle != null -> inCycle.installment.dueDate.format(shortDate)
                                st.next != null -> stringResource(R.string.income_emi_next, st.next!!.installment.dueDate.format(shortDate))
                                else -> stringResource(R.string.loan_all_paid)
                            }
                        )
                    },
                    leadingContent = { ToneIcon(st.loan.type.icon, toneOf(st.loan.toneKey), size = 40.dp) },
                    trailingContent = {
                        Column(horizontalAlignment = Alignment.End) {
                            MoneyText(inCycle?.installment?.amount ?: st.loan.emiMinor, style = MaterialTheme.typography.titleSmall, animate = false)
                            if (inCycle != null) EmiStateChip(inCycle.state) else Text(stringResource(R.string.income_emi_not_this_cycle), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
                    modifier = Modifier.clip(shape).clickable { onOpenLoan(st.loan.id) },
                )
            }
            item { SectionHeader(stringResource(R.string.income_spent_from)) }
            if (cycle.spentByCategory.isEmpty()) item { Text(stringResource(R.string.income_nothing_spent), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(Dimens.xs)) }
            val top = cycle.spentByCategory.firstOrNull()?.second ?: 1L
            items(cycle.spentByCategory.size) { i ->
                val (catId, amount) = cycle.spentByCategory[i]
                val cat = categories[catId] ?: return@items
                Row(Modifier.fillMaxWidth().padding(vertical = Dimens.xs), verticalAlignment = Alignment.CenterVertically) {
                    ToneIcon(cat.icon, cat.tone, size = 36.dp)
                    Spacer(Modifier.width(Dimens.md))
                    Column(Modifier.weight(1f)) {
                        Row { Text(cat.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge); MoneyText(amount, style = MaterialTheme.typography.bodyLarge, animate = false) }
                        LinearProgressIndicator(progress = { amount.toFloat() / top }, color = cat.tone.tone.accent, modifier = Modifier.fillMaxWidth().padding(top = Dimens.xs))
                    }
                }
            }
            items(cycleExpenses.size, key = { "e" + cycleExpenses[it].id }) { i ->
                val e = cycleExpenses[i]
                val cat = categories[e.categoryId]
                val shape = groupedShape(i, cycleExpenses.size)
                ListItem(
                    headlineContent = { Text(cat?.name ?: "") },
                    supportingContent = { Text(listOfNotNull(java.time.LocalDate.ofEpochDay(e.spentEpochDay).format(shortDate), e.note.takeIf { it.isNotBlank() }).joinToString(" · ")) },
                    leadingContent = { if (cat != null) ToneIcon(cat.icon, cat.tone, size = 36.dp) },
                    trailingContent = { Text(money.negative(e.amountMinor), style = MaterialTheme.typography.titleSmall) },
                    colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
                    modifier = Modifier.padding(top = if (i == 0) Dimens.md else 0.dp).clip(shape).clickable { editingExpense = e },
                )
            }
        }

        if (addingExpense || editingExpense != null) ExpenseSheet(
            initial = editingExpense,
            categories = ledger.categories,
            incomes = ledger.sources,
            lastPaidFrom = source.id,
            addIncome = { vm.repo.saveIncome(it) },
            onSave = { e -> vm.act { saveExpense(e) }; addingExpense = false; editingExpense = null },
            onDismiss = { addingExpense = false; editingExpense = null },
        )
        if (linking) LinkEmisSheet(source, ledger.loans, ledger.sources, ledger.subscriptions, onSave = { ids -> vm.act { replaceLinks(source.id, ids) }; linking = false }, onAddLoan = { linking = false; onAddLoan(source.id) }, onDismiss = { linking = false })
        if (editingMonth) {
            val monthKey = com.aiyu.worth.core.money.MonthKey.of(cycle.start)
            MonthAmountDialog(
                title = stringResource(R.string.income_edit_month_title, monthKey.yearMonth.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy"))),
                current = cycle.expected, canReset = cycle.isOverridden,
                onSave = { vm.act { setIncomeOverride(source.id, monthKey.value, it) }; editingMonth = false },
                onReset = { vm.act { setIncomeOverride(source.id, monthKey.value, null) }; editingMonth = false },
                onDismiss = { editingMonth = false },
            )
        }
        if (receiving) ReceiveDialog(cycle.expected, defaultDay = if (today in cycle.start..cycle.end) today else cycle.start, onSave = { amount, day -> vm.act { markReceived(source.id, amount, day) }; receiving = false }, onDismiss = { receiving = false })
    }
    if (editing && source != null) IncomeSheet(source, onSave = { vm.act { saveIncome(it) }; editing = false }, onDismiss = { editing = false })
    if (deleting && source != null) {
        val linked = ledger.loans.count { it.linkedIncomeId == source.id }
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.income_delete_title, source.name)) },
            text = { Text(if (linked > 0) pluralStringResource(R.plurals.income_delete_body, linked, linked) else stringResource(R.string.income_delete_body_none)) },
            confirmButton = { TextButton(onClick = { deleting = false; onBack(); vm.act { deleteIncome(source) } }) { Text(stringResource(R.string.common_delete)) } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

@Composable
private fun ReceiveDialog(expected: Long, defaultDay: LocalDate, onSave: (Long, LocalDate) -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current
    var text by rememberSaveable { mutableStateOf(money.toInput(expected)) }
    val parsed = money.parse(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.income_mark_received)) },
        text = {
            Column {
                OutlinedTextField(text, { text = it.filter { c -> c.isDigit() || c == '.' }.take(12) }, label = { Text(stringResource(R.string.income_received_amount)) }, prefix = { Text(money.symbol) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Text(stringResource(R.string.income_received_on, defaultDay.format(shortDate)), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = Dimens.sm))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(parsed!!, defaultDay) }, enabled = (parsed ?: 0) > 0) { Text(stringResource(R.string.common_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** Expected amount for one month only (income_override). */
@Composable
private fun MonthAmountDialog(title: String, current: Long, canReset: Boolean, onSave: (Long) -> Unit, onReset: () -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current
    var text by rememberSaveable { mutableStateOf(money.toInput(current)) }
    val parsed = money.parse(text)?.takeIf { it > 0 }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                Text(stringResource(R.string.income_edit_month_body), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    text, { text = it.filter { c -> c.isDigit() || c == '.' }.take(12) },
                    prefix = { Text(money.symbol) }, singleLine = true, isError = parsed == null,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = { TextButton(onClick = { parsed?.let(onSave) }, enabled = parsed != null) { Text(stringResource(R.string.common_save)) } },
        dismissButton = {
            Row {
                if (canReset) TextButton(onClick = onReset) { Text(stringResource(R.string.income_reset_month)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        },
    )
}
