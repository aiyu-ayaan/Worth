package com.aiyu.worth.ui.expenses

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.aiyu.worth.ui.components.rememberDialogPresenter
import android.app.DatePickerDialog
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.aiyu.worth.ui.income.IncomeSheet
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.db.Category
import com.aiyu.worth.core.db.Expense
import com.aiyu.worth.core.db.IncomeSource
import com.aiyu.worth.core.db.IncomeType
import com.aiyu.worth.core.db.PayMethod
import com.aiyu.worth.core.money.MonthKey
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.mediumDate
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.tabular
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.label
import java.time.LocalDate

/**
 * Quick-add / edit expense (05-SCREENS-AND-MOTION.md §7). Keypad first, then category, paid from, date, method.
 * Default paid-from: last used income, else the first salary (D21).
 */
@Composable
fun ExpenseSheet(
    initial: Expense?,
    categories: List<Category>,
    incomes: List<IncomeSource>,
    lastPaidFrom: Long?,
    /** Creates an income from inside the sheet and returns its id, so Paid from can never stay empty. */
    addIncome: suspend (IncomeSource) -> Long,
    onSave: (Expense) -> Unit,
    onDismiss: () -> Unit,
    /** Pre-filled amount for a new expense ("Buy and log it" from the afford check). */
    initialAmount: Long? = null,
) {
    val money = LocalMoney.current
    val today = LocalDate.now()
    var amount by rememberSaveable { mutableStateOf(initial?.let { money.toInput(it.amountMinor) } ?: initialAmount?.let { money.toInput(it) } ?: "") }
    var categoryId by rememberSaveable { mutableLongStateOf(initial?.categoryId ?: categories.firstOrNull()?.id ?: 0L) }
    // Paid from is mandatory (D21): last used income by default, the user can pick another.
    val defaultIncome = initial?.incomeId?.takeIf { id -> incomes.any { it.id == id } }
        ?: lastPaidFrom?.takeIf { id -> incomes.any { it.id == id } }
        ?: incomes.firstOrNull { it.type == IncomeType.SALARY }?.id
        ?: incomes.firstOrNull()?.id
    var incomeId by rememberSaveable { mutableStateOf(defaultIncome) }
    var addingIncome by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var day by rememberSaveable { mutableLongStateOf(initial?.spentEpochDay ?: today.toEpochDay()) }
    var method by rememberSaveable { mutableStateOf(initial?.method ?: PayMethod.UPI) }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    val parsed = money.parse(amount)
    val context = LocalContext.current
    val showDialog = rememberDialogPresenter()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dimens.lg).padding(bottom = Dimens.lg)) {
            Text(
                stringResource(if (initial == null) R.string.expense_add else R.string.expense_edit),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                (money.symbol + amount.ifEmpty { "0" }),
                style = MaterialTheme.typography.displayMediumEmphasized.tabular(),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = Dimens.md),
            )
            Keypad(fraction = money.fractionDigits > 0) { key ->
                amount = when (key) {
                    "<" -> amount.dropLast(1)
                    "C" -> ""
                    "." -> if ('.' in amount) amount else amount.ifEmpty { "0" } + "."
                    else -> {
                        val next = if (amount == "0") key else amount + key
                        val decimals = next.substringAfter('.', "").length
                        if (decimals > money.fractionDigits || next.substringBefore('.').length > 9) amount else next
                    }
                }
            }

            Label(R.string.expense_category)
            ChipRow(categories.filterNot { it.archived }, { it.id == categoryId }, { categoryId = it.id }) { c ->
                Icon(c.icon, contentDescription = null)
                Text(c.name)
            }
            Label(R.string.expense_paid_from)
            if (incomes.isEmpty()) {
                Text(stringResource(R.string.expense_paid_from_needed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            ChipRow(incomes + listOf<IncomeSource?>(null), { it != null && it.id == incomeId }, { if (it == null) addingIncome = true else incomeId = it.id }) { s ->
                Icon(s?.type?.icon ?: Icons.Rounded.Add, contentDescription = null)
                Text(s?.name ?: stringResource(R.string.expense_add_income))
            }
            Label(R.string.expense_method)
            ChipRow(PayMethod.entries, { it == method }, { method = it }) { Text(stringResource(it.label)) }

            FlowRow(Modifier.padding(top = Dimens.md), horizontalArrangement = Arrangement.spacedBy(Dimens.sm), itemVerticalAlignment = Alignment.CenterVertically) {
                val date = LocalDate.ofEpochDay(day)
                FilterChip(date == today, onClick = { day = today.toEpochDay() }, label = { Text(stringResource(R.string.common_today)) })
                FilterChip(date == today.minusDays(1), onClick = { day = today.minusDays(1).toEpochDay() }, label = { Text(stringResource(R.string.common_yesterday)) })
                val other = date != today && date != today.minusDays(1)
                FilterChip(other, onClick = {
                    showDialog(DatePickerDialog(context, { _, y, m, d -> day = LocalDate.of(y, m + 1, d).toEpochDay() }, date.year, date.monthValue - 1, date.dayOfMonth))
                }, label = { Text(if (other) date.format(mediumDate) else stringResource(R.string.common_pick_date)) })
            }
            OutlinedTextField(
                note, { note = it.take(80) },
                label = { Text(stringResource(R.string.expense_note)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().padding(top = Dimens.sm),
            )
            Button(
                onClick = {
                    val date = LocalDate.ofEpochDay(day)
                    onSave(
                        (initial ?: Expense(amountMinor = 0, categoryId = 0, spentEpochDay = 0, month = 0, method = method, incomeId = null)).copy(
                            amountMinor = parsed ?: 0, categoryId = categoryId, spentEpochDay = day, month = MonthKey.of(date).value,
                            method = method, incomeId = incomeId, note = note.trim(),
                        )
                    )
                },
                enabled = (parsed ?: 0) > 0 && categoryId != 0L && incomeId != null,
                modifier = Modifier.fillMaxWidth().padding(top = Dimens.lg).heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.common_save)) }
        }
    }
    if (addingIncome) IncomeSheet(null, onSave = { src ->
        addingIncome = false
        scope.launch { incomeId = addIncome(src) }
    }, onDismiss = { addingIncome = false })
}



@Composable
private fun Label(res: Int) = Text(
    stringResource(res),
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(top = Dimens.md, bottom = Dimens.xs),
)

@Composable
private fun <T> ChipRow(items: List<T>, selected: (T) -> Boolean, onSelect: (T) -> Unit, content: @Composable (T) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.sm), contentPadding = PaddingValues(end = Dimens.lg)) {
        items(items) { item ->
            FilterChip(selected(item), onClick = { onSelect(item) }, label = {
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.xs), verticalAlignment = Alignment.CenterVertically) { content(item) }
            })
        }
    }
}

/** 4×3 keypad; long-press is avoided for accessibility: a C key clears. */
@Composable
private fun Keypad(fraction: Boolean, onKey: (String) -> Unit) {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(if (fraction) "." else "C", "0", "<"))
    val backLabel = stringResource(R.string.cd_backspace)
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                row.forEach { key ->
                    FilledTonalButton(
                        onClick = { onKey(key) },
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp).then(if (key == "<") Modifier.semantics { contentDescription = backLabel } else Modifier),
                    ) {
                        if (key == "<") Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = null)
                        else Text(key, style = MaterialTheme.typography.titleLarge.tabular())
                    }
                }
            }
        }
    }
}
