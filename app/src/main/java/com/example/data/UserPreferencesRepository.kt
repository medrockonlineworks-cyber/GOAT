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
    val autoCheckUpdates: Boolean = true,
    val dismissedUpdateVersion: String = "",
    val lastNotifiedUpdateVersion: String = "",
    val registeredPhone: String = "",
    val registeredPasswordHash: String = "",
    val userRole: String = "user", // "user" or "admin"
    val withdrawalProviderId: String = "",
    val withdrawalAccNo: String = "",
    val withdrawalAccName: String = "",
    val requireTaskForWithdraw: Boolean = false,
) {
    val hasRegisteredAccount: Boolean
        get() = registeredPhone.isNotBlank() && registeredPasswordHash.isNotBlank()

    val isAdmin: Boolean
        get() = userRole == "admin"

    val hasRegisteredWithdrawalAccount: Boolean
        get() = withdrawalProviderId.isNotBlank() && withdrawalAccNo.isNotBlank() && withdrawalAccName.isNotBlank()
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val COUNTRY_OVERRIDE = stringPreferencesKey("country_override_iso")
        val DAILY_REMINDERS = booleanPreferencesKey("daily_reminders_enabled")
        val TRANSACTION_ALERTS = booleanPreferencesKey("transaction_alerts_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
        val LAST_NOTIFIED_UPDATE_VERSION = stringPreferencesKey("last_notified_update_version")
        val REGISTERED_PHONE = stringPreferencesKey("registered_phone")
        val REGISTERED_PASSWORD_HASH = stringPreferencesKey("registered_password_hash")
        val USER_ROLE = stringPreferencesKey("user_role")
        val WITHDRAWAL_PROVIDER_ID = stringPreferencesKey("withdrawal_provider_id")
        val WITHDRAWAL_ACC_NO = stringPreferencesKey("withdrawal_acc_no")
        val WITHDRAWAL_ACC_NAME = stringPreferencesKey("withdrawal_acc_name")
        val REQUIRE_TASK_FOR_WITHDRAW = booleanPreferencesKey("require_task_for_withdraw")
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
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            dismissedUpdateVersion = prefs[Keys.DISMISSED_UPDATE_VERSION].orEmpty(),
            lastNotifiedUpdateVersion = prefs[Keys.LAST_NOTIFIED_UPDATE_VERSION].orEmpty(),
            registeredPhone = prefs[Keys.REGISTERED_PHONE].orEmpty(),
            registeredPasswordHash = prefs[Keys.REGISTERED_PASSWORD_HASH].orEmpty(),
            userRole = if (prefs[Keys.USER_ROLE] == "admin") "admin" else "user",
            withdrawalProviderId = prefs[Keys.WITHDRAWAL_PROVIDER_ID].orEmpty(),
            withdrawalAccNo = prefs[Keys.WITHDRAWAL_ACC_NO].orEmpty(),
            withdrawalAccName = prefs[Keys.WITHDRAWAL_ACC_NAME].orEmpty(),
            requireTaskForWithdraw = prefs[Keys.REQUIRE_TASK_FOR_WITHDRAW] ?: false,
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

    suspend fun setLastNotifiedUpdateVersion(version: String) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.LAST_NOTIFIED_UPDATE_VERSION] = version.trim()
        }
    }

    suspend fun saveRegisteredAccount(normalizedPhone: String, passwordHash: String) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.REGISTERED_PHONE] = normalizedPhone
            prefs[Keys.REGISTERED_PASSWORD_HASH] = passwordHash
        }
    }

    suspend fun setUserRole(role: String) {
        val safeRole = if (role == "admin") "admin" else "user"
        context.goatDataStore.edit { prefs ->
            prefs[Keys.USER_ROLE] = safeRole
        }
    }

    suspend fun saveWithdrawalAccount(
        providerId: String,
        accountNumber: String,
        accountHolderName: String,
    ) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.WITHDRAWAL_PROVIDER_ID] = providerId.trim()
            prefs[Keys.WITHDRAWAL_ACC_NO] = accountNumber.trim()
            prefs[Keys.WITHDRAWAL_ACC_NAME] = accountHolderName.trim()
        }
    }

    suspend fun setRequireTaskForWithdraw(required: Boolean) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.REQUIRE_TASK_FOR_WITHDRAW] = required
        }
    }
}
