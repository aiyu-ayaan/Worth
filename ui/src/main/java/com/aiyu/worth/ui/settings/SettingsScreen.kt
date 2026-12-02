package com.aiyu.worth.ui.settings

import androidx.compose.foundation.layout.PaddingValues
import com.aiyu.worth.ui.components.rememberDialogPresenter
import com.aiyu.worth.ui.reminder.DailyReminder
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.selection.toggleable
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.aiyu.worth.core.settings.Settings
import com.aiyu.worth.core.settings.ThemeMode
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import com.aiyu.worth.ui.AppViewModel
import com.aiyu.worth.ui.components.LocalSnackbar
import com.aiyu.worth.ui.export.ExportSheet
import com.aiyu.worth.ui.export.ExportState
import com.aiyu.worth.ui.export.ExportViewModel
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.LinkRow
import com.aiyu.worth.ui.components.SectionHeader
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.theme.Dimens
import java.util.Currency

private val CURRENCIES = listOf("INR", "USD", "EUR", "GBP", "AED", "SGD", "AUD", "CAD", "JPY")

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    settings: Settings,
    onOpenUpdates: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit,
) {
    var pickingCurrency by rememberSaveable { mutableStateOf(false) }
    var exporting by rememberSaveable { mutableStateOf(false) }
    val export: ExportViewModel = hiltViewModel()
    val exportState by export.state.collectAsState()
    val snackbar = LocalSnackbar.current
    val ctx = LocalContext.current
    LaunchedEffect(exportState) {
        when (val st = exportState) {
            is ExportState.Done -> {
                exporting = false
                val r = snackbar.showSnackbar(ctx.getString(R.string.export_done), ctx.getString(R.string.export_open), duration = SnackbarDuration.Long)
                export.consume()
                if (r == SnackbarResult.ActionPerformed) {
                    val view = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(st.uri, st.mime)
                        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    try { ctx.startActivity(view) } catch (_: android.content.ActivityNotFoundException) { snackbar.showSnackbar(ctx.getString(R.string.export_no_viewer)) }
                }
            }
            is ExportState.Error -> { snackbar.showSnackbar(ctx.getString(R.string.export_error)); export.consume() }
            else -> Unit
        }
    }
    val c = MaterialTheme.colorScheme
    val row = ListItemDefaults.colors(containerColor = c.surfaceContainerLow)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.section_settings)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.gutter)
                .padding(bottom = Dimens.xl),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            SectionHeader(stringResource(R.string.settings_appearance))
            Column(Modifier.clip(groupedShape(0, 2))) {
                ListItem(headlineContent = { Text(stringResource(R.string.settings_theme)) }, supportingContent = {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = Dimens.sm)) {
                        ThemeMode.entries.forEachIndexed { i, m ->
                            SegmentedButton(settings.themeMode == m, onClick = { vm.settings { setThemeMode(m) } }, shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size), icon = {}, contentPadding = PaddingValues(horizontal = Dimens.xs)) {
                                Text(stringResource(when (m) { ThemeMode.SYSTEM -> R.string.settings_theme_system; ThemeMode.LIGHT -> R.string.settings_theme_light; ThemeMode.DARK -> R.string.settings_theme_dark }), maxLines = 1)
                            }
                        }
                    }
                }, colors = row)
            }
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_dynamic)) },
                supportingContent = { Text(stringResource(R.string.settings_dynamic_body)) },
                trailingContent = { Switch(settings.dynamicColor, onCheckedChange = null) },
                colors = row,
                modifier = Modifier.clip(groupedShape(1, 2)).toggleable(settings.dynamicColor, role = Role.Switch) { on -> vm.settings { setDynamicColor(on) } },
            )
            SectionHeader(stringResource(R.string.settings_money))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_currency)) },
                supportingContent = { Text(settings.currencyCode + " · " + Currency.getInstance(settings.currencyCode).displayName) },
                colors = row, modifier = Modifier.clip(groupedShape(0, 2)).clickable { pickingCurrency = true },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_loans_in_vault)) },
                supportingContent = { Text(stringResource(R.string.settings_loans_in_vault_body)) },
                trailingContent = { Switch(settings.loansInVault, onCheckedChange = null) },
                colors = row,
                modifier = Modifier.clip(groupedShape(1, 2)).toggleable(settings.loansInVault, role = Role.Switch) { on -> vm.settings { setLoansInVault(on) } },
            )
            SectionHeader(stringResource(R.string.settings_reminder))
            val context = LocalContext.current
            val showDialog = rememberDialogPresenter()
            var denied by rememberSaveable { mutableStateOf(false) }
            val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                denied = !granted
                if (granted) vm.settings { setReminder(true, settings.reminderMinute) }
            }
            val time = java.time.LocalTime.of(settings.reminderMinute / 60, settings.reminderMinute % 60)
            val timeText = time.format(java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_reminder)) },
                supportingContent = { Text(if (denied) stringResource(R.string.settings_reminder_denied) else stringResource(R.string.settings_reminder_body, timeText)) },
                trailingContent = { Switch(settings.reminderOn, onCheckedChange = null) },
                colors = row,
                modifier = Modifier.clip(groupedShape(0, 2)).toggleable(settings.reminderOn, role = Role.Switch) { on ->
                    // Android 13+ needs the runtime permission; the switch only turns on once it is granted.
                    if (on && !DailyReminder.canNotify(context) && android.os.Build.VERSION.SDK_INT >= 33) askPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    else { denied = false; vm.settings { setReminder(on, settings.reminderMinute) } }
                },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_reminder_time)) },
                supportingContent = { Text(timeText) },
                colors = row,
                modifier = Modifier.clip(groupedShape(1, 2)).clickable {
                    showDialog(android.app.TimePickerDialog(context, { _, h, m -> vm.settings { setReminder(settings.reminderOn, h * 60 + m) } }, time.hour, time.minute,
                        android.text.format.DateFormat.is24HourFormat(context)))
                },
            )
            SectionHeader(stringResource(R.string.export_section))
            LinkRow(
                icon = Icons.Rounded.FileDownload,
                title = stringResource(R.string.export_row_title),
                subtitle = stringResource(R.string.export_row_desc),
                modifier = Modifier.clip(groupedShape(0, 1)).background(c.surfaceContainerLow),
                onClick = { exporting = true },
            )
            SectionHeader(stringResource(R.string.settings_about))
            LinkRow(
                icon = Icons.Rounded.SystemUpdate,
                title = stringResource(R.string.update_title),
                subtitle = stringResource(R.string.settings_updates_desc),
                modifier = Modifier.clip(groupedShape(0, 2)).background(c.surfaceContainerLow),
                onClick = onOpenUpdates,
            )
            LinkRow(
                icon = Icons.Rounded.Info,
                title = stringResource(R.string.about_title),
                subtitle = stringResource(R.string.settings_about_desc),
                modifier = Modifier.clip(groupedShape(1, 2)).background(c.surfaceContainerLow),
                onClick = onOpenAbout,
            )
        }
    }
    if (exporting) ExportSheet(export, working = exportState is ExportState.Working, holdLock = { vm.holdLock = it }, onDismiss = { exporting = false })
    if (pickingCurrency) AlertDialog(
        onDismissRequest = { pickingCurrency = false },
        title = { Text(stringResource(R.string.settings_currency)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CURRENCIES.forEach { code ->
                    ListItem(
                        headlineContent = { Text(code) },
                        supportingContent = { Text(Currency.getInstance(code).displayName) },
                        leadingContent = { RadioButton(code == settings.currencyCode, null) },
                        modifier = Modifier.selectable(code == settings.currencyCode, role = Role.RadioButton) { vm.settings { setCurrency(code) }; pickingCurrency = false },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { pickingCurrency = false }) { Text(stringResource(R.string.common_cancel)) } },
    )
}
