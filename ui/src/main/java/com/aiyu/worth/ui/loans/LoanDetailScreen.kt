package com.aiyu.worth.ui.loans

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.FlowRow
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.util.toneOf
import com.aiyu.worth.ui.util.icon
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import com.aiyu.worth.core.db.VaultItem
import com.aiyu.worth.core.money.countsInVault
import com.aiyu.worth.ui.components.LocalToday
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.money.EmiState
import com.aiyu.worth.core.money.loanStatus
import com.aiyu.worth.core.money.stateOf
import com.aiyu.worth.ui.AppViewModel
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.charts.BalanceLineChart
import com.aiyu.worth.ui.charts.DonutChart
import com.aiyu.worth.ui.components.EmiStateChip
import com.aiyu.worth.ui.components.LegendRow
import com.aiyu.worth.ui.components.MoneyText
import com.aiyu.worth.ui.components.SectionHeader
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.components.mediumDate
import com.aiyu.worth.ui.components.sharedBoundsOrSelf
import com.aiyu.worth.ui.components.shortDate
import com.aiyu.worth.ui.income.IncomeSheet
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.label
import java.time.LocalDate

/** Loan detail: outstanding, payoff, principal vs interest, balance curve, paid-from link, schedule (05 §6). */
@Composable
fun LoanDetailScreen(vm: AppViewModel, ledger: Ledger, loanId: Long, loansInVault: Boolean, onBack: () -> Unit, onEdit: () -> Unit, onOpenIncome: (Long) -> Unit) {
    val money = LocalMoney.current
    val today = LocalToday.current
    val loan = ledger.loans.firstOrNull { it.id == loanId }
    var menu by remember { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var addingIncome by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    var pickingItem by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.sharedBoundsOrSelf(SharedKeys.loan(loanId), MaterialTheme.shapes.large),
        topBar = {
            TopAppBar(
                title = { Text(loan?.name ?: "") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back)) } },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.common_more)) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.common_edit)) }, onClick = { menu = false; onEdit() })
                        if (loan != null) DropdownMenuItem(
                            text = { Text(stringResource(if (loan.closedEpochDay == null) R.string.loan_close else R.string.loan_reopen)) },
                            onClick = { menu = false; vm.act { saveLoan(loan.copy(closedEpochDay = if (loan.closedEpochDay == null) today.toEpochDay() else null)) } },
                        )
                        DropdownMenuItem(text = { Text(stringResource(R.string.common_delete)) }, onClick = { menu = false; deleting = true })
                    }
                },
            )
        },
    ) { padding ->
        if (loan == null) return@Scaffold
        val st = remember(today, ledger, loanId) { loanStatus(loan, ledger.payments, today) }
        val paidNumbers = remember(today, ledger) { ledger.payments.filter { it.loanId == loanId }.map { it.installmentNo }.toSet() }
        val c = MaterialTheme.colorScheme
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Dimens.gutter, end = Dimens.gutter, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + Dimens.xxl),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh), shape = MaterialTheme.shapes.extraLargeIncreased, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Dimens.xl), verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        Text(stringResource(R.string.loan_outstanding), style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
                        MoneyText(st.outstanding, style = MaterialTheme.typography.displaySmallEmphasized, color = c.primary)
                        Text(listOf(stringResource(loan.type.label), loan.lender).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        LinearWavyProgressIndicator(progress = { st.progress }, modifier = Modifier.fillMaxWidth())
                        Text(stringResource(R.string.loan_progress, st.paidCount, st.schedule.size), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            item {
                val next = st.next
                Card(colors = CardDefaults.cardColors(containerColor = if (next?.state == EmiState.OVERDUE) c.errorContainer else c.surfaceContainer), shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().padding(top = Dimens.md)) {
                    Row(Modifier.padding(Dimens.lg), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.loan_next_due), style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
                            if (next == null) Text(stringResource(R.string.loan_all_paid), style = MaterialTheme.typography.titleLarge)
                            else {
                                MoneyText(next.installment.amount, style = MaterialTheme.typography.titleLarge, animate = false)
                                // The chip drops under the date when the button leaves no room beside it.
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.sm), itemVerticalAlignment = Alignment.CenterVertically) {
                                    Text(next.installment.dueDate.format(mediumDate), style = MaterialTheme.typography.bodyMedium)
                                    EmiStateChip(next.state)
                                }
                            }
                        }
                        if (next != null) Button(onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            vm.act { markPaid(loan, next.installment.number, next.installment.amount, today) }
                        }) { Text(stringResource(R.string.expense_mark_paid)) }
                    }
                }
            }
            item {
                val income = loan.linkedIncomeId?.let { id -> ledger.sources.firstOrNull { it.id == id } }
                ListItem(
                    headlineContent = { Text(stringResource(R.string.loan_paid_from)) },
                    supportingContent = { Text(income?.name ?: stringResource(R.string.loan_paid_from_none)) },
                    trailingContent = { if (income != null) TextButton(onClick = { onOpenIncome(income.id) }) { Text(income.name) } },
                    colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
                    modifier = Modifier.padding(top = Dimens.md).clip(MaterialTheme.shapes.large).clickable { picking = true },
                )
            }
            item {
                // Whether this loan is subtracted from net worth, and the holding it belongs to (D31).
                val counted = loan.countsInVault(loansInVault)
                val rows = if (counted && ledger.vault.isNotEmpty()) 2 else 1
                Column(Modifier.padding(top = Dimens.md), verticalArrangement = Arrangement.spacedBy(Dimens.xxs)) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.loan_in_vault)) },
                        supportingContent = { Text(stringResource(if (counted) R.string.loan_in_vault_on else R.string.loan_in_vault_off)) },
                        trailingContent = { Switch(counted, onCheckedChange = null) },
                        colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
                        modifier = Modifier.clip(groupedShape(0, rows)).toggleable(counted, role = Role.Switch) { on -> vm.act { setLoanInVault(loan.id, on) } },
                    )
                    if (rows == 2) ListItem(
                        headlineContent = { Text(stringResource(R.string.vault_holding)) },
                        supportingContent = { Text(ledger.vault.firstOrNull { it.id == loan.vaultItemId }?.name ?: stringResource(R.string.common_none)) },
                        colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
                        modifier = Modifier.clip(groupedShape(1, rows)).clickable { pickingItem = true },
                    )
                }
            }
            item {
                SectionHeader(stringResource(R.string.loan_principal_paid) + " · " + stringResource(R.string.loan_interest))
                // The legend drops under the donut when it would not fit beside it.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.lg), itemVerticalAlignment = Alignment.CenterVertically) {
                    DonutChart(
                        listOf(loan.principalMinor to c.primary, st.totalInterest to c.tertiary),
                        summary = stringResource(R.string.loan_principal_paid) + " " + money.whole(loan.principalMinor) + ", " + stringResource(R.string.loan_interest) + " " + money.whole(st.totalInterest),
                        size = 120.dp, thickness = 18.dp,
                    )
                    Column(Modifier.weight(1f).widthIn(min = 200.dp * LocalDensity.current.fontScale)) {
                        LegendRow(c.primary, stringResource(R.string.loan_principal_paid), money.whole(loan.principalMinor))
                        LegendRow(c.tertiary, stringResource(R.string.loan_interest), money.whole(st.totalInterest))
                        LegendRow(c.secondary, stringResource(R.string.loan_preview_total), money.whole(loan.principalMinor + st.totalInterest))
                    }
                }
            }
            item {
                SectionHeader(stringResource(R.string.loan_balance))
                val tipStart = stringResource(R.string.chart_tip_balance_start)
                val tipEmi = stringResource(R.string.chart_tip_balance)
                val balances = listOf(loan.principalMinor) + st.schedule.map { it.balanceAfter }
                BalanceLineChart(
                    balances,
                    tooltip = { i -> if (i == 0) tipStart.format(money.whole(balances[0])) else tipEmi.format(i, money.whole(balances[i])) },
                    marker = st.paidCount,
                    color = c.primary,
                    summary = stringResource(R.string.loan_progress, st.paidCount, st.schedule.size),
                )
            }
            item { SectionHeader(stringResource(R.string.loan_schedule)) }
            items(st.schedule.size, key = { st.schedule[it].number }) { i ->
                val row = st.schedule[i]
                val state = loan.stateOf(row, paidNumbers, today)
                val manual = row.number in paidNumbers
                ListItem(
                    headlineContent = { Text(stringResource(R.string.loan_row, row.number, row.dueDate.format(shortDate)) + " · " + money.whole(row.amount)) },
                    supportingContent = { Text(stringResource(R.string.loan_row_split, money.whole(row.principal), money.whole(row.interest), money.whole(row.balanceAfter)), style = MaterialTheme.typography.bodySmall) },
                    trailingContent = { EmiStateChip(state) },
                    colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
                    modifier = Modifier.clip(groupedShape(i, st.schedule.size)).clickable(enabled = state != EmiState.PAID || manual) {
                        vm.act { if (manual) markUnpaid(loan, row.number) else markPaid(loan, row.number, row.amount, today) }
                    },
                )
            }
        }
        if (picking) PaidFromSheet(loan.linkedIncomeId, ledger.sources, ledger.loans, ledger.subscriptions, onPick = { id -> vm.act { setPaidFrom(loan.id, id) }; picking = false }, onAddIncome = { picking = false; addingIncome = true }, onDismiss = { picking = false })
        if (pickingItem) HoldingSheet(loan.vaultItemId, ledger.vault, onPick = { id -> vm.act { setLoanInVault(loan.id, true, id) }; pickingItem = false }, onDismiss = { pickingItem = false })
        if (addingIncome) IncomeSheet(null, onSave = { s -> addingIncome = false; vm.act { val id = saveIncome(s); setPaidFrom(loan.id, id) } }, onDismiss = { addingIncome = false })
        if (deleting) AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.loan_delete_title, loan.name)) },
            text = { Text(stringResource(R.string.loan_delete_body)) },
            confirmButton = { TextButton(onClick = { deleting = false; onBack(); vm.act { deleteLoan(loan) } }) { Text(stringResource(R.string.common_delete)) } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

/** Single choice: the holding this loan belongs to, or none. */
@Composable
private fun HoldingSheet(selected: Long?, items: List<VaultItem>, onPick: (Long?) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dimens.lg).padding(bottom = Dimens.xl), verticalArrangement = Arrangement.spacedBy(Dimens.xxs)) {
            Text(stringResource(R.string.vault_holding), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.loan_holding_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = Dimens.md))
            val rows: List<VaultItem?> = items + null
            rows.forEachIndexed { i, item ->
                ListItem(
                    headlineContent = { Text(item?.name ?: stringResource(R.string.common_none)) },
                    leadingContent = { if (item != null) ToneIcon(item.type.icon, toneOf(item.toneKey), size = 40.dp) else Icon(Icons.Rounded.LinkOff, null) },
                    trailingContent = { RadioButton(selected = item?.id == selected, onClick = null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.clip(groupedShape(i, rows.size)).selectable(item?.id == selected, role = Role.RadioButton) { onPick(item?.id) },
                )
            }
        }
    }
}
