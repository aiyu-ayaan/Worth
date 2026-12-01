package com.aiyu.worth.ui.loans

import kotlinx.coroutines.launch
import com.aiyu.worth.ui.components.LocalSnackbar
import com.aiyu.worth.ui.AppViewModel
import com.aiyu.worth.core.db.Subscription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab as TabItem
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

    var page by rememberSaveable { mutableIntStateOf(0) }
    var addingSub by rememberSaveable { mutableStateOf(false) }
    var editingSub by remember { mutableStateOf<Subscription?>(null) }
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val deletedLabel = stringResource(R.string.sub_deleted)
    val undoLabel = stringResource(R.string.common_undo)

    val addLabel = stringResource(if (page == 0) R.string.loan_add else R.string.sub_add)
    val bar = TopAppBarDefaults.pinnedScrollBehavior()
    // One list per tab, so each keeps its own position.
    val loanList = rememberLazyListState()
    val subList = rememberLazyListState()
    val list = if (page == 0) loanList else subList
    TabScrollEffects(Tab.Loans, bar) { animate -> if (animate) list.animateScrollToItem(0) else list.scrollToItem(0) }
    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        topBar = {
            Column {
                // The bar keeps its resting color while scrolled, so it never differs from the tabs under it.
                TopAppBar(title = { Text(stringResource(R.string.tab_loans)) }, scrollBehavior = bar,
                    colors = TopAppBarDefaults.topAppBarColors(scrolledContainerColor = MaterialTheme.colorScheme.surface))
                PrimaryTabRow(selectedTabIndex = page) {
                    listOf(R.string.section_loans, R.string.sub_tab).forEachIndexed { i, label ->
                        TabItem(page == i, onClick = { page = i; bar.state.contentOffset = 0f }, text = { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) })
                    }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { if (page == 0) onAdd() else addingSub = true },
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text(addLabel) },
                modifier = Modifier.padding(bottom = fabBottom)
                    .then(if (page == 0) Modifier.sharedBoundsOrSelf(SharedKeys.ADD_LOAN, MaterialTheme.shapes.large) else Modifier)
                    .semantics { contentDescription = addLabel },
            )
        },
    ) { padding ->
        key(page) { LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(start = Dimens.gutter, end = Dimens.gutter, top = padding.calculateTopPadding() + Dimens.md, bottom = bottom + 96.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            if (page == 1) {
                subscriptionItems(ledger, today, money, onOpen = { editingSub = it }, onAdd = { addingSub = true })
                return@LazyColumn
            }
            if (statuses.isEmpty()) {
                item { EmptyState(LoanType.HOME.icon, ToneKey.INDIGO, stringResource(R.string.loan_empty_title), stringResource(R.string.loan_empty_body), stringResource(R.string.loan_add), onAdd) }
                return@LazyColumn
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh), shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().padding(bottom = Dimens.md)) {
                    Row(Modifier.padding(Dimens.xl), horizontalArrangement = Arrangement.spacedBy(Dimens.md)) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.loan_total_outstanding), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MoneyText(active.sumOf { it.outstanding }, style = MaterialTheme.typography.headlineMediumEmphasized, color = MaterialTheme.colorScheme.primary)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.loan_total_emi), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MoneyText(active.sumOf { it.loan.emiMinor }, style = MaterialTheme.typography.headlineMediumEmphasized)
                        }
                    }
                }
            }
            if (unlinked > 0) item {
                AssistChip(onClick = onLinkUnlinked, label = { Text(pluralStringResource(R.plurals.income_unlinked, unlinked, unlinked)) }, leadingIcon = { Icon(Icons.Rounded.LinkOff, null) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer), modifier = Modifier.padding(bottom = Dimens.sm))
            }
            listOf(R.string.loan_active to active, R.string.loan_closed to closed).forEach { (title, list) ->
                if (list.isEmpty()) return@forEach
                item { SectionHeader(stringResource(title)) }
                items(list.size, key = { list[it].loan.id }) { i ->
                    val st = list[i]
                    val shape = groupedShape(i, list.size)
                    ListItem(
                        headlineContent = { Text(st.loan.name) },
                        supportingContent = {
                            Column {
                                Text(listOfNotNull(stringResource(R.string.loan_progress, st.paidCount, st.schedule.size), st.loan.linkedIncomeId?.let { incomes[it] }).joinToString(" · "))
                                LinearWavyProgressIndicator(progress = { st.progress }, modifier = Modifier.fillMaxWidth().padding(top = Dimens.xs))
                            }
                        },
                        leadingContent = { ToneIcon(st.loan.type.icon, toneOf(st.loan.toneKey), size = 44.dp) },
                        trailingContent = { Text(money.whole(st.loan.emiMinor), style = MaterialTheme.typography.titleSmall) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.animateItem().sharedBoundsOrSelf(SharedKeys.loan(st.loan.id), shape).clip(shape).clickable { onOpen(st.loan.id) },
                    )
                }
            }
        } }
    }
    if (addingSub || editingSub != null) {
        fun close() { addingSub = false; editingSub = null }
        SubscriptionSheet(
            initial = editingSub,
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
