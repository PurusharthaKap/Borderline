package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.thresholdDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "threshold_preferences"
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val GATEKEEPER_NAME = stringPreferencesKey("gatekeeper_name")
        val PERSONALITY = stringPreferencesKey("gatekeeper_personality")
        val STRICTNESS = intPreferencesKey("gatekeeper_strictness")
        val EMERGENCY_EXPIRES_MS = longPreferencesKey("emergency_expires_ms")
        val EMERGENCY_LABEL = stringPreferencesKey("emergency_label")
        val ACTIVE_PASS_PACKAGE = stringPreferencesKey("active_pass_package")
        val ACTIVE_PASS_NAME = stringPreferencesKey("active_pass_name")
        val ACTIVE_PASS_EXPIRES_MS = longPreferencesKey("active_pass_expires_ms")
        val ACTIVE_PASS_MINUTES = intPreferencesKey("active_pass_minutes")
        val SHARE_SINGLE_APP_LIMIT = booleanPreferencesKey("share_single_app_limit")
        val PROTECTION_ENABLED = booleanPreferencesKey("protection_enabled")
        val PROTECTION_USER_PAUSED = booleanPreferencesKey("protection_user_paused")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val FOCUS_BLOCK_ACTIVE = booleanPreferencesKey("focus_block_active")
        val FOCUS_ENDS_MS = longPreferencesKey("focus_ends_ms")
        val FOCUS_SKY_MODE = stringPreferencesKey("focus_sky_mode")
    }

    val preferencesFlow: Flow<GatekeeperPreferences> = context.thresholdDataStore.data.map { prefs ->
        GatekeeperPreferences(
            gatekeeperName = prefs[Keys.GATEKEEPER_NAME]?.takeIf { it.isNotBlank() } ?: "Future Me",
            personality = GatekeeperPersonality.fromName(prefs[Keys.PERSONALITY]),
            strictness = (prefs[Keys.STRICTNESS] ?: 3).coerceIn(1, 5),
            emergencyExpiresAtMs = prefs[Keys.EMERGENCY_EXPIRES_MS] ?: 0L,
            emergencyDurationLabel = prefs[Keys.EMERGENCY_LABEL] ?: "",
            activePassPackage = prefs[Keys.ACTIVE_PASS_PACKAGE] ?: "",
            activePassAppName = prefs[Keys.ACTIVE_PASS_NAME] ?: "",
            activePassExpiresAtMs = prefs[Keys.ACTIVE_PASS_EXPIRES_MS] ?: 0L,
            activePassTotalMinutes = prefs[Keys.ACTIVE_PASS_MINUTES] ?: 0,
            shareAppLimitContext = prefs[Keys.SHARE_SINGLE_APP_LIMIT] ?: true,
            protectionEnabled = prefs[Keys.PROTECTION_ENABLED] ?: false,
            focusBlockActive = prefs[Keys.FOCUS_BLOCK_ACTIVE] ?: false,
            focusEndsAtMs = prefs[Keys.FOCUS_ENDS_MS] ?: 0L,
            focusSkyMode = FocusSkyMode.fromName(prefs[Keys.FOCUS_SKY_MODE]),
        )
    }

    suspend fun setGatekeeperName(name: String) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.GATEKEEPER_NAME] = name.trim().take(28).ifBlank { "Future Me" }
        }
    }

    suspend fun setPersonality(personality: GatekeeperPersonality) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.PERSONALITY] = personality.name
        }
    }

    suspend fun setStrictness(level: Int) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.STRICTNESS] = level.coerceIn(1, 5)
        }
    }

    suspend fun setShareSingleAppLimit(enabled: Boolean) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.SHARE_SINGLE_APP_LIMIT] = enabled
        }
    }

    val isProtectionUserPausedFlow: Flow<Boolean> = context.thresholdDataStore.data.map { prefs ->
        prefs[Keys.PROTECTION_USER_PAUSED] ?: false
    }

    val onboardingCompletedFlow: Flow<Boolean> = context.thresholdDataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }

    suspend fun setOnboardingCompleted(completed: Boolean = true) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setProtectionEnabled(enabled: Boolean) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.PROTECTION_ENABLED] = enabled
            prefs[Keys.PROTECTION_USER_PAUSED] = !enabled
        }
    }

    suspend fun setFocusBlockState(active: Boolean, endsAtMs: Long = 0L) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.FOCUS_BLOCK_ACTIVE] = active
            prefs[Keys.FOCUS_ENDS_MS] = if (active) endsAtMs else 0L
        }
    }

    suspend fun setFocusSkyMode(mode: FocusSkyMode) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.FOCUS_SKY_MODE] = mode.name
        }
    }

    suspend fun activateEmergencyPass(duration: EmergencyDuration, expiresAtMs: Long) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.EMERGENCY_EXPIRES_MS] = expiresAtMs
            prefs[Keys.EMERGENCY_LABEL] = duration.label
        }
    }

    suspend fun clearEmergencyPass() {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.EMERGENCY_EXPIRES_MS] = 0L
            prefs[Keys.EMERGENCY_LABEL] = ""
        }
    }

    suspend fun activateAppPass(packageName: String, appName: String, totalMinutes: Int, expiresAtMs: Long) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PASS_PACKAGE] = packageName
            prefs[Keys.ACTIVE_PASS_NAME] = appName
            prefs[Keys.ACTIVE_PASS_MINUTES] = totalMinutes
            prefs[Keys.ACTIVE_PASS_EXPIRES_MS] = expiresAtMs
        }
    }

    suspend fun clearActiveAppPass() {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PASS_PACKAGE] = ""
            prefs[Keys.ACTIVE_PASS_NAME] = ""
            prefs[Keys.ACTIVE_PASS_MINUTES] = 0
            prefs[Keys.ACTIVE_PASS_EXPIRES_MS] = 0L
        }
    }
}
