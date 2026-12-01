package com.aiyu.worth.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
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
    /** Daily "log your spending" reminder (D24); minutes after midnight, default 21:00. */
    val reminderOn: Boolean = false,
    val reminderMinute: Int = 21 * 60,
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
        val reminderOn = booleanPreferencesKey("reminderOn")
        val reminderMinute = intPreferencesKey("reminderMinute")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            currencyCode = p[Keys.currency] ?: defaultCurrency(),
            themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            dynamicColor = p[Keys.dynamic] ?: true,
            lastPaidFromIncomeId = p[Keys.lastIncome],
            reminderOn = p[Keys.reminderOn] ?: false,
            reminderMinute = p[Keys.reminderMinute] ?: (21 * 60),
        )
    }

    suspend fun setCurrency(code: String) { context.dataStore.edit { it[Keys.currency] = code } }
    suspend fun setThemeMode(mode: ThemeMode) { context.dataStore.edit { it[Keys.theme] = mode.name } }
    suspend fun setDynamicColor(on: Boolean) { context.dataStore.edit { it[Keys.dynamic] = on } }
    suspend fun setLastPaidFrom(id: Long?) { context.dataStore.edit { if (id == null) it.remove(Keys.lastIncome) else it[Keys.lastIncome] = id } }

    suspend fun setReminder(on: Boolean, minute: Int) { context.dataStore.edit { it[Keys.reminderOn] = on; it[Keys.reminderMinute] = minute } }

    /** INR by default on every device (D13, revised); changeable in Settings → Currency. */
    private fun defaultCurrency(): String = "INR"
}
