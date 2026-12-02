package com.aiyu.worth.ui.loans

import com.aiyu.worth.ui.components.DateDialog
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.db.Loan
import com.aiyu.worth.core.db.LoanType
import com.aiyu.worth.core.db.RateType
import com.aiyu.worth.core.money.EmiCalculator
import com.aiyu.worth.ui.AppViewModel
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.LegendRow
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.ui.components.mediumDate
import com.aiyu.worth.ui.components.sharedBoundsOrSelf
import com.aiyu.worth.ui.income.IncomeSheet
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.ToneKey
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.label
import java.math.BigDecimal
import java.time.LocalDate

/** Which of the three linked figures the form works out from the other two. */
private enum class Solve(val label: Int) { EMI(R.string.loan_calc_emi), AMOUNT(R.string.loan_calc_amount), TENURE(R.string.loan_calc_tenure), RATE(R.string.loan_calc_rate) }

/** Basis points as a percentage: 1250 -> "12.5". */
private fun bpsText(bps: Int) = BigDecimal(bps).movePointLeft(2).stripTrailingZeros().toPlainString()

/** Add / edit a loan with a live EMI preview (05-SCREENS-AND-MOTION.md §6). [presetIncomeId] comes from "Link EMIs → Add a loan". */
@Composable
fun AddLoanScreen(vm: AppViewModel, ledger: Ledger, loanId: Long, presetIncomeId: Long, onDone: () -> Unit) {
    val money = LocalMoney.current
    val existing = ledger.loans.firstOrNull { it.id == loanId }
    val today = LocalDate.now()
    val defaultIncome = presetIncomeId.takeIf { it != 0L } ?: ledger.sources.singleOrNull()?.id
    var type by rememberSaveable { mutableStateOf(existing?.type ?: LoanType.PERSONAL) }
    val typeName = stringResource(type.label)
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var lender by rememberSaveable { mutableStateOf(existing?.lender ?: "") }
    var principal by rememberSaveable { mutableStateOf(existing?.let { money.toInput(it.principalMinor) } ?: "") }
    var rate by rememberSaveable { mutableStateOf(existing?.let { BigDecimal(it.annualRateBps).movePointLeft(2).stripTrailingZeros().toPlainString() } ?: "") }
    var rateType by rememberSaveable { mutableStateOf(existing?.rateType ?: RateType.REDUCING) }
    var years by rememberSaveable { mutableStateOf(false) }
    var tenure by rememberSaveable { mutableStateOf(existing?.tenureMonths?.toString() ?: "") }
    var firstDue by rememberSaveable { mutableLongStateOf(existing?.firstEmiEpochDay ?: today.toEpochDay()) }
    var incomeId by rememberSaveable { mutableStateOf(existing?.linkedIncomeId ?: defaultIncome) }
    var autoDebit by rememberSaveable { mutableStateOf(existing?.autoDebit ?: true) }
    var override by rememberSaveable { mutableStateOf(existing?.emiOverridden ?: false) }
    var bankEmi by rememberSaveable { mutableStateOf(existing?.takeIf { it.emiOverridden }?.let { money.toInput(it.emiMinor) } ?: "") }
    var solve by rememberSaveable { mutableStateOf(Solve.EMI) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var addingIncome by rememberSaveable { mutableStateOf(false) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }

    val typedAmount = money.parse(principal)?.takeIf { it > 0 }
    val typedRateBps = rate.toBigDecimalOrNull()?.movePointRight(2)?.toInt()
    val typedMonths = tenure.toIntOrNull()?.let { if (years) it * 12 else it }
    val typedEmi = money.parse(bankEmi)?.takeIf { it > 0 }
    val tenureOk = typedMonths != null && typedMonths in 1..EmiCalculator.MAX_TENURE
    // The rate is typed, or (Work out: Rate) found from the amount, EMI and tenure the bank quoted.
    val rateBps: Int? = if (solve != Solve.RATE) typedRateBps?.takeIf { it in 0..EmiCalculator.MAX_RATE_BPS }
    else if (typedAmount != null && typedEmi != null && tenureOk) EmiCalculator.rateFor(typedAmount, typedEmi, typedMonths!!, rateType) else null
    val rateOk = rateBps != null
    val rateUnsolvable = solve == Solve.RATE && typedAmount != null && typedEmi != null && tenureOk && !rateOk
    val unit = money.minorPerUnit
    val p = if (solve != Solve.AMOUNT) typedAmount
    else if (typedEmi != null && rateOk && tenureOk) EmiCalculator.principalFor(typedEmi, rateBps!!, typedMonths!!, unit, rateType).takeIf { it > 0 } else null
    val months = if (solve != Solve.TENURE) typedMonths?.takeIf { tenureOk }
    else if (p != null && typedEmi != null && rateOk) EmiCalculator.tenureFor(p, rateBps!!, typedEmi, unit, rateType) else null
    val computed = if (p != null && rateOk && months != null) EmiCalculator.emi(p, rateBps!!, months, unit, rateType) else null
    // The EMI is typed unless it is the figure being worked out (and the bank figure is not used instead).
    val emiTyped = solve != Solve.EMI || override
    val emiTooLow = emiTyped && typedEmi != null && p != null && rateOk && typedEmi <= EmiCalculator.firstInterest(p, rateBps!!)
    val tenureTooLong = solve == Solve.TENURE && !emiTooLow && typedEmi != null && p != null && rateOk && months == null
    val emi = if (!emiTyped) computed else typedEmi?.takeIf { p != null && rateOk && months != null && EmiCalculator.isValidOverride(it, p, rateBps!!, months) }
    val first = LocalDate.ofEpochDay(firstDue)
    val schedule = if (emi != null) EmiCalculator.schedule(p!!, rateBps!!, months!!, emi, first, first.dayOfMonth, rateType) else emptyList()
    val valid = emi != null && schedule.isNotEmpty()
    val duration = months?.let { pluralStringResource(R.plurals.loan_month_count, it, it) }

    // Switching keeps what is on screen: the figure that was worked out becomes a typed value.
    fun switchTo(next: Solve) {
        if (p != null) principal = money.toInput(p)
        if (months != null) { tenure = months.toString(); years = false }
        if (emi != null) bankEmi = money.toInput(emi)
        if (rateBps != null) rate = bpsText(rateBps)
        // A typed EMI that differs from the formula stays in use when going back to "work out the EMI".
        if (next == Solve.EMI) override = emi != null && emi != computed
        solve = next
    }

    val amountField: @Composable () -> Unit = {
        OutlinedTextField(
            principal, { principal = it.filter { c -> c.isDigit() || c == '.' }.take(13) }, label = { Text(stringResource(R.string.loan_principal)) },
            prefix = { Text(money.symbol) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
        )
    }
    val emiField: @Composable () -> Unit = {
        OutlinedTextField(
            bankEmi, { bankEmi = it.filter { c -> c.isDigit() || c == '.' }.take(12) }, label = { Text(stringResource(R.string.loan_bank_emi)) },
            prefix = { Text(money.symbol) }, isError = emiTooLow || tenureTooLong, singleLine = true,
            supportingText = {
                if (emiTooLow) Text(stringResource(R.string.loan_emi_too_low, money.whole(EmiCalculator.firstInterest(p!!, rateBps!!))))
                else if (tenureTooLong) Text(stringResource(R.string.loan_emi_too_long, EmiCalculator.MAX_TENURE))
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
        )
    }

    Scaffold(
        modifier = Modifier.sharedBoundsOrSelf(if (existing != null) SharedKeys.loan(existing.id) else SharedKeys.ADD_LOAN, MaterialTheme.shapes.large),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (existing == null) R.string.loan_add else R.string.loan_edit)) },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = Dimens.gutter).padding(bottom = Dimens.xxl),
            verticalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.sm), contentPadding = PaddingValues(vertical = Dimens.xs)) {
                items(LoanType.entries) { t ->
                    FilterChip(t == type, onClick = { type = t; if (t == LoanType.CONSUMER && rate.isBlank()) rate = "0" }, label = { Text(stringResource(t.label)) }, leadingIcon = { Icon(t.icon, null) })
                }
            }
            OutlinedTextField(name, { name = it.take(40) }, label = { Text(stringResource(R.string.loan_name)) }, placeholder = { Text(typeName) }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(lender, { lender = it.take(40) }, label = { Text(stringResource(R.string.loan_lender)) }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.loan_calculate), style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Solve.entries.forEachIndexed { i, option ->
                    SegmentedButton(option == solve, onClick = { if (option != solve) switchTo(option) }, shape = SegmentedButtonDefaults.itemShape(i, Solve.entries.size), icon = {}) {
                        Text(stringResource(option.label), maxLines = 1)
                    }
                }
            }
            if (solve != Solve.AMOUNT) amountField()
            if (solve != Solve.EMI) emiField()
            Text(stringResource(R.string.loan_rate_type), style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                RateType.entries.forEachIndexed { i, option ->
                    SegmentedButton(option == rateType, onClick = { rateType = option }, shape = SegmentedButtonDefaults.itemShape(i, RateType.entries.size), icon = {}) {
                        Text(stringResource(if (option == RateType.FLAT) R.string.loan_rate_flat else R.string.loan_rate_reducing), maxLines = 1)
                    }
                }
            }
            Text(stringResource(if (rateType == RateType.FLAT) R.string.loan_rate_flat_body else R.string.loan_rate_reducing_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (solve != Solve.RATE) OutlinedTextField(
                rate, { rate = it.filter { c -> c.isDigit() || c == '.' }.take(5) }, label = { Text(stringResource(R.string.loan_rate)) },
                supportingText = { Text(stringResource(if (rate.isNotEmpty() && !rateOk) R.string.loan_error_rate else R.string.loan_rate_hint)) },
                isError = rate.isNotEmpty() && !rateOk, suffix = { Text("%") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
            )
            if (rateUnsolvable) Text(stringResource(R.string.loan_rate_unsolvable), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            // Stacked, so neither the field nor the unit labels are squeezed on narrow screens or large fonts.
            if (solve != Solve.TENURE) Column {
                OutlinedTextField(
                    tenure, { tenure = it.filter(Char::isDigit).take(3) }, label = { Text(stringResource(R.string.loan_tenure)) },
                    isError = tenure.isNotEmpty() && !tenureOk, singleLine = true,
                    supportingText = { if (tenure.isNotEmpty() && !tenureOk) Text(stringResource(R.string.loan_error_tenure)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(false, true).forEachIndexed { i, y ->
                        SegmentedButton(years == y, onClick = { years = y }, shape = SegmentedButtonDefaults.itemShape(i, 2), icon = {}) { Text(stringResource(if (y) R.string.loan_years else R.string.loan_months), maxLines = 1) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.loan_first_emi)) },
                    supportingContent = { Text(first.format(mediumDate)) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.clickable { pickingDate = true },
                )
            }
            Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.loan_paid_from)) },
                    supportingContent = { Text(incomeId?.let { id -> ledger.sources.firstOrNull { it.id == id }?.name } ?: stringResource(R.string.loan_paid_from_none)) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.clickable { picking = true },
                )
            }
            ListItem(
                headlineContent = { Text(stringResource(R.string.loan_auto_debit)) },
                supportingContent = { Text(stringResource(R.string.loan_auto_debit_body)) },
                trailingContent = { Switch(autoDebit, { autoDebit = it }) },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.clip(MaterialTheme.shapes.large),
            )
            if (solve == Solve.EMI) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.loan_use_bank_emi)) },
                    trailingContent = { Switch(override, { override = it; if (it && bankEmi.isEmpty() && computed != null) bankEmi = money.toInput(computed) }) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.clip(MaterialTheme.shapes.large),
                )
                if (override) emiField()
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().padding(top = Dimens.sm)) {
                Column(Modifier.padding(Dimens.lg)) {
                    val (title, figure) = when (solve) {
                        Solve.EMI -> R.string.loan_preview_emi to emi?.let { money.whole(it) }
                        Solve.AMOUNT -> R.string.loan_principal to p?.let { money.whole(it) }
                        Solve.TENURE -> R.string.loan_tenure to duration
                        Solve.RATE -> R.string.loan_preview_rate to rateBps?.let { stringResource(R.string.loan_rate_figure, bpsText(it)) }
                    }
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(figure ?: "—", style = MaterialTheme.typography.displaySmallEmphasized, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    if (schedule.isNotEmpty()) {
                        val interest = schedule.sumOf { it.interest }
                        LegendRow(MaterialTheme.colorScheme.tertiary, stringResource(R.string.loan_preview_interest), money.whole(interest))
                        LegendRow(MaterialTheme.colorScheme.primary, stringResource(R.string.loan_preview_total), money.whole(p!! + interest))
                        LegendRow(MaterialTheme.colorScheme.secondary, stringResource(R.string.loan_preview_ends), schedule.last().dueDate.format(mediumDate))
                        // Banks quote one or the other; showing both makes two offers comparable.
                        val other = if (rateType == RateType.FLAT) RateType.REDUCING else RateType.FLAT
                        EmiCalculator.equivalentRate(p, rateBps!!, months!!, rateType, other)?.let {
                            LegendRow(MaterialTheme.colorScheme.outline, stringResource(if (other == RateType.FLAT) R.string.loan_equiv_flat else R.string.loan_equiv_reducing), stringResource(R.string.loan_rate_figure, bpsText(it)))
                        }
                    }
                }
            }
            Button(
                onClick = {
                    val paidBefore = schedule.count { it.dueDate.isBefore(today) }
                    val loan = (existing ?: Loan(name = "", type = type, principalMinor = 0, annualRateBps = 0, tenureMonths = 1, firstEmiEpochDay = 0, emiDay = 1, emiMinor = 0, toneKey = ToneKey.INDIGO.name)).copy(
                        name = name.trim().ifEmpty { typeName }, lender = lender.trim(), type = type, principalMinor = p!!, annualRateBps = rateBps!!, tenureMonths = months!!,
                        firstEmiEpochDay = firstDue, emiDay = first.dayOfMonth, emiMinor = emi!!, emiOverridden = override || (solve == Solve.RATE && emi != computed), rateType = rateType, linkedIncomeId = incomeId,
                        autoDebit = autoDebit, paidBefore = existing?.paidBefore ?: paidBefore,
                    )
                    vm.act { saveLoan(loan) }
                    onDone()
                },
                enabled = valid,
                modifier = Modifier.fillMaxWidth().padding(top = Dimens.md).heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.common_save)) }
        }
    }
    if (pickingDate) DateDialog(firstDue, onPick = { firstDue = it }, onDismiss = { pickingDate = false })
    if (picking) PaidFromSheet(incomeId, ledger.sources, ledger.loans, ledger.subscriptions, onPick = { incomeId = it; picking = false }, onAddIncome = { picking = false; addingIncome = true }, onDismiss = { picking = false })
    if (addingIncome) IncomeSheet(null, onSave = { s ->
        addingIncome = false
        vm.act { val id = saveIncome(s); incomeId = id }
    }, onDismiss = { addingIncome = false })
}
