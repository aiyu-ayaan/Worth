package com.aiyu.worth.ui.income

import com.aiyu.worth.core.money.takeHome
import com.aiyu.worth.core.db.Subscription
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.aiyu.worth.core.db.IncomeSource
import com.aiyu.worth.core.db.Loan
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.toneOf

/**
 * Link many EMIs to one income at once (05-SCREENS-AND-MOTION.md §5a). Loans linked elsewhere say they will move;
 * the take-home preview updates live; Save replaces the links in one transaction.
 */
@Composable
fun LinkEmisSheet(
    income: IncomeSource,
    loans: List<Loan>,
    incomes: List<IncomeSource>,
    subscriptions: List<Subscription>,
    onSave: (List<Long>) -> Unit,
    onAddLoan: () -> Unit,
    onDismiss: () -> Unit,
) {
    val money = LocalMoney.current
    val active = loans.filter { it.closedEpochDay == null }
    var picked by rememberSaveable { mutableStateOf(active.filter { it.linkedIncomeId == income.id }.map { it.id }.toSet()) }
    val before = takeHome(income, loans, subscriptions)
    val after = takeHome(income, emptyList(), subscriptions) - active.filter { it.id in picked }.sumOf { it.emiMinor }
    val names = incomes.associate { it.id to it.name }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dimens.lg).padding(bottom = Dimens.lg)) {
            Text(stringResource(R.string.link_title, income.name), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.link_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = Dimens.xs))
            Text(
                stringResource(R.string.link_preview, money.whole(before), money.whole(after)),
                style = MaterialTheme.typography.titleMedium,
                color = if (after < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = Dimens.sm),
            )
            if (active.isEmpty()) Text(stringResource(R.string.link_empty), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = Dimens.md))
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.xxs)) {
                active.forEachIndexed { i, loan ->
                    val checked = loan.id in picked
                    val other = loan.linkedIncomeId?.takeIf { it != income.id }?.let { names[it] }
                    val shape = groupedShape(i, active.size)
                    ListItem(
                        headlineContent = { Text(loan.name) },
                        supportingContent = { Text(listOfNotNull(money.whole(loan.emiMinor), other?.let { stringResource(R.string.link_from_other, it) }).joinToString(" · ")) },
                        leadingContent = { ToneIcon(loan.type.icon, toneOf(loan.toneKey), size = 40.dp) },
                        trailingContent = { Checkbox(checked = checked, onCheckedChange = null) },
                        colors = ListItemDefaults.colors(containerColor = if (checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.clip(shape).toggleable(checked, role = Role.Checkbox) { picked = if (it) picked + loan.id else picked - loan.id },
                    )
                }
            }
            TextButton(onClick = onAddLoan, modifier = Modifier.padding(top = Dimens.xs)) { Text(stringResource(R.string.link_add_loan)) }
            Button(onClick = { onSave(picked.toList()) }, modifier = Modifier.fillMaxWidth().padding(top = Dimens.sm).heightIn(min = 56.dp)) { Text(stringResource(R.string.common_save)) }
        }
    }
}
