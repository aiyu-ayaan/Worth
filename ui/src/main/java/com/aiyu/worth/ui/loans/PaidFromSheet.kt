package com.aiyu.worth.ui.loans

import com.aiyu.worth.core.db.Subscription
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.db.IncomeSource
import com.aiyu.worth.core.db.Loan
import com.aiyu.worth.core.money.takeHome
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.toneOf

/** Single choice: which income pays this EMI (05-SCREENS-AND-MOTION.md §5a). Includes None and inline Add income. */
@Composable
fun PaidFromSheet(selected: Long?, incomes: List<IncomeSource>, loans: List<Loan>, subscriptions: List<Subscription>, onPick: (Long?) -> Unit, onAddIncome: () -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dimens.lg).padding(bottom = Dimens.xl), verticalArrangement = Arrangement.spacedBy(Dimens.xxs)) {
            Text(stringResource(R.string.paid_from_title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.paid_from_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = Dimens.md))
            val rows: List<IncomeSource?> = incomes + null
            rows.forEachIndexed { i, s ->
                val shape = groupedShape(i, rows.size + 1)
                ListItem(
                    headlineContent = { Text(s?.name ?: stringResource(R.string.common_none)) },
                    supportingContent = s?.let { { Text(stringResource(R.string.paid_from_take_home, money.whole(takeHome(it, loans, subscriptions)))) } },
                    leadingContent = { if (s != null) ToneIcon(s.type.icon, toneOf(s.toneKey), size = 40.dp) else Icon(Icons.Rounded.LinkOff, null) },
                    trailingContent = { RadioButton(selected = s?.id == selected, onClick = null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.clip(shape).selectable(s?.id == selected, role = Role.RadioButton) { onPick(s?.id) },
                )
            }
            ListItem(
                headlineContent = { Text(stringResource(R.string.paid_from_add_income)) },
                leadingContent = { Icon(Icons.Rounded.Add, null) },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.clip(groupedShape(rows.size, rows.size + 1)).selectable(false, onClick = onAddIncome),
            )
        }
    }
}
