package com.aiyu.worth.ui.export

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.MoneyTones
import com.aiyu.worth.ui.theme.WorthLightColorScheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The PDF palette from the app theme, so the report follows the user's colors. */
@Composable
fun rememberPdfPalette(): PdfPalette {
    // Always the light scheme: a dark-theme page prints badly.
    val c = WorthLightColorScheme
    val income = MoneyTones.income
    val spend = MoneyTones.spend
    val emi = MoneyTones.emi
    return PdfPalette(
        page = c.surface.toArgb(), card = c.surfaceContainer.toArgb(), ink = c.onSurface.toArgb(), inkMuted = c.onSurfaceVariant.toArgb(),
        outline = c.outlineVariant.toArgb(), headerFill = c.secondaryContainer.toArgb(), headerText = c.onSecondaryContainer.toArgb(),
        zebra = c.surfaceContainerLow.toArgb(), accent = c.primary.toArgb(), onAccent = c.onPrimary.toArgb(),
        income = income.accent.toArgb(), spend = spend.accent.toArgb(), emi = emi.accent.toArgb(),
    )
}

private val ExportRange.label: Int get() = when (this) {
    ExportRange.THIS_MONTH -> R.string.export_range_this_month
    ExportRange.LAST_3 -> R.string.export_range_last_3
    ExportRange.LAST_12 -> R.string.export_range_last_12
    ExportRange.ALL -> R.string.export_range_all
}

/** Bottom sheet (04-DESIGN-SYSTEM.md §7): pick format and period, then choose where to save the file. */
@Composable
fun ExportSheet(vm: ExportViewModel, working: Boolean, holdLock: (Boolean) -> Unit, onDismiss: () -> Unit) {
    var format by rememberSaveable { mutableStateOf(ExportFormat.XLSX) }
    var range by rememberSaveable { mutableStateOf(ExportRange.THIS_MONTH) }
    val labels = rememberExportLabels()
    val palette = rememberPdfPalette()
    // CreateDocument's mime comes from the contract instance, so the launch input carries the name and the type is
    // fixed per format below.
    val xlsx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.XLSX.mime)) { uri: Uri? ->
        holdLock(false)
        if (uri != null) vm.export(ExportFormat.XLSX, range, uri, labels, palette)
    }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.PDF.mime)) { uri: Uri? ->
        holdLock(false)
        if (uri != null) vm.export(ExportFormat.PDF, range, uri, labels, palette)
    }

    ModalBottomSheet(onDismissRequest = { if (!working) onDismiss() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dimens.lg).padding(bottom = Dimens.lg),
            verticalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            Text(stringResource(R.string.export_title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.export_format), style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ExportFormat.entries.forEachIndexed { i, f ->
                    SegmentedButton(f == format, onClick = { format = f }, enabled = !working, shape = SegmentedButtonDefaults.itemShape(i, ExportFormat.entries.size)) {
                        Text(stringResource(if (f == ExportFormat.XLSX) R.string.export_format_xlsx else R.string.export_format_pdf))
                    }
                }
            }
            Text(stringResource(R.string.export_range), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                ExportRange.entries.forEach { r ->
                    FilterChip(r == range, onClick = { range = r }, enabled = !working, label = { Text(stringResource(r.label)) })
                }
            }
            Text(
                stringResource(if (format == ExportFormat.XLSX) R.string.export_includes_xlsx else R.string.export_includes_pdf),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(stringResource(R.string.export_note_local), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            AnimatedVisibility(working, enter = fadeIn(fade), exit = fadeOut(fade)) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                    Text(stringResource(R.string.export_working), style = MaterialTheme.typography.labelMedium)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            Button(
                onClick = {
                    val name = "Worth-" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM")) + "." + format.extension
                    holdLock(true)
                    if (format == ExportFormat.XLSX) xlsx.launch(name) else pdf.launch(name)
                },
                enabled = !working,
                modifier = Modifier.fillMaxWidth().padding(top = Dimens.sm),
            ) { Text(stringResource(R.string.export_action)) }
        }
    }
}
