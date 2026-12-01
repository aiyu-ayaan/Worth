package com.aiyu.worth.ui.expenses

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aiyu.worth.core.money.AffordVerdict
import com.aiyu.worth.core.money.affordCheck
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.util.LocalMoney

/**
 * "Can I afford it?" (D24): type a price, see what it does to today's limit and the month before buying.
 * [onLog] opens the normal expense sheet with the amount filled; [onSkip] is the win and gets its own thanks.
 */
@Composable
fun AffordSheet(left: Long, spentToday: Long, daysLeft: Int, onLog: (Long) -> Unit, onSkip: (Long) -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current
    val c = MaterialTheme.colorScheme
    var amount by rememberSaveable { mutableStateOf("") }
    val parsed = money.parse(amount)?.takeIf { it > 0 }
    val check = parsed?.let { affordCheck(it, left, spentToday, daysLeft) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dimens.lg).padding(bottom = Dimens.lg), verticalArrangement = Arrangement.spacedBy(Dimens.md)) {
            Text(stringResource(R.string.afford_title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.afford_body), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            OutlinedTextField(
                amount, { amount = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) },
                label = { Text(stringResource(R.string.afford_price)) },
                prefix = { Text(money.symbol) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            AnimatedVisibility(check != null) {
                if (check == null) return@AnimatedVisibility
                val v = when (check.verdict) {
                    AffordVerdict.WITHIN_TODAY -> Verdict(Icons.Rounded.CheckCircle, c.secondaryContainer, c.onSecondaryContainer, stringResource(R.string.afford_within, money.whole(check.leftTodayAfter)))
                    AffordVerdict.OVER_TODAY -> Verdict(
                        Icons.Rounded.Warning, c.tertiaryContainer, c.onTertiaryContainer,
                        check.tomorrowAllowanceAfter?.let { stringResource(R.string.afford_over_today, money.whole(-check.leftTodayAfter), money.whole(it)) }
                            ?: stringResource(R.string.afford_over_today_last, money.whole(-check.leftTodayAfter)),
                    )
                    AffordVerdict.OVER_MONTH -> Verdict(Icons.Rounded.Error, c.errorContainer, c.onErrorContainer, stringResource(R.string.afford_over_month, money.whole(-check.monthLeftAfter)))
                }
                Column(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(v.bg).padding(Dimens.lg).semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(Dimens.xs),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(v.icon, contentDescription = null, tint = v.fg, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(Dimens.sm))
                        Text(v.title, style = MaterialTheme.typography.titleSmall, color = v.fg)
                    }
                    check.daysOfLimit?.let { d ->
                        Text(stringResource(R.string.afford_days, String.format(java.util.Locale.getDefault(), "%.1f", d)), style = MaterialTheme.typography.bodyMedium, color = v.fg)
                    }
                    if (check.monthLeftAfter >= 0) Text(stringResource(R.string.afford_month_after, money.whole(check.monthLeftAfter)), style = MaterialTheme.typography.bodyMedium, color = v.fg)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                OutlinedButton(onClick = { parsed?.let(onSkip) }, enabled = parsed != null, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text(stringResource(R.string.afford_skip)) }
                Button(onClick = { parsed?.let(onLog) }, enabled = parsed != null, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text(stringResource(R.string.afford_log)) }
            }
        }
    }
}

private class Verdict(val icon: ImageVector, val bg: Color, val fg: Color, val title: String)
