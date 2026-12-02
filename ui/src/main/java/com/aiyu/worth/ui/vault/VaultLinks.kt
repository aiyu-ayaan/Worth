package com.aiyu.worth.ui.vault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.db.VaultItem
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.SectionHeader
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.loans.cycleLabel
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.toneOf

/**
 * Tick the loans and subscriptions that belong to [item] (D31). A ticked loan counts in net worth; unticking one
 * that was linked here also stops it counting. Closed loans and cancelled subscriptions stay as they are.
 */
@Composable
fun VaultLinkSheet(item: VaultItem, ledger: Ledger, onSave: (loanIds: List<Long>, subscriptionIds: List<Long>) -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current
    val loans = ledger.loans.filter { it.closedEpochDay == null }
    val subs = ledger.subscriptions.filter { it.cancelledEpochDay == null }
    // Seeded with everything linked here, hidden (closed / cancelled) ones too, so saving never drops them.
    var pickedLoans by rememberSaveable { mutableStateOf(ledger.loans.filter { it.vaultItemId == item.id }.map { it.id }.toSet()) }
    var pickedSubs by rememberSaveable { mutableStateOf(ledger.subscriptions.filter { it.vaultItemId == item.id }.map { it.id }.toSet()) }
    val names = ledger.vault.associate { it.id to it.name }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dimens.lg).padding(bottom = Dimens.lg),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            Text(stringResource(R.string.vault_link_title, item.name), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.vault_link_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (loans.isEmpty() && subs.isEmpty()) Text(stringResource(R.string.vault_link_empty), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = Dimens.md))
            if (loans.isNotEmpty()) SectionHeader(stringResource(R.string.section_loans))
            loans.forEachIndexed { i, loan ->
                val checked = loan.id in pickedLoans
                val other = loan.vaultItemId?.takeIf { it != item.id }?.let { names[it] }
                LinkChoice(
                    checked, i, loans.size, loan.name,
                    listOfNotNull(money.whole(loan.emiMinor), other?.let { stringResource(R.string.link_from_other, it) }).joinToString(" · "),
                    leading = { ToneIcon(loan.type.icon, toneOf(loan.toneKey), size = 40.dp) },
                ) { pickedLoans = if (it) pickedLoans + loan.id else pickedLoans - loan.id }
            }
            if (subs.isNotEmpty()) SectionHeader(stringResource(R.string.vault_link_costs))
            subs.forEachIndexed { i, s ->
                val checked = s.id in pickedSubs
                val other = s.vaultItemId?.takeIf { it != item.id }?.let { names[it] }
                LinkChoice(
                    checked, i, subs.size, s.name,
                    listOfNotNull(money.whole(s.amountMinor), stringResource(cycleLabel(s.everyMonths)), other?.let { stringResource(R.string.link_from_other, it) }).joinToString(" · "),
                    leading = { ToneIcon(Icons.Rounded.Autorenew, toneOf(s.toneKey), size = 40.dp) },
                ) { pickedSubs = if (it) pickedSubs + s.id else pickedSubs - s.id }
            }
            Button(onClick = { onSave(pickedLoans.toList(), pickedSubs.toList()) }, modifier = Modifier.fillMaxWidth().padding(top = Dimens.md).heightIn(min = 56.dp)) {
                Text(stringResource(R.string.common_save))
            }
        }
    }
}

@Composable
private fun LinkChoice(checked: Boolean, index: Int, count: Int, title: String, detail: String, leading: @Composable () -> Unit, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(detail) },
        leadingContent = leading,
        trailingContent = { Checkbox(checked = checked, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = if (checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.clip(groupedShape(index, count)).toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
    )
}
