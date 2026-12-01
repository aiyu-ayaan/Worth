@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class) // fillMaxRowHeight

package com.aiyu.worth.ui.vault

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.FlowRow
import com.aiyu.worth.ui.components.isTightWidth
import com.aiyu.worth.core.money.loanStatus
import com.aiyu.worth.ui.components.sharedBoundsOrSelf
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.core.money.vaultValueOn
import com.aiyu.worth.ui.components.LocalToday
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.lazy.rememberLazyListState
import com.aiyu.worth.ui.navigation.Tab
import com.aiyu.worth.ui.components.TabScrollEffects
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.db.VaultItem
import com.aiyu.worth.core.db.VaultType
import com.aiyu.worth.core.money.netWorth
import com.aiyu.worth.ui.AppViewModel
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.charts.SplitBar
import com.aiyu.worth.ui.components.BreakdownRow
import com.aiyu.worth.ui.components.EmptyState
import com.aiyu.worth.ui.components.LocalBottomBarInsets
import com.aiyu.worth.ui.components.LocalSnackbar
import com.aiyu.worth.ui.components.MoneyText
import com.aiyu.worth.ui.components.SectionHeader
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.components.mediumDate
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.ToneKey
import com.aiyu.worth.ui.theme.tabular
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.label
import com.aiyu.worth.ui.util.tone
import com.aiyu.worth.ui.util.toneOf
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

