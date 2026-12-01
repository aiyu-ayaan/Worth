package com.aiyu.worth.ui.vault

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.db.VaultItem
import com.aiyu.worth.core.db.VaultType
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.label
import com.aiyu.worth.ui.util.tone

/** Add / edit a holding (04-DESIGN-SYSTEM.md §7 form sheet). Delete sits here too, so it never depends on a swipe. */
@Composable
fun VaultSheet(initial: VaultItem?, onSave: (VaultItem) -> Unit, onDelete: (VaultItem) -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current
    var type by rememberSaveable { mutableStateOf(initial?.type ?: VaultType.SAVINGS) }
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var amount by rememberSaveable { mutableStateOf(initial?.let { money.toInput(it.amountMinor) } ?: "") }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    val parsed = money.parse(amount)
    // A blank name falls back to the kind ("Gold"), so a quick entry needs only a value.
    val typeLabel = stringResource(type.label)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = Dimens.lg).padding(bottom = Dimens.lg), verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
            Text(stringResource(if (initial == null) R.string.vault_add else R.string.vault_edit), style = MaterialTheme.typography.headlineSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.sm), contentPadding = PaddingValues(vertical = Dimens.xs)) {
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
            OutlinedTextField(
                amount, { amount = it.filter { c -> c.isDigit() || c == '.' }.take(14) },
                label = { Text(stringResource(R.string.vault_value)) },
                supportingText = { Text(stringResource(R.string.vault_value_hint)) },
                prefix = { Text(money.symbol) },
                singleLine = true,
                isError = amount.isNotEmpty() && parsed == null,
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
                Button(
                    onClick = {
                        onSave(
                            (initial ?: VaultItem(name = "", type = type, amountMinor = 0, toneKey = type.tone.name)).copy(
                                name = name.trim().ifEmpty { typeLabel },
                                type = type,
                                amountMinor = parsed!!,
                                note = note.trim(),
                                toneKey = type.tone.name,
                            )
                        )
                    },
                    enabled = parsed != null,
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.common_save)) }
            }
        }
    }
}
