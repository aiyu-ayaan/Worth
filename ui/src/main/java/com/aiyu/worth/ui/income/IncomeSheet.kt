package com.aiyu.worth.ui.income

import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import com.aiyu.worth.core.money.MonthKey
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.Switch
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItem
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.db.IncomeSource
import com.aiyu.worth.core.db.IncomeType
import com.aiyu.worth.core.db.Recurrence
import com.aiyu.worth.core.money.payCycle
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.ToneKey
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.label
import java.time.LocalDate

/** Add / edit an income source. The amount is what is credited to the account (net), so "left" is honest. */
@Composable
fun IncomeSheet(initial: IncomeSource?, onSave: (IncomeSource) -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current
    val defaultName = stringResource(R.string.income_name_default)
    var type by rememberSaveable { mutableStateOf(initial?.type ?: IncomeType.SALARY) }
    var name by rememberSaveable { mutableStateOf(initial?.name ?: defaultName) }
    var amount by rememberSaveable { mutableStateOf(initial?.let { money.toInput(it.amountMinor) } ?: "") }
    var recurrence by rememberSaveable { mutableStateOf(initial?.recurrence ?: Recurrence.MONTHLY) }
    var payDay by rememberSaveable { mutableStateOf((initial?.payDay ?: 1).toString()) }
    var hasExtra by rememberSaveable { mutableStateOf((initial?.extraEveryMonths ?: 0) > 0) }
    var extra by rememberSaveable { mutableStateOf(initial?.extraMinor?.takeIf { it > 0 }?.let { money.toInput(it) } ?: "") }
    var every by rememberSaveable { mutableIntStateOf(initial?.extraEveryMonths?.takeIf { it > 0 } ?: 3) }
    val thisMonth = remember { MonthKey.of(LocalDate.now()) }
    var firstExtra by rememberSaveable { mutableIntStateOf(initial?.extraStartMonth ?: thisMonth.value) }
    val extraMinor = money.parse(extra)?.takeIf { it > 0 }
    val parsed = money.parse(amount)
    val day = payDay.toIntOrNull()
    val valid = name.isNotBlank() && (parsed ?: 0) > 0 && day != null && day in 1..31 && (!hasExtra || recurrence != Recurrence.MONTHLY || extraMinor != null)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dimens.lg).padding(bottom = Dimens.lg), verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
            Text(stringResource(if (initial == null) R.string.income_add else R.string.income_edit), style = MaterialTheme.typography.headlineSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.sm), contentPadding = PaddingValues(vertical = Dimens.xs)) {
                items(IncomeType.entries) { t ->
                    FilterChip(t == type, onClick = { type = t }, label = { Text(stringResource(t.label)) }, leadingIcon = { Icon(t.icon, null) })
                }
            }
            OutlinedTextField(name, { name = it.take(40) }, label = { Text(stringResource(R.string.income_name)) }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth())
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Recurrence.entries.forEachIndexed { i, r ->
                    SegmentedButton(r == recurrence, onClick = { recurrence = r }, shape = SegmentedButtonDefaults.itemShape(i, Recurrence.entries.size)) {
                        Text(stringResource(if (r == Recurrence.MONTHLY) R.string.income_monthly else R.string.income_one_time))
                    }
                }
            }
            OutlinedTextField(
                amount, { amount = it.filter { c -> c.isDigit() || c == '.' }.take(12) },
                label = { Text(stringResource(if (recurrence == Recurrence.MONTHLY) R.string.income_amount else R.string.income_amount_one_time)) },
                supportingText = { Text(stringResource(R.string.income_amount_hint)) },
                prefix = { Text(money.symbol) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            if (recurrence == Recurrence.MONTHLY) {
                OutlinedTextField(
                    payDay, { payDay = it.filter(Char::isDigit).take(2) },
                    label = { Text(stringResource(R.string.income_pay_day)) },
                    singleLine = true,
                    isError = day == null || day !in 1..31,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                // Variable pay (D25): e.g. ₹6,000 more every 3 months.
                ListItem(
                    headlineContent = { Text(stringResource(R.string.income_extra)) },
                    supportingContent = { Text(stringResource(R.string.income_extra_hint)) },
                    trailingContent = { Switch(hasExtra, onCheckedChange = null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.toggleable(hasExtra, role = Role.Switch) { hasExtra = it },
                )
                AnimatedVisibility(hasExtra) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        OutlinedTextField(
                            extra, { extra = it.filter { c -> c.isDigit() || c == '.' }.take(12) },
                            label = { Text(stringResource(R.string.income_extra_amount)) },
                            prefix = { Text(money.symbol) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(stringResource(R.string.income_extra_every), style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                            items(listOf(1, 2, 3, 4, 6, 12)) { n ->
                                FilterChip(n == every, onClick = { every = n }, label = { Text(pluralStringResource(R.plurals.income_every_months, n, n)) })
                            }
                        }
                        Text(stringResource(R.string.income_extra_first), style = MaterialTheme.typography.labelLarge)
                        // This month and the next 11; an earlier start month (editing) stays listed first.
                        val months = remember(firstExtra) { ((listOf(MonthKey(firstExtra)).filter { it < thisMonth }) + (0..11).map { thisMonth + it }) }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                            items(months, key = { it.value }) { m ->
                                FilterChip(m.value == firstExtra, onClick = { firstExtra = m.value }, label = { Text(m.yearMonth.format(java.time.format.DateTimeFormatter.ofPattern("MMM yyyy"))) })
                            }
                        }
                    }
                }
            }
            Button(
                onClick = {
                    val today = LocalDate.now()
                    // A new monthly income starts at the pay cycle containing today, so earlier months show no income.
                    val start = if (recurrence == Recurrence.MONTHLY) payCycle(day!!, today).start else today
                    onSave(
                        (initial ?: IncomeSource(name = "", type = type, amountMinor = 0, recurrence = recurrence, payDay = 1, startEpochDay = start.toEpochDay(), toneKey = ToneKey.GREEN.name))
                            .copy(
                                name = name.trim(), type = type, amountMinor = parsed!!, recurrence = recurrence,
                                payDay = if (recurrence == Recurrence.MONTHLY) day!! else today.dayOfMonth,
                                extraMinor = if (hasExtra && recurrence == Recurrence.MONTHLY) extraMinor ?: 0 else 0,
                                extraEveryMonths = if (hasExtra && recurrence == Recurrence.MONTHLY) every else 0,
                                extraStartMonth = if (hasExtra && recurrence == Recurrence.MONTHLY) firstExtra else null,
                                startEpochDay = initial?.startEpochDay ?: start.toEpochDay(),
                            )
                    )
                },
                enabled = valid,
                modifier = Modifier.fillMaxWidth().padding(top = Dimens.sm).heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.common_save)) }
        }
    }
}
