package com.aiyu.worth.ui.vault

import com.aiyu.worth.ui.components.rememberDialogPresenter
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import android.app.DatePickerDialog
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.db.Compounding
import com.aiyu.worth.core.db.VaultItem
import com.aiyu.worth.core.db.VaultType
import com.aiyu.worth.core.money.vaultValueOn
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.LocalToday
import com.aiyu.worth.ui.components.mediumDate
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.label
import com.aiyu.worth.ui.util.tone
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Add / edit a holding (04-DESIGN-SYSTEM.md §7 form sheet). Optional goal; optional interest terms (D25) for FDs,
 * RDs and other deposits, with a live "worth today / at maturity" preview. Delete sits here too, so it never depends
 * on a swipe.
 */
@Composable
fun VaultSheet(initial: VaultItem?, onSave: (VaultItem) -> Unit, onDelete: (VaultItem) -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current
    val today = LocalToday.current
    val context = LocalContext.current
    val showDialog = rememberDialogPresenter()
    var type by rememberSaveable { mutableStateOf(initial?.type ?: VaultType.SAVINGS) }
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var amount by rememberSaveable { mutableStateOf(initial?.let { money.toInput(it.amountMinor) } ?: "") }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    var goal by rememberSaveable { mutableStateOf(initial?.goalMinor?.let { money.toInput(it) } ?: "") }
    var grows by rememberSaveable { mutableStateOf(initial?.grows ?: false) }
    var rate by rememberSaveable { mutableStateOf(initial?.rateBps?.let { BigDecimal(it).movePointLeft(2).stripTrailingZeros().toPlainString() } ?: "") }
    var compounding by rememberSaveable { mutableStateOf(initial?.compounding ?: Compounding.QUARTERLY) }
    var start by rememberSaveable { mutableLongStateOf(initial?.startEpochDay ?: today.toEpochDay()) }
    var tenure by rememberSaveable { mutableStateOf(initial?.let { i -> i.maturityEpochDay?.let { java.time.temporal.ChronoUnit.MONTHS.between(LocalDate.ofEpochDay(i.startEpochDay ?: it), LocalDate.ofEpochDay(it)).toString() } } ?: "") }
    var deposit by rememberSaveable { mutableStateOf(initial?.monthlyDepositMinor?.takeIf { it > 0 }?.let { money.toInput(it) } ?: "") }

    val parsed = money.parse(amount)
    val goalMinor = money.parse(goal)?.takeIf { it > 0 }
    // "7.1" % → 710 basis points; null when blank or not a number.
    val rateBps = rate.trim().takeIf { it.isNotEmpty() }?.let { runCatching { BigDecimal(it).movePointRight(2).toInt() }.getOrNull() }?.takeIf { it in 1..10_000 }
    val depositMinor = money.parse(deposit) ?: 0L
    val tenureMonths = tenure.toIntOrNull()?.takeIf { it in 1..600 }
    val typeLabel = stringResource(type.label)
    val valid = parsed != null && (!grows || rateBps != null) && (goal.isBlank() || goalMinor != null)

    fun build(): VaultItem {
        val startDay = LocalDate.ofEpochDay(start)
        return (initial ?: VaultItem(name = "", type = type, amountMinor = 0, toneKey = type.tone.name)).copy(
            name = name.trim().ifEmpty { typeLabel },
            type = type,
            amountMinor = parsed ?: 0,
            note = note.trim(),
            toneKey = type.tone.name,
            goalMinor = goalMinor,
            rateBps = if (grows) rateBps else null,
            compounding = if (grows) compounding else null,
            startEpochDay = if (grows) start else null,
            maturityEpochDay = if (grows) tenureMonths?.let { startDay.plusMonths(it.toLong()).toEpochDay() } else null,
            monthlyDepositMinor = if (grows) depositMinor else 0,
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dimens.lg).padding(bottom = Dimens.lg),
            verticalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            Text(stringResource(if (initial == null) R.string.vault_add else R.string.vault_edit), style = MaterialTheme.typography.headlineSmall)
            // Scrolled so the selected kind is in view when editing (Gold sits past the screen edge otherwise).
            val chips = rememberLazyListState()
            LaunchedEffect(Unit) { chips.scrollToItem(VaultType.entries.indexOf(type)) }
            LazyRow(state = chips, horizontalArrangement = Arrangement.spacedBy(Dimens.sm), contentPadding = PaddingValues(vertical = Dimens.xs)) {
                items(VaultType.entries) { t ->
                    FilterChip(t == type, onClick = { type = t }, label = { Text(stringResource(t.label)) }, leadingIcon = { Icon(t.icon, null) })
                }
            }
            OutlinedTextField(
                name, { name = it.take(40) },
                label = { Text(stringResource(R.string.vault_name)) },
                placeholder = { Text(typeLabel) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.vault_grows)) },
                supportingContent = { Text(stringResource(R.string.vault_grows_hint)) },
                trailingContent = { Switch(grows, onCheckedChange = null) },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().toggleable(grows, role = Role.Switch) { grows = it },
            )

            OutlinedTextField(
                amount, { amount = it.filter { c -> c.isDigit() || c == '.' }.take(14) },
                label = { Text(stringResource(if (grows) R.string.vault_lump_sum else R.string.vault_value)) },
                supportingText = { Text(stringResource(if (grows) R.string.vault_lump_sum_hint else R.string.vault_value_hint)) },
                prefix = { Text(money.symbol) },
                singleLine = true,
                isError = amount.isNotEmpty() && parsed == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            AnimatedVisibility(grows) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        OutlinedTextField(
                            rate, { rate = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                            label = { Text(stringResource(R.string.vault_rate)) },
                            suffix = { Text("%") },
                            singleLine = true,
                            isError = rate.isNotEmpty() && rateBps == null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            tenure, { tenure = it.filter(Char::isDigit).take(3) },
                            label = { Text(stringResource(R.string.vault_tenure)) },
                            placeholder = { Text(stringResource(R.string.vault_tenure_open)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(stringResource(R.string.vault_compounding), style = MaterialTheme.typography.labelLarge)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        Compounding.entries.forEachIndexed { i, cmp ->
                            SegmentedButton(cmp == compounding, onClick = { compounding = cmp }, shape = SegmentedButtonDefaults.itemShape(i, Compounding.entries.size)) {
                                Text(stringResource(cmp.label), maxLines = 1)
                            }
                        }
                    }
                    AssistChip(
                        onClick = {
                            val d = LocalDate.ofEpochDay(start)
                            showDialog(DatePickerDialog(context, { _, y, m, dd -> start = LocalDate.of(y, m + 1, dd).toEpochDay() }, d.year, d.monthValue - 1, d.dayOfMonth))
                        },
                        label = { Text(stringResource(R.string.vault_started, LocalDate.ofEpochDay(start).format(mediumDate))) },
                        leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null) },
                    )
                    OutlinedTextField(
                        deposit, { deposit = it.filter { c -> c.isDigit() || c == '.' }.take(12) },
                        label = { Text(stringResource(R.string.vault_monthly_deposit)) },
                        supportingText = { Text(stringResource(R.string.vault_monthly_deposit_hint)) },
                        prefix = { Text(money.symbol) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (rateBps != null && parsed != null) {
                        val item = build()
                        val now = vaultValueOn(item, today)
                        val atEnd = item.maturityEpochDay?.let { vaultValueOn(item, LocalDate.ofEpochDay(it)) }
                        Text(
                            stringResource(R.string.vault_preview_now, money.whole(now)) +
                                (atEnd?.let { " · " + stringResource(R.string.vault_preview_maturity, money.whole(it), LocalDate.ofEpochDay(item.maturityEpochDay!!).format(mediumDate)) } ?: ""),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            OutlinedTextField(
                goal, { goal = it.filter { c -> c.isDigit() || c == '.' }.take(14) },
                label = { Text(stringResource(R.string.vault_goal)) },
                supportingText = { Text(stringResource(R.string.vault_goal_hint)) },
                prefix = { Text(money.symbol) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                note, { note = it.take(80) },
                label = { Text(stringResource(R.string.vault_note)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth().padding(top = Dimens.sm), horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                if (initial != null) {
                    OutlinedButton(
                        onClick = { onDelete(initial) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.heightIn(min = 56.dp),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null)
                        Text(stringResource(R.string.common_delete), Modifier.padding(start = Dimens.sm))
                    }
                }
                Button(onClick = { onSave(build()) }, enabled = valid, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text(stringResource(R.string.common_save)) }
            }
        }
    }
}

val Compounding.label: Int get() = when (this) {
    Compounding.MONTHLY -> R.string.compounding_monthly
    Compounding.QUARTERLY -> R.string.compounding_quarterly
    Compounding.HALF_YEARLY -> R.string.compounding_half_yearly
    Compounding.YEARLY -> R.string.compounding_yearly
}
