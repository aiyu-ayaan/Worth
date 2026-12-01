package com.aiyu.worth.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.aiyu.worth.ui.R

private const val DAY_MILLIS = 86_400_000L

internal fun pickerMillis(epochDay: Long): Long = epochDay * DAY_MILLIS

internal fun pickerEpochDay(utcMillis: Long): Long = Math.floorDiv(utcMillis, DAY_MILLIS)

/**
 * The Material 3 date picker, opened on [epochDay]. It is part of the composition, so the app lock removes it with
 * the screen and it comes back after unlocking (D28).
 */
@Composable
fun DateDialog(epochDay: Long, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val screen = LocalConfiguration.current
    // The calendar needs a tall window; short ones (landscape) type the date instead.
    val short = screen.screenHeightDp < 560
    // The Material dialog is always 360 dp wide, so narrower screens get it scaled to fit.
    val fit = (screen.screenWidthDp / 360f).coerceAtMost(1f)
    val state = rememberDatePickerState(
        initialSelectedDateMillis = pickerMillis(epochDay),
        initialDisplayMode = if (short) DisplayMode.Input else DisplayMode.Picker,
    )
    // Also covers a picker that was open while the phone turned: its saved mode may be the calendar.
    LaunchedEffect(short) { if (short) state.displayMode = DisplayMode.Input }
    val picked = state.selectedDateMillis
    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.scale(fit),
        confirmButton = {
            TextButton(onClick = { picked?.let { onPick(pickerEpochDay(it)) }; onDismiss() }, enabled = picked != null) { Text(stringResource(R.string.common_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) { DatePicker(state, showModeToggle = !short) }
    }
}
