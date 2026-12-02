package com.aiyu.worth.ui.loans

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.ui.semantics.Role
import com.aiyu.worth.core.money.LoanStatus
import com.aiyu.worth.core.money.monthlyCost
import com.aiyu.worth.ui.components.mediumDate
import com.aiyu.worth.ui.theme.tabular
import com.aiyu.worth.ui.components.LocalSnackbar
import com.aiyu.worth.ui.AppViewModel
import com.aiyu.worth.core.db.SubKind
import com.aiyu.worth.core.db.Subscription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.SnackbarResult
import com.aiyu.worth.ui.components.LocalToday
import androidx.compose.foundation.lazy.rememberLazyListState
import com.aiyu.worth.ui.navigation.Tab
import com.aiyu.worth.ui.components.TabScrollEffects
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.db.LoanType
import com.aiyu.worth.core.money.loanStatus
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.EmptyState
import com.aiyu.worth.ui.components.LocalBottomBarInsets
import com.aiyu.worth.ui.components.MoneyText
import com.aiyu.worth.ui.components.SectionHeader
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.components.sharedBoundsOrSelf
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.ToneKey
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.toneOf

/** Loans tab (05-SCREENS-AND-MOTION.md §6). */
@Composable
fun LoansScreen(vm: AppViewModel, ledger: Ledger, onOpen: (Long) -> Unit, onAdd: () -> Unit, onLinkUnlinked: () -> Unit) {
    val money = LocalMoney.current
    val today = LocalToday.current
    val statuses = remember(today, ledger) { ledger.loans.map { loanStatus(it, ledger.payments, today) } }
    val (active, closed) = statuses.partition { !it.isClosed }
    val incomes = remember(today, ledger) { ledger.sources.associate { it.id to it.name } }
    val bottom = LocalBottomBarInsets.current.content
    val fabBottom = LocalBottomBarInsets.current.fab
    val unlinked = active.count { it.loan.linkedIncomeId == null }

    var filter by rememberSaveable { mutableStateOf(FixedFilter.ALL) }
    var addKind by rememberSaveable { mutableStateOf<SubKind?>(null) }
    var editingSub by remember { mutableStateOf<Subscription?>(null) }
    var fabOpen by rememberSaveable { mutableStateOf(false) }
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val deletedLabel = stringResource(R.string.sub_deleted)
    val undoLabel = stringResource(R.string.common_undo)

    val (running, ended) = remember(today, statuses, ledger.subscriptions, filter) { fixedRows(statuses, ledger.subscriptions, filter, today) }
    val bar = TopAppBarDefaults.pinnedScrollBehavior()
    val list = rememberLazyListState()
    TabScrollEffects(Tab.Loans, bar) { animate -> if (animate) list.animateScrollToItem(0) else list.scrollToItem(0) }
    BackHandler(fabOpen) { fabOpen = false }
    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                // The bar keeps its resting color while scrolled, so it never differs from the filters under it.
                TopAppBar(title = { Text(stringResource(R.string.tab_loans)) }, scrollBehavior = bar,
                    colors = TopAppBarDefaults.topAppBarColors(scrolledContainerColor = MaterialTheme.colorScheme.surface))
                FilterRow(filter) { picked ->
                    filter = picked
                    fabOpen = false
                    bar.state.contentOffset = 0f
                    scope.launch { list.scrollToItem(0) }
                }
            }
        },
        floatingActionButton = {
            AddButton(filter, fabOpen, onToggle = { fabOpen = it }, onLoan = onAdd, onCost = { addKind = it }, modifier = Modifier.padding(bottom = fabBottom))
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(start = Dimens.gutter, end = Dimens.gutter, top = padding.calculateTopPadding() + Dimens.sm, bottom = bottom + 96.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            if (running.isEmpty() && ended.isEmpty()) {
                item(key = "empty$filter") {
                    when (filter) {
                        FixedFilter.ALL -> EmptyState(LoanType.HOME.icon, ToneKey.INDIGO, stringResource(R.string.fixed_empty_title), stringResource(R.string.fixed_empty_body), stringResource(R.string.loan_add), onAdd)
                        FixedFilter.LOANS -> EmptyState(LoanType.HOME.icon, ToneKey.INDIGO, stringResource(R.string.loan_empty_title), stringResource(R.string.loan_empty_body), stringResource(R.string.loan_add), onAdd)
                        FixedFilter.SUBSCRIPTIONS -> EmptyState(SubKind.SUBSCRIPTION.icon, ToneKey.PURPLE, stringResource(R.string.sub_empty_title), stringResource(R.string.sub_empty_body), stringResource(R.string.sub_add), onAction = { addKind = SubKind.SUBSCRIPTION })
                        FixedFilter.RENTS -> EmptyState(SubKind.RENT_HOME.icon, ToneKey.TEAL, stringResource(R.string.rent_empty_title), stringResource(R.string.rent_empty_body), stringResource(R.string.sub_add_rent), onAction = { addKind = SubKind.RENT_HOME })
                        FixedFilter.OTHER -> EmptyState(SubKind.OTHER.icon, ToneKey.SLATE, stringResource(R.string.other_empty_title), stringResource(R.string.other_empty_body), stringResource(R.string.sub_add_other), onAction = { addKind = SubKind.OTHER })
                    }
                }
                return@LazyColumn
            }
            item(key = "summary") { SummaryCard(filter, active, ledger.subscriptions) }
            if (filter != FixedFilter.SUBSCRIPTIONS && unlinked > 0) item(key = "unlinked") {
                AssistChip(onClick = onLinkUnlinked, label = { Text(pluralStringResource(R.plurals.income_unlinked, unlinked, unlinked)) }, leadingIcon = { Icon(Icons.Rounded.LinkOff, null) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer), modifier = Modifier.padding(top = Dimens.sm))
            }
            listOf(R.string.loan_active to running, R.string.fixed_ended to ended).forEach { (title, rows) ->
                if (rows.isEmpty()) return@forEach
                item(key = "header$title") { SectionHeader(stringResource(title)) }
                items(rows.size, key = { rows[it].key }) { i ->
                    val shape = groupedShape(i, rows.size)
                    when (val row = rows[i]) {
                        is FixedRow.OfLoan -> LoanRow(row.status, row.status.loan.linkedIncomeId?.let { incomes[it] }, Modifier.animateItem().sharedBoundsOrSelf(SharedKeys.loan(row.status.loan.id), shape).clip(shape)) { onOpen(row.status.loan.id) }
                        is FixedRow.OfSubscription -> SubscriptionRow(row.sub, row.due, row.sub.linkedIncomeId?.let { incomes[it] }, Modifier.animateItem().clip(shape)) { editingSub = row.sub }
                    }
                }
            }
        }
    }
    if (addKind != null || editingSub != null) {
        fun close() { addKind = null; editingSub = null }
        SubscriptionSheet(
            initial = editingSub,
            newKind = addKind ?: SubKind.SUBSCRIPTION,
            ledger = ledger,
            onSave = { vm.act { saveSubscription(it) }; close() },
            onDelete = { gone ->
                close()
                // Activity-scoped, so the undo survives switching tabs.
                vm.act { deleteSubscription(gone) }
                scope.launch {
                    if (snackbar.showSnackbar(deletedLabel, undoLabel, withDismissAction = true) == SnackbarResult.ActionPerformed) vm.act { restoreSubscription(gone) }
                }
            },
            onDismiss = ::close,
        )
    }
}