/** Vault tab (D23, 05-SCREENS-AND-MOTION.md §6a): net worth, split by kind, holdings grouped by kind. */
@Composable
fun VaultScreen(vm: AppViewModel, ledger: Ledger, loansInVault: Boolean, onOpen: (Long) -> Unit, onOpenLoans: () -> Unit) {
    val money = LocalMoney.current
    val c = MaterialTheme.colorScheme
    val today = LocalToday.current
    val worth = remember(today, ledger, loansInVault) { netWorth(ledger.vault, ledger.loans, ledger.payments, today, loansInVault) }
    // Outstanding on the open loans tied to each holding, for the row line.
    val owedOn = remember(today, ledger) {
        ledger.loans.filter { it.vaultItemId != null }.map { loanStatus(it, ledger.payments, today) }.filterNot { it.isClosed }
            .groupBy { it.loan.vaultItemId }.mapValues { (_, list) -> list.sumOf { it.outstanding } }
    }
    val byType = remember(today, ledger) { ledger.vault.groupBy { it.type }.toSortedMap() }
    val bottom = LocalBottomBarInsets.current.content
    val fabBottom = LocalBottomBarInsets.current.fab
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val deletedLabel = stringResource(R.string.vault_deleted)
    val undoLabel = stringResource(R.string.common_undo)

    val addLabel = stringResource(R.string.vault_add)
    var adding by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<VaultItem?>(null) }

    val bar = TopAppBarDefaults.pinnedScrollBehavior()
    val list = rememberLazyListState()
    TabScrollEffects(Tab.Vault, bar) { animate -> if (animate) list.animateScrollToItem(0) else list.scrollToItem(0) }
    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.section_vault)) }, scrollBehavior = bar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text(stringResource(R.string.vault_add)) },
                // The alpha ExtendedFAB does not expose its text to accessibility; label it explicitly (as Income, Loans).
                modifier = Modifier.padding(bottom = fabBottom).semantics { contentDescription = addLabel },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(start = Dimens.gutter, end = Dimens.gutter, top = padding.calculateTopPadding(), bottom = bottom + 96.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            item(key = "hero") {
                Card(colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh), shape = MaterialTheme.shapes.extraLargeIncreased, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Dimens.xl), verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                        Text(stringResource(R.string.vault_net_worth), style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
                        MoneyText(worth.net, style = MaterialTheme.typography.displayMediumEmphasized, color = if (worth.net < 0) c.error else c.primary)
                        Text(stringResource(R.string.vault_net_worth_hint), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        if (worth.excluded > 0) Text(pluralStringResource(R.plurals.vault_loans_excluded, worth.excluded, worth.excluded), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        val tight = isTightWidth()
                        FlowRow(
                            Modifier.fillMaxWidth().padding(top = Dimens.md), maxItemsInEachRow = if (tight) 1 else 2,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.sm), verticalArrangement = Arrangement.spacedBy(Dimens.sm),
                        ) {
                            val figure = if (tight) Modifier.weight(1f) else Modifier.weight(1f).fillMaxRowHeight()
                            Figure(stringResource(R.string.vault_you_own), (if (worth.assets > 0) "+" else "") + money.whole(worth.assets), figure, onClick = null)
                            Figure(stringResource(R.string.vault_you_owe), money.negative(worth.debt), figure, onClick = onOpenLoans)
                        }
                    }
                }
            }
            if (ledger.vault.isEmpty()) {
                item(key = "empty") {
                    EmptyState(VaultType.SAVINGS.icon, ToneKey.GREEN, stringResource(R.string.vault_empty_title), stringResource(R.string.vault_empty_body), stringResource(R.string.vault_add), { adding = true })
                }
                return@LazyColumn
            }
            // Part-to-whole only says something with two or more kinds.
            if (byType.size > 1) item(key = "split") {
                SectionHeader(stringResource(R.string.vault_by_kind))
                val totals = byType.mapValues { (_, list) -> list.sumOf { vaultValueOn(it, today) } }
                val labels = byType.keys.associateWith { stringResource(it.label) }
                Card(colors = CardDefaults.cardColors(containerColor = c.surfaceContainer), shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Dimens.lg)) {
                        SplitBar(
                            totals.map { (t, v) -> v to t.tone.tone.accent },
                            summary = stringResource(R.string.vault_split_summary, totals.entries.joinToString { (t, v) -> labels.getValue(t) + " " + money.whole(v) }),
                            height = 16.dp,
                            modifier = Modifier.padding(bottom = Dimens.sm),
                        )
                        totals.forEach { (t, v) ->
                            BreakdownRow(t.icon, t.tone.tone, labels.getValue(t), money.whole(v), if (worth.assets > 0) v.toFloat() / worth.assets else null)
                        }
                    }
                }
            }
            byType.forEach { (type, list) ->
                item(key = "h${type.name}") {
                    SectionHeader(stringResource(type.label)) {
                        Text(
                            pluralStringResource(R.plurals.vault_holdings, list.size, list.size) + " · " + money.whole(list.sumOf { vaultValueOn(it, today) }),
                            style = MaterialTheme.typography.labelLarge.tabular(), color = c.onSurfaceVariant, modifier = Modifier.padding(end = Dimens.xs),
                        )
                    }
                }
                items(list.size, key = { "v" + list[it].id }) { i ->
                    val item = list[i]
                    val shape = groupedShape(i, list.size)
                    val updated = Instant.ofEpochMilli(item.updatedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                    ListItem(
                        headlineContent = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            Text(
                                listOfNotNull(
                                    owedOn[item.id]?.let { stringResource(R.string.vault_owed_short, money.whole(it)) },
                                    item.rateBps?.takeIf { item.grows }?.let { stringResource(R.string.vault_rate_short, java.math.BigDecimal(it).movePointLeft(2).stripTrailingZeros().toPlainString()) },
                                    item.goalMinor?.let { g -> val v = vaultValueOn(item, today); if (v >= g) stringResource(R.string.vault_goal_done, money.whole(g)) else stringResource(R.string.vault_goal_progress, money.whole(v), money.whole(g), money.whole(g - v)) },
                                    item.note.takeIf { it.isNotBlank() && item.goalMinor == null },
                                    stringResource(R.string.vault_updated, updated.format(mediumDate)).takeIf { !item.grows && item.goalMinor == null && item.id !in owedOn },
                                ).joinToString(" · "),
                                maxLines = 1,
                            )
                        },
                        leadingContent = { ToneIcon(item.type.icon, toneOf(item.toneKey), size = 44.dp) },
                        trailingContent = { Text(money.whole(vaultValueOn(item, today)), style = MaterialTheme.typography.titleSmall.tabular()) },
                        colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
                        modifier = Modifier.animateItem().sharedBoundsOrSelf(SharedKeys.vault(item.id), shape).clip(shape).clickable(role = Role.Button) { onOpen(item.id) },
                    )
                }
            }
        }
    }

    if (adding || editing != null) {
        VaultSheet(
            initial = editing,
            onSave = { vm.act { saveVaultItem(it, today) }; adding = false; editing = null },
            onDelete = { item ->
                adding = false; editing = null
                scope.launch {
                    val gone = vm.repo.deleteVaultItem(item)
                    if (snackbar.showSnackbar(deletedLabel, undoLabel, withDismissAction = true) == SnackbarResult.ActionPerformed) vm.repo.restoreVaultItem(gone)
                }
            },
            onDismiss = { adding = false; editing = null },
        )
    }
}

/** Labelled figure on a neutral tonal tile; [onClick] adds a chevron and makes the whole tile a button. */
@Composable
private fun Figure(label: String, value: String, modifier: Modifier, onClick: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.clip(MaterialTheme.shapes.large).background(c.surfaceContainerHighest)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(Dimens.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, maxLines = 2)
            Text(value, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium.tabular(), maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = MaterialTheme.typography.titleMedium.fontSize))
        }
        if (onClick != null) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = c.onSurfaceVariant)
    }
}
