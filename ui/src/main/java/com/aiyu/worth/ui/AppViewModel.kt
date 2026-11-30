package com.aiyu.worth.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.data.WorthRepository
import com.aiyu.worth.core.settings.Settings
import com.aiyu.worth.core.settings.SettingsRepository
import com.aiyu.worth.ui.util.DefaultCategories
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Activity-scoped state for every screen: the whole [Ledger] and [Settings]. Screens derive their UI state from it
 * with the pure functions in `core/money` (shortcut: one shared ViewModel; split per feature if screens grow logic).
 */
@HiltViewModel
class AppViewModel @Inject constructor(
    val repo: WorthRepository,
    val settingsRepo: SettingsRepository,
    @ApplicationContext context: Context,
) : ViewModel() {
    /** Null until Room delivers the first snapshot; the splash stays up until then. */
    val ledger: StateFlow<Ledger?> = repo.ledger.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val settings: StateFlow<Settings?> = settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { repo.seedCategoriesIfEmpty(DefaultCategories.seed(context)) }
    }

    /** Run a write off the UI; Room flows push the result back into [ledger]. */
    fun act(block: suspend WorthRepository.() -> Unit) {
        viewModelScope.launch { repo.block() }
    }

    fun settings(block: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch { settingsRepo.block() }
    }
}
