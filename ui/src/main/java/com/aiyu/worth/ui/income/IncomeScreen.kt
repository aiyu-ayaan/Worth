package com.aiyu.worth.ui.income

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.db.Recurrence
import com.aiyu.worth.core.money.takeHome
import com.aiyu.worth.ui.AppViewModel
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.EmptyState
import com.aiyu.worth.ui.components.LocalBottomBarInsets
import com.aiyu.worth.ui.components.MoneyText
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.components.sharedBoundsOrSelf
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.ToneKey
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.toneOf

/** Income tab (05-SCREENS-AND-MOTION.md §5). */
@Composable
fun IncomeScreen(vm: AppViewModel, ledger: Ledger, onOpen: (Long) -> Unit, onLinkUnlinked: (Long) -> Unit) {
    val money = LocalMoney.current
    var adding by rememberSaveable { mutableStateOf(false) }
    val bottom = LocalBottomBarInsets.current.content
    val activeLoans = remember(ledger) { ledger.loans.filter { it.closedEpochDay == null } }
    val unlinked = activeLoans.count { it.linkedIncomeId == null }

    val addLabel = stringResource(R.string.income_add)
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.section_income)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text(stringResource(R.string.income_add)) },
                // The alpha ExtendedFAB does not expose its text to accessibility; label it explicitly.
                modifier = Modifier.padding(bottom = bottom).semantics { contentDescription = addLabel },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Dimens.gutter, end = Dimens.gutter, top = padding.calculateTopPadding(), bottom = bottom + 96.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            if (ledger.sources.isEmpty()) {
                item { EmptyState(Icons.Rounded.Payments, ToneKey.GREEN, stringResource(R.string.income_empty_title), stringResource(R.string.income_empty_body), stringResource(R.string.income_add), { adding = true }) }
                return@LazyColumn
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh), shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().padding(bottom = Dimens.md)) {
                    Column(Modifier.padding(Dimens.xl)) {
                        Text(stringResource(R.string.income_total_expected), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(ledger.sources.filter { it.recurrence == Recurrence.MONTHLY }.sumOf { it.amountMinor }, style = MaterialTheme.typography.displaySmallEmphasized, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (unlinked > 0) {
                item {
                    AssistChip(
                        onClick = { onLinkUnlinked(ledger.sources.first().id) },
                        label = { Text(pluralStringResource(R.plurals.income_unlinked, unlinked, unlinked)) },
                        leadingIcon = { Icon(Icons.Rounded.LinkOff, null) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        modifier = Modifier.padding(bottom = Dimens.sm),
                    )
                }
            }
            val list = ledger.sources
            items(list.size, key = { list[it].id }) { i ->
                val s = list[i]
                val linked = activeLoans.filter { it.linkedIncomeId == s.id }
                val shape = groupedShape(i, list.size)
                ListItem(
                    headlineContent = { Text(s.name) },
                    supportingContent = {
                        Text(if (linked.isEmpty()) stringResource(R.string.income_no_emis) else pluralStringResource(R.plurals.income_pays_emis, linked.size, linked.size, money.whole(linked.sumOf { it.emiMinor })))
                    },
                    leadingContent = { ToneIcon(s.type.icon, toneOf(s.toneKey), size = 44.dp) },
                    trailingContent = {
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                            MoneyText(s.amountMinor, style = MaterialTheme.typography.titleSmall, animate = false)
                            if (linked.isNotEmpty()) Text(stringResource(R.string.income_take_home, money.whole(takeHome(s, ledger.loans))), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.animateItem().sharedBoundsOrSelf(SharedKeys.income(s.id), shape).clip(shape).clickable { onOpen(s.id) },
                )
            }
        }
    }
    if (adding) IncomeSheet(null, onSave = { vm.act { saveIncome(it) }; adding = false }, onDismiss = { adding = false })
}
