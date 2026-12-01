package com.aiyu.worth.ui.loans

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.db.Subscription
import com.aiyu.worth.core.money.monthlyCost
import com.aiyu.worth.core.money.nextCharge
import com.aiyu.worth.core.money.resumed
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.EmptyState
import com.aiyu.worth.ui.components.LocalToday
import com.aiyu.worth.ui.components.MoneyText
import com.aiyu.worth.ui.components.SectionHeader
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.components.mediumDate
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.ToneKey
import com.aiyu.worth.ui.theme.tabular
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.MoneyFormat
import com.aiyu.worth.ui.util.toneOf
import java.time.LocalDate

/** Charge cycles offered, in months. */
private val CYCLES = listOf(1, 3, 6, 12)

fun cycleLabel(everyMonths: Int): Int = when (everyMonths) {
    1 -> R.string.sub_monthly
    3 -> R.string.sub_quarterly
    6 -> R.string.sub_half_yearly
    else -> R.string.sub_yearly
}

/** Subscriptions tab of the Loans screen (05-SCREENS-AND-MOTION.md §6): monthly cost, then running and cancelled. */
fun LazyListScope.subscriptionItems(ledger: Ledger, today: LocalDate, money: MoneyFormat, onOpen: (Subscription) -> Unit, onAdd: () -> Unit) {
    if (ledger.subscriptions.isEmpty()) {
        item(key = "subEmpty") { EmptyState(Icons.Rounded.Autorenew, ToneKey.PURPLE, stringResource(R.string.sub_empty_title), stringResource(R.string.sub_empty_body), stringResource(R.string.sub_add), onAdd) }
        return
    }
    val (running, cancelled) = ledger.subscriptions.partition { it.cancelledEpochDay == null }
    item(key = "subTotal") {
        val monthly = running.sumOf { it.monthlyCost }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh), shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().padding(bottom = Dimens.md)) {
            Column(Modifier.padding(Dimens.xl), verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                Text(stringResource(R.string.sub_per_month), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MoneyText(monthly, style = MaterialTheme.typography.headlineMediumEmphasized, color = MaterialTheme.colorScheme.primary)
                Text(
                    pluralStringResource(R.plurals.sub_running, running.size, running.size) + " · " +
                        stringResource(R.string.sub_per_year, money.whole(running.sumOf { it.amountMinor * 12 / it.everyMonths.coerceAtLeast(1) })),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    val incomes = ledger.sources.associate { it.id to it.name }
    listOf(R.string.loan_active to running, R.string.sub_cancelled to cancelled).forEach { (title, list) ->
        if (list.isEmpty()) return@forEach
        item(key = "subHeader$title") { SectionHeader(stringResource(title)) }
        items(list.size, key = { "sub" + list[it].id }) { i ->
            val s = list[i]
            val shape = groupedShape(i, list.size)
            val date = s.nextCharge(today)?.let { stringResource(R.string.sub_next, it.format(mediumDate)) }
                ?: stringResource(R.string.sub_ended, LocalDate.ofEpochDay(s.cancelledEpochDay ?: s.startEpochDay).format(mediumDate))
            ListItem(
                headlineContent = { Text(s.name) },
                supportingContent = { Text(listOfNotNull(stringResource(cycleLabel(s.everyMonths)), date, s.linkedIncomeId?.let { incomes[it] }).joinToString(" · ")) },
                leadingContent = { ToneIcon(Icons.Rounded.Autorenew, toneOf(s.toneKey), size = 44.dp) },
                trailingContent = { Text(money.whole(s.amountMinor), style = MaterialTheme.typography.titleSmall.tabular()) },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.animateItem().clip(shape).clickable(role = Role.Button) { onOpen(s) },
            )
        }
    }
}

/** Add / edit a subscription (D32). Cancel keeps the past charges; delete removes it from every month. */
@Composable
fun SubscriptionSheet(initial: Subscription?, ledger: Ledger, onSave: (Subscription) -> Unit, onDelete: (Subscription) -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current
    val today = LocalToday.current
    val context = LocalContext.current
    val showDialog = com.aiyu.worth.ui.components.rememberDialogPresenter()
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var amount by rememberSaveable { mutableStateOf(initial?.let { money.toInput(it.amountMinor) } ?: "") }
    var every by rememberSaveable { mutableIntStateOf(initial?.everyMonths ?: 1) }
    var start by rememberSaveable { mutableLongStateOf(initial?.startEpochDay ?: today.toEpochDay()) }
    var incomeId by rememberSaveable { mutableStateOf(if (initial != null) initial.linkedIncomeId else ledger.sources.singleOrNull()?.id) }
    var itemId by rememberSaveable { mutableStateOf(initial?.vaultItemId) }
    val parsed = money.parse(amount)?.takeIf { it > 0 }
    val valid = name.isNotBlank() && parsed != null

    fun build() = (initial ?: Subscription(name = "", amountMinor = 0, everyMonths = 1, startEpochDay = 0, toneKey = ToneKey.PURPLE.name))
        .copy(name = name.trim(), amountMinor = parsed ?: 0, everyMonths = every, startEpochDay = start, linkedIncomeId = incomeId, vaultItemId = itemId)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dimens.lg).padding(bottom = Dimens.lg),
            verticalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            Text(stringResource(if (initial == null) R.string.sub_add else R.string.sub_edit), style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                name, { name = it.take(40) }, label = { Text(stringResource(R.string.sub_name)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                amount, { amount = it.filter { c -> c.isDigit() || c == '.' }.take(12) }, label = { Text(stringResource(R.string.sub_amount)) },
                prefix = { Text(money.symbol) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
            )
            ChipPicker(R.string.sub_cycle, CYCLES, every, { stringResource(cycleLabel(it)) }) { every = it }
            val first = LocalDate.ofEpochDay(start)
            AssistChip(
                onClick = { showDialog(DatePickerDialog(context, { _, y, m, d -> start = LocalDate.of(y, m + 1, d).toEpochDay() }, first.year, first.monthValue - 1, first.dayOfMonth)) },
                label = { Text(stringResource(R.string.sub_first_charge, first.format(mediumDate))) },
                leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null) },
            )
            if (ledger.sources.isNotEmpty()) {
                val none = stringResource(R.string.common_none)
                ChipPicker(R.string.loan_paid_from, listOf<Long?>(null) + ledger.sources.map { it.id }, incomeId, { id -> ledger.sources.firstOrNull { it.id == id }?.name ?: none }) { incomeId = it }
            }
            if (ledger.vault.isNotEmpty()) {
                val none = stringResource(R.string.common_none)
                ChipPicker(R.string.vault_holding, listOf<Long?>(null) + ledger.vault.map { it.id }, itemId, { id -> ledger.vault.firstOrNull { it.id == id }?.name ?: none }) { itemId = it }
            }
            Text(stringResource(R.string.sub_counted_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (initial != null) {
                OutlinedButton(
                    onClick = { onSave(if (initial.cancelledEpochDay == null) build().copy(cancelledEpochDay = today.toEpochDay()) else build().resumed(today)) },
                    enabled = valid, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(stringResource(if (initial.cancelledEpochDay == null) R.string.sub_cancel else R.string.sub_resume)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                if (initial != null) {
                    OutlinedButton(onClick = { onDelete(initial) }, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error), modifier = Modifier.heightIn(min = 56.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = null)
                        Text(stringResource(R.string.common_delete), Modifier.padding(start = Dimens.sm))
                    }
                }
                Button(onClick = { onSave(build()) }, enabled = valid, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text(stringResource(R.string.common_save)) }
            }
        }
    }
}

/** A labelled single-choice chip row that scrolls sideways, so it fits any width. */
@Composable
private fun <T> ChipPicker(label: Int, options: List<T>, selected: T, text: @Composable (T) -> String, onPick: (T) -> Unit) {
    Column {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.sm), contentPadding = PaddingValues(end = Dimens.lg)) {
            items(options) { option -> FilterChip(option == selected, onClick = { onPick(option) }, label = { Text(text(option)) }) }
        }
    }
}
