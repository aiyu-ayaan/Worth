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
import com.aiyu.worth.core.update.UpdateChannel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val currencyCode: String = "INR",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val lastPaidFromIncomeId: Long? = null,
    /** Daily "log your spending" reminder (D24); minutes after midnight, default 21:00. */
    val reminderOn: Boolean = false,
    val reminderMinute: Int = 21 * 60,
    /** Look for a newer GitHub release on app start (at most once an hour) (D26). */
    val updatesEnabled: Boolean = true,
    /** null = the channel of the installed build (an alpha install follows alpha). */
    val updateChannel: UpdateChannel? = null,
    val updateLastChecked: Long = 0,
    /** "Not now" on an update offer: no launch check until then. */
    val updateSnoozedUntil: Long = 0,
    /** The welcome walkthrough has been finished (D28). */
    val onboarded: Boolean = false,
    /** Loans without their own choice are subtracted from Vault net worth (D31). */
    val loansInVault: Boolean = true,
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
        val updates = booleanPreferencesKey("updates_enabled")
        val updateChannel = stringPreferencesKey("update_channel")
        val updateChecked = longPreferencesKey("update_last_checked")
        val updateSnoozed = longPreferencesKey("update_snoozed_until")
        val onboarded = booleanPreferencesKey("onboarded")
        val loansInVault = booleanPreferencesKey("loansInVault")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            currencyCode = p[Keys.currency] ?: defaultCurrency(),
            themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            dynamicColor = p[Keys.dynamic] ?: true,
            lastPaidFromIncomeId = p[Keys.lastIncome],
            reminderOn = p[Keys.reminderOn] ?: false,
            reminderMinute = p[Keys.reminderMinute] ?: (21 * 60),
            updatesEnabled = p[Keys.updates] ?: true,
            updateChannel = p[Keys.updateChannel]?.let { runCatching { UpdateChannel.valueOf(it) }.getOrNull() },
            updateLastChecked = p[Keys.updateChecked] ?: 0,
            updateSnoozedUntil = p[Keys.updateSnoozed] ?: 0,
            onboarded = p[Keys.onboarded] ?: false,
            loansInVault = p[Keys.loansInVault] ?: true,
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun setCurrency(code: String) { context.dataStore.edit { it[Keys.currency] = code } }
    suspend fun setThemeMode(mode: ThemeMode) { context.dataStore.edit { it[Keys.theme] = mode.name } }
    suspend fun setDynamicColor(on: Boolean) { context.dataStore.edit { it[Keys.dynamic] = on } }
    suspend fun setLastPaidFrom(id: Long?) { context.dataStore.edit { if (id == null) it.remove(Keys.lastIncome) else it[Keys.lastIncome] = id } }

    suspend fun setLoansInVault(on: Boolean) { context.dataStore.edit { it[Keys.loansInVault] = on } }

    suspend fun setOnboarded() { context.dataStore.edit { it[Keys.onboarded] = true } }

    suspend fun setReminder(on: Boolean, minute: Int) { context.dataStore.edit { it[Keys.reminderOn] = on; it[Keys.reminderMinute] = minute } }

    suspend fun setUpdatesEnabled(on: Boolean) { context.dataStore.edit { it[Keys.updates] = on } }
    suspend fun setUpdateChannel(channel: UpdateChannel) { context.dataStore.edit { it[Keys.updateChannel] = channel.name } }
    suspend fun setUpdateLastChecked(at: Long) { context.dataStore.edit { it[Keys.updateChecked] = at } }
    suspend fun setUpdateSnoozedUntil(at: Long) { context.dataStore.edit { it[Keys.updateSnoozed] = at } }

    /** INR by default on every device (D13, revised); changeable in Settings → Currency. */
    private fun defaultCurrency(): String = "INR"
}
