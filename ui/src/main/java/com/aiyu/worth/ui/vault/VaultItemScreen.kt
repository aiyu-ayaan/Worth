package com.aiyu.worth.ui.vault

import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.clickable
import com.aiyu.worth.ui.loans.cycleLabel
import com.aiyu.worth.core.money.loanStatus
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.money.vaultInvestedOn
import com.aiyu.worth.core.money.vaultValueOn
import com.aiyu.worth.ui.AppViewModel
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.charts.ValueLineChart
import com.aiyu.worth.ui.components.LocalSnackbar
import com.aiyu.worth.ui.components.LocalToday
import com.aiyu.worth.ui.components.MoneyText
import com.aiyu.worth.ui.components.SectionHeader
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.ui.components.ToneIcon
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.components.mediumDate
import com.aiyu.worth.ui.components.sharedBoundsOrSelf
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.tabular
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.icon
import com.aiyu.worth.ui.util.label
import com.aiyu.worth.ui.util.toneOf
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.launch

/** One holding (05 §6a): value, interest or change since last update, goal, chart over time, value log. */
@Composable
fun VaultItemScreen(vm: AppViewModel, ledger: Ledger, id: Long, onOpenLoan: (Long) -> Unit, onBack: () -> Unit) {
    val item = ledger.vault.firstOrNull { it.id == id } ?: return
    val money = LocalMoney.current
    val c = MaterialTheme.colorScheme
    val today = LocalToday.current
    val snackbar = LocalSnackbar.current
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf(false) }
    var linking by rememberSaveable { mutableStateOf(false) }
    val linkedLoans = remember(today, ledger, id) { ledger.loans.filter { it.vaultItemId == id }.map { loanStatus(it, ledger.payments, today) }.filterNot { it.isClosed } }
    val linkedSubs = ledger.subscriptions.filter { it.vaultItemId == id && it.cancelledEpochDay == null }
    val value = vaultValueOn(item, today)
    val log = remember(ledger, id) { ledger.vaultValues.filter { it.itemId == id }.sortedBy { it.epochDay } }
    // Growth items: the computed curve, month by month from the start to maturity (or a year ahead), today included.
    val points: List<Pair<Long, Long>> = remember(item, today, log) {
        if (item.grows) {
            val start = LocalDate.ofEpochDay(item.startEpochDay!!)
            val end = item.maturityEpochDay?.let { LocalDate.ofEpochDay(it) } ?: maxOf(today, start).plusMonths(12)
            (generateSequence(start) { it.plusMonths(1) }.takeWhile { !it.isAfter(end) } + today)
                .filter { !it.isBefore(start) && !it.isAfter(end) }.distinct().sorted()
                .map { it.toEpochDay() to vaultValueOn(item, it) }.toList()
        } else log.map { it.epochDay to it.amountMinor }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item.name, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back)) } },
                actions = { IconButton(onClick = { editing = true }) { Icon(Icons.Rounded.Edit, stringResource(R.string.common_edit)) } },
            )
        },
        floatingActionButton = {
            if (!item.grows) {
                val label = stringResource(R.string.vault_update_value)
                ExtendedFloatingActionButton(onClick = { editing = true }, icon = { Icon(Icons.Rounded.Edit, null) }, text = { Text(label) }, modifier = Modifier.semantics { contentDescription = label })
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Dimens.gutter, end = Dimens.gutter, top = padding.calculateTopPadding(), bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.md),
        ) {
            item(key = "hero") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh), shape = MaterialTheme.shapes.extraLargeIncreased,
                    modifier = Modifier.fillMaxWidth().sharedBoundsOrSelf(SharedKeys.vault(id), MaterialTheme.shapes.extraLargeIncreased),
                ) {
                    Column(Modifier.padding(Dimens.xl), verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ToneIcon(item.type.icon, toneOf(item.toneKey), size = 32.dp)
                            Spacer(Modifier.width(Dimens.sm))
                            Text(stringResource(item.type.label), style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
                        }
                        MoneyText(value, style = MaterialTheme.typography.displayMediumEmphasized, color = c.primary)
                        if (item.grows) {
                            val invested = vaultInvestedOn(item, today)
                            Row(Modifier.fillMaxWidth().padding(top = Dimens.sm)) {
                                Figure(stringResource(R.string.vault_invested), money.whole(invested), Modifier.weight(1f))
                                Figure(stringResource(R.string.vault_interest), "+" + money.whole(value - invested), Modifier.weight(1f))
                            }
                            val pct = BigDecimal(item.rateBps!!).movePointLeft(2).stripTrailingZeros().toPlainString()
                            Text(stringResource(R.string.vault_rate_line, pct, stringResource(item.compounding!!.label).lowercase()), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                            item.maturityEpochDay?.let { m ->
                                val d = LocalDate.ofEpochDay(m)
                                Text(
                                    if (d.isAfter(today)) stringResource(R.string.vault_matures, d.format(mediumDate), money.whole(vaultValueOn(item, d)))
                                    else stringResource(R.string.vault_matured, d.format(mediumDate)),
                                    style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
                                )
                            }
                        } else if (log.size >= 2) {
                            // Change since the previous update, as a signed number with an arrow (never color alone).
                            val prev = log[log.size - 2]
                            val delta = log.last().amountMinor - prev.amountMinor
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (delta >= 0) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown, null, tint = if (delta >= 0) c.primary else c.error, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(Dimens.xs))
                                Text(
                                    stringResource(R.string.vault_change_since, (if (delta >= 0) "+" else "−") + money.whole(kotlin.math.abs(delta)), LocalDate.ofEpochDay(prev.epochDay).format(mediumDate)),
                                    style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
                                )
                            }
                        }
                        if (item.note.isNotBlank()) Text(item.note, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                }
            }
            item.goalMinor?.let { goal ->
                item(key = "goal") {
                    Card(colors = CardDefaults.cardColors(containerColor = c.surfaceContainer), shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(Dimens.lg), verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Flag, null, tint = c.tertiary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(Dimens.sm))
                                Text(
                                    if (value >= goal) stringResource(R.string.vault_goal_done, money.whole(goal))
                                    else stringResource(R.string.vault_goal_progress, money.whole(value), money.whole(goal), money.whole(goal - value)),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                            LinearProgressIndicator(progress = { (value.toFloat() / goal).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            item(key = "links") {
                SectionHeader(stringResource(R.string.vault_links)) {
                    FilledTonalButton(onClick = { linking = true }) {
                        Icon(Icons.Rounded.Link, null)
                        Spacer(Modifier.width(Dimens.xs))
                        Text(stringResource(R.string.vault_link))
                    }
                }
                val rows = linkedLoans.size + linkedSubs.size
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.xxs)) {
                    if (rows == 0) Text(stringResource(R.string.vault_links_none), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    linkedLoans.forEachIndexed { i, st ->
                        ListItem(
                            headlineContent = { Text(st.loan.name) },
                            supportingContent = { Text(stringResource(R.string.vault_owed_short, money.whole(st.outstanding))) },
                            leadingContent = { ToneIcon(st.loan.type.icon, toneOf(st.loan.toneKey), size = 40.dp) },
                            colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
                            modifier = Modifier.clip(groupedShape(i, rows)).clickable { onOpenLoan(st.loan.id) },
                        )
                    }
                    linkedSubs.forEachIndexed { i, s ->
                        ListItem(
                            headlineContent = { Text(s.name) },
                            supportingContent = { Text(stringResource(cycleLabel(s.everyMonths))) },
                            leadingContent = { ToneIcon(Icons.Rounded.Autorenew, toneOf(s.toneKey), size = 40.dp) },
                            trailingContent = { Text(money.whole(s.amountMinor), style = MaterialTheme.typography.titleSmall.tabular()) },
                            colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
                            modifier = Modifier.clip(groupedShape(linkedLoans.size + i, rows)),
                        )
                    }
                    if (linkedLoans.isNotEmpty()) {
                        val owed = linkedLoans.sumOf { it.outstanding }
                        Row(Modifier.fillMaxWidth().padding(Dimens.sm)) {
                            Figure(stringResource(R.string.vault_owed), money.negative(owed), Modifier.weight(1f))
                            Figure(stringResource(R.string.vault_after_loans), if (value < owed) money.negative(owed - value) else money.whole(value - owed), Modifier.weight(1f))
                        }
                    }
                }
            }
            item(key = "chart") {
                SectionHeader(stringResource(if (item.grows) R.string.vault_growth else R.string.vault_history))
                Card(colors = CardDefaults.cardColors(containerColor = c.surfaceContainerLow), shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Dimens.lg)) {
                        if (points.size >= 2) {
                            val tip = stringResource(R.string.chart_tip_value)
                            ValueLineChart(
                                points, color = toneOf(item.toneKey).tone.accent,
                                summary = stringResource(R.string.vault_value_summary, money.whole(points.first().second), money.whole(points.last().second)),
                                todayEpoch = if (item.grows) today.toEpochDay() else null,
                                tooltip = { i -> tip.format(LocalDate.ofEpochDay(points[i].first).format(mediumDate), money.whole(points[i].second)) },
                            )
                            Text(stringResource(R.string.chart_hint), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = Dimens.sm))
                        } else Text(stringResource(R.string.vault_history_empty), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                }
            }
            if (!item.grows && log.isNotEmpty()) {
                val rows = log.asReversed()
                items(rows.size, key = { "log" + rows[it].id }) { i ->
                    val r = rows[i]
                    val prev = rows.getOrNull(i + 1)
                    val shape = groupedShape(i, rows.size)
                    ListItem(
                        headlineContent = { Text(LocalDate.ofEpochDay(r.epochDay).format(mediumDate)) },
                        supportingContent = prev?.let { p ->
                            { val d = r.amountMinor - p.amountMinor; Text((if (d >= 0) "+" else "−") + money.whole(kotlin.math.abs(d))) }
                        },
                        trailingContent = { Text(money.exact(r.amountMinor), style = MaterialTheme.typography.titleSmall.tabular()) },
                        colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
                        modifier = Modifier.clip(shape),
                    )
                }
            }
        }
    }

    if (linking) VaultLinkSheet(item, ledger, onSave = { loans, subs -> vm.act { replaceVaultLinks(id, loans, subs) }; linking = false }, onDismiss = { linking = false })

    if (editing) {
        VaultSheet(
            initial = item,
            onSave = { vm.act { saveVaultItem(it, today) }; editing = false },
            onDelete = { del ->
                editing = false
                onBack() // leave first; this screen has nothing to show once the item is gone
                val deleted = context.getString(R.string.vault_deleted)
                val undo = context.getString(R.string.common_undo)
                // Activity-scoped, so the undo survives this screen leaving composition.
                vm.viewModelScope.launch {
                    val gone = vm.repo.deleteVaultItem(del)
                    if (snackbar.showSnackbar(deleted, undo, withDismissAction = true) == SnackbarResult.ActionPerformed) vm.repo.restoreVaultItem(gone)
                }
            },
            onDismiss = { editing = false },
        )
    }
}

@Composable
private fun Figure(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium.tabular())
    }
}
