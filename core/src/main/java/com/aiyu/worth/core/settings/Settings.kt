package com.aiyu.worth.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val currencyCode: String,
    val themeMode: ThemeMode,
    val dynamicColor: Boolean,
    val lastPaidFromIncomeId: Long?,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("settings")

/** App settings only; records live in Room (D4). */
@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private object Keys {
        val currency = stringPreferencesKey("currencyCode")
        val theme = stringPreferencesKey("themeMode")
        val dynamic = booleanPreferencesKey("dynamicColor")
        val lastIncome = longPreferencesKey("lastPaidFromIncomeId")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            currencyCode = p[Keys.currency] ?: defaultCurrency(),
            themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            dynamicColor = p[Keys.dynamic] ?: true,
            lastPaidFromIncomeId = p[Keys.lastIncome],
        )
    }

    suspend fun setCurrency(code: String) { context.dataStore.edit { it[Keys.currency] = code } }
    suspend fun setThemeMode(mode: ThemeMode) { context.dataStore.edit { it[Keys.theme] = mode.name } }
    suspend fun setDynamicColor(on: Boolean) { context.dataStore.edit { it[Keys.dynamic] = on } }
    suspend fun setLastPaidFrom(id: Long?) { context.dataStore.edit { if (id == null) it.remove(Keys.lastIncome) else it[Keys.lastIncome] = id } }

    /** INR in India, else the locale's currency (D13). */
    private fun defaultCurrency(): String =
        runCatching { java.util.Currency.getInstance(Locale.getDefault()).currencyCode }.getOrNull() ?: "INR"
}
