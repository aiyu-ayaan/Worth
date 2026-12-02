package com.aiyu.worth.ui.export

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aiyu.worth.core.data.WorthRepository
import com.aiyu.worth.core.export.ExportLabels
import com.aiyu.worth.core.export.buildExportReport
import com.aiyu.worth.core.export.writeXlsx
import com.aiyu.worth.core.money.MonthKey
import com.aiyu.worth.core.settings.SettingsRepository
import com.aiyu.worth.ui.util.MoneyFormat
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedOutputStream
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ExportFormat(val extension: String, val mime: String) {
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    PDF("pdf", "application/pdf"),
}

enum class ExportRange { THIS_MONTH, LAST_3, LAST_12, ALL }

sealed interface ExportState {
    data object Idle : ExportState
    data object Working : ExportState
    data class Done(val uri: Uri, val mime: String) : ExportState
    data class Error(val cause: Throwable) : ExportState
}

/** Months an "all data" export may span; older data is left out. */
private const val MAX_MONTHS = 60

@HiltViewModel
class ExportViewModel @Inject constructor(
    private val repo: WorthRepository,
    private val settingsRepo: SettingsRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val _state = MutableStateFlow<ExportState>(ExportState.Idle)
    val state: StateFlow<ExportState> = _state

    /** The screen showed the result (snackbar); back to [ExportState.Idle]. */
    fun consume() { _state.value = ExportState.Idle }

    /** Builds the report for [range] and writes it to [uri] (from `CreateDocument`) off the main thread. */
    fun export(format: ExportFormat, range: ExportRange, uri: Uri, labels: ExportLabels, palette: PdfPalette) {
        if (_state.value == ExportState.Working) return
        _state.value = ExportState.Working
        viewModelScope.launch {
            _state.value = try {
                withContext(Dispatchers.IO) {
                    val ledger = repo.ledger.first()
                    val today = LocalDate.now()
                    val now = MonthKey.of(today)
                    val first = when (range) {
                        ExportRange.THIS_MONTH -> now
                        ExportRange.LAST_3 -> now - 2
                        ExportRange.LAST_12 -> now - 11
                        ExportRange.ALL -> listOf(
                            ledger.expenses.minOfOrNull { it.spentEpochDay },
                            ledger.entries.minOfOrNull { it.receivedEpochDay },
                            ledger.loans.minOfOrNull { it.firstEmiEpochDay },
                            ledger.subscriptions.minOfOrNull { it.startEpochDay },
                            ledger.sources.minOfOrNull { it.startEpochDay },
                        ).filterNotNull().minOrNull()?.let { MonthKey.of(LocalDate.ofEpochDay(it)) }?.coerceIn(now - (MAX_MONTHS - 1), now) ?: now
                    }
                    val code = settingsRepo.settings.first().currencyCode
                    val money = MoneyFormat(code)
                    val report = buildExportReport(ledger, first, now, today, code, money.fractionDigits, money.symbol)
                    val out = context.contentResolver.openOutputStream(uri, "w") ?: error("Cannot open $uri")
                    BufferedOutputStream(out).use { b ->
                        when (format) {
                            ExportFormat.XLSX -> writeXlsx(report, labels, b)
                            ExportFormat.PDF -> writePdf(report, labels, palette, b)
                        }
                    }
                }
                ExportState.Done(uri, format.mime)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                ExportState.Error(e)
            }
        }
    }
}