/** All, loans, subscriptions, rents or other. The chips scroll sideways, so every label stays whole on narrow screens. */
@Composable
private fun FilterRow(selected: FixedFilter, onPick: (FixedFilter) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = Dimens.gutter),
        horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
    ) {
        listOf(FixedFilter.ALL to R.string.fixed_all, FixedFilter.LOANS to R.string.section_loans, FixedFilter.SUBSCRIPTIONS to R.string.sub_tab, FixedFilter.RENTS to R.string.fixed_rents, FixedFilter.OTHER to R.string.fixed_other).forEach { (filter, label) ->
            FilterChip(
                selected == filter, onClick = { onPick(filter) }, label = { Text(stringResource(label)) },
                leadingIcon = if (selected == filter) ({ Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
            )
        }
    }
}

/** The headline figure for the chosen filter, with the two figures that explain it. */
@Composable
private fun SummaryCard(filter: FixedFilter, active: List<LoanStatus>, subscriptions: List<Subscription>) {
    val money = LocalMoney.current
    val c = MaterialTheme.colorScheme
    val running = subscriptions.filter { it.cancelledEpochDay == null }
    val shown = running.filter { filter.shows(it.kind) }
    val emis = active.sumOf { it.loan.emiMinor }
    val subs = running.filter { it.kind == SubKind.SUBSCRIPTION }.sumOf { it.monthlyCost }
    val rents = running.filter { FixedFilter.RENTS.shows(it.kind) }.sumOf { it.monthlyCost }
    val others = running.filter { it.kind == SubKind.OTHER }.sumOf { it.monthlyCost }
    val outstanding = active.sumOf { it.outstanding }
    val perYear = money.whole(shown.sumOf { it.amountMinor * 12 / it.everyMonths.coerceAtLeast(1) })
    val (label, amount) = when (filter) {
        FixedFilter.ALL -> R.string.fixed_per_month to emis + subs + rents + others
        FixedFilter.LOANS -> R.string.loan_total_outstanding to outstanding
        else -> R.string.sub_per_month to shown.sumOf { it.monthlyCost }
    }
    val stats = when (filter) {
        FixedFilter.ALL -> listOfNotNull(
            stringResource(R.string.section_loans) to money.whole(emis),
            stringResource(R.string.sub_tab) to money.whole(subs),
            (stringResource(R.string.fixed_rents) to money.whole(rents)).takeIf { rents > 0 },
            (stringResource(R.string.fixed_other) to money.whole(others)).takeIf { others > 0 },
        )
        FixedFilter.LOANS -> listOf(stringResource(R.string.loan_total_emi) to money.whole(emis), stringResource(R.string.loan_active) to active.size.toString())
        else -> listOf(stringResource(R.string.fixed_per_year) to perYear, stringResource(R.string.loan_active) to shown.size.toString())
    }
    val footer = if (filter == FixedFilter.ALL && active.isNotEmpty()) stringResource(R.string.fixed_outstanding, money.whole(outstanding)) else null
    Card(colors = CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer), shape = MaterialTheme.shapes.extraLargeIncreased, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.xl), verticalArrangement = Arrangement.spacedBy(Dimens.md)) {
            Column {
                Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
                MoneyText(amount, style = MaterialTheme.typography.displaySmallEmphasized)
            }
            // Full-width rows, so labels never truncate on narrow screens or large fonts.
            Surface(color = c.surface, contentColor = c.onSurface, shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(horizontal = Dimens.lg, vertical = Dimens.sm)) {
                    stats.forEach { (name, value) ->
                        // The amount drops under its label when both do not fit, so neither breaks mid-word.
                        FlowRow(Modifier.fillMaxWidth().padding(vertical = Dimens.xs).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                            Text(name, Modifier.padding(end = Dimens.md), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.titleMediumEmphasized.tabular(), maxLines = 1)
                        }
                    }
                }
            }
            if (footer != null) Text(footer, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun LoanRow(st: LoanStatus, income: String?, modifier: Modifier, onClick: () -> Unit) {
    val money = LocalMoney.current
    val next = st.next?.takeIf { !st.isClosed }?.let { stringResource(R.string.sub_next, it.installment.dueDate.format(mediumDate)) }
    ListItem(
        headlineContent = { Text(st.loan.name) },
        supportingContent = {
            Column {
                val line = listOfNotNull(next, income).joinToString(" · ")
                if (line.isNotEmpty()) Text(line)
                LinearWavyProgressIndicator(progress = { st.progress }, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.fillMaxWidth().padding(top = Dimens.sm, bottom = Dimens.xs))
                Text(stringResource(R.string.loan_progress, st.paidCount, st.schedule.size), style = MaterialTheme.typography.labelMedium)
            }
        },
        leadingContent = { ToneIcon(st.loan.type.icon, toneOf(st.loan.toneKey), size = 44.dp) },
        trailingContent = { Text(money.whole(st.loan.emiMinor), style = MaterialTheme.typography.titleMedium.tabular()) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

/** One tap adds when a filter picks the kind; with All, the button opens a menu of every kind. */
@Composable
private fun AddButton(filter: FixedFilter, open: Boolean, onToggle: (Boolean) -> Unit, onLoan: () -> Unit, onCost: (SubKind) -> Unit, modifier: Modifier) {
    val shared = Modifier.sharedBoundsOrSelf(SharedKeys.ADD_LOAN, MaterialTheme.shapes.large)
    if (filter == FixedFilter.ALL) {
        FloatingActionButtonMenu(
            expanded = open,
            // The menu pads itself like the Scaffold already does; shift it back to where a plain FAB sits.
            modifier = modifier.offset(x = Dimens.lg, y = Dimens.lg),
            button = {
                ToggleFloatingActionButton(checked = open, onCheckedChange = onToggle, modifier = shared) {
                    // animateIcon tints the icon for each state, so the close icon stays readable on the primary fill.
                    Icon(if (open) Icons.Rounded.Close else Icons.Rounded.Add, contentDescription = stringResource(if (open) R.string.cd_close_menu else R.string.cd_add), modifier = Modifier.animateIcon({ checkedProgress }))
                }
            },
        ) {
            listOf(SubKind.OTHER to R.string.sub_add_other, SubKind.RENT_HOME to R.string.sub_add_rent, SubKind.SUBSCRIPTION to R.string.sub_add).forEach { (kind, text) ->
                FloatingActionButtonMenuItem(onClick = { onToggle(false); onCost(kind) }, text = { Text(stringResource(text)) }, icon = { Icon(kind.icon, null) })
            }
            FloatingActionButtonMenuItem(onClick = { onToggle(false); onLoan() }, text = { Text(stringResource(R.string.loan_add)) }, icon = { Icon(LoanType.HOME.icon, null) })
        }
    } else {
        val kind = when (filter) { FixedFilter.RENTS -> SubKind.RENT_HOME; FixedFilter.OTHER -> SubKind.OTHER; else -> SubKind.SUBSCRIPTION }
        val loans = filter == FixedFilter.LOANS
        val label = stringResource(if (loans) R.string.loan_add else when (kind) { SubKind.RENT_HOME -> R.string.sub_add_rent; SubKind.OTHER -> R.string.sub_add_other; else -> R.string.sub_add })
        ExtendedFloatingActionButton(
            onClick = { if (loans) onLoan() else onCost(kind) },
            icon = { Icon(Icons.Rounded.Add, null) }, text = { Text(label) },
            modifier = modifier.then(if (loans) shared else Modifier).semantics { contentDescription = label },
        )
    }
}
