package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.CountryRegistry
import com.example.localization.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.goatDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "goat_settings"
)

data class UserPreferences(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val darkTheme: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val countryIso: String = "ET",
    val isAutoDetectedCountry: Boolean = true,
    val dailyRemindersEnabled: Boolean = true,
    val transactionAlertsEnabled: Boolean = true,
    val reminderHour: Int = 18,
    val updateRepoSlug: String = "",
    val autoCheckUpdates: Boolean = true,
    val dismissedUpdateVersion: String = "",
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val COUNTRY_OVERRIDE = stringPreferencesKey("country_override_iso")
        val DAILY_REMINDERS = booleanPreferencesKey("daily_reminders_enabled")
        val TRANSACTION_ALERTS = booleanPreferencesKey("transaction_alerts_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val UPDATE_REPO_SLUG = stringPreferencesKey("update_repo_slug")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
    }

    private val detectedIso: String by lazy {
        CountryRegistry.detectDeviceCountryIso(context)
    }

    val preferencesFlow: Flow<UserPreferences> = context.goatDataStore.data.map { prefs ->
        val manualIso = prefs[Keys.COUNTRY_OVERRIDE]
        val activeIso = if (!manualIso.isNullOrBlank()) {
            CountryRegistry.normalizeIso(manualIso)
        } else {
            detectedIso
        }
        UserPreferences(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            countryIso = activeIso,
            isAutoDetectedCountry = manualIso.isNullOrBlank(),
            dailyRemindersEnabled = prefs[Keys.DAILY_REMINDERS] ?: true,
            transactionAlertsEnabled = prefs[Keys.TRANSACTION_ALERTS] ?: true,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 18,
            updateRepoSlug = prefs[Keys.UPDATE_REPO_SLUG].orEmpty(),
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            dismissedUpdateVersion = prefs[Keys.DISMISSED_UPDATE_VERSION].orEmpty(),
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = enabled
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.HAPTICS] = enabled
        }
    }

    suspend fun setCountryOverride(isoCode: String?) {
        context.goatDataStore.edit { prefs ->
            if (isoCode.isNullOrBlank()) {
                prefs.remove(Keys.COUNTRY_OVERRIDE)
            } else {
                prefs[Keys.COUNTRY_OVERRIDE] = CountryRegistry.normalizeIso(isoCode)
            }
        }
    }

    suspend fun setDailyRemindersEnabled(enabled: Boolean) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.DAILY_REMINDERS] = enabled
        }
    }

    suspend fun setTransactionAlertsEnabled(enabled: Boolean) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.TRANSACTION_ALERTS] = enabled
        }
    }

    suspend fun setReminderHour(hour: Int) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
        }
    }

    suspend fun setUpdateRepoSlug(slug: String) {
        context.goatDataStore.edit { prefs ->
            if (slug.isBlank()) {
                prefs.remove(Keys.UPDATE_REPO_SLUG)
            } else {
                prefs[Keys.UPDATE_REPO_SLUG] = slug.trim()
            }
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.AUTO_CHECK_UPDATES] = enabled
        }
    }

    suspend fun setDismissedUpdateVersion(version: String) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.DISMISSED_UPDATE_VERSION] = version.trim()
        }
    }
}
