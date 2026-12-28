package com.jusdots.jusnotes.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsManager(private val context: Context) {
    companion object {
        val API_KEY = stringPreferencesKey("api_key")
        val MODEL_ID = stringPreferencesKey("model_id")
        val THEME_PREF = stringPreferencesKey("theme_pref")
        val ANIMATIONS_ENABLED = androidx.datastore.preferences.core.booleanPreferencesKey("animations_enabled")
        val STORAGE_URI = stringPreferencesKey("storage_uri")
        val VAULT_URI = stringPreferencesKey("vault_uri")
        val HAS_SHOWN_GESTURE_HINTS = androidx.datastore.preferences.core.booleanPreferencesKey("has_shown_gesture_hints")
        val HAS_COMPLETED_ONBOARDING = androidx.datastore.preferences.core.booleanPreferencesKey("has_completed_onboarding")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val ACCENT_COLOR = intPreferencesKey("accent_color")
    }

    val apiKey: Flow<String?> = context.dataStore.data.map { it[API_KEY] }
    val modelId: Flow<String> = context.dataStore.data.map { it[MODEL_ID] ?: "google/gemini-flash-1.5" }
    val themePref: Flow<String> = context.dataStore.data.map { it[THEME_PREF] ?: "Dark" }
    val isAnimationsEnabled: Flow<Boolean> = context.dataStore.data.map { it[ANIMATIONS_ENABLED] ?: true }
    val storageUri: Flow<String?> = context.dataStore.data.map { it[STORAGE_URI] }
    val vaultUri: Flow<String?> = context.dataStore.data.map { it[VAULT_URI] }
    val hasShownGestureHints: Flow<Boolean> = context.dataStore.data.map { it[HAS_SHOWN_GESTURE_HINTS] ?: false }
    val hasCompletedOnboarding: Flow<Boolean> = context.dataStore.data.map { it[HAS_COMPLETED_ONBOARDING] ?: false }
    val viewMode: Flow<String> = context.dataStore.data.map { it[VIEW_MODE] ?: "list" }
    val accentColor: Flow<Int> = context.dataStore.data.map { it[ACCENT_COLOR] ?: 0xFFD7FF3F.toInt() }

    suspend fun saveSettings(apiKey: String, modelId: String, theme: String, animationsEnabled: Boolean) {
        context.dataStore.edit {
            it[API_KEY] = apiKey
            it[MODEL_ID] = modelId
            it[THEME_PREF] = theme
            it[ANIMATIONS_ENABLED] = animationsEnabled
        }
    }

    suspend fun saveStorageUri(uri: String?) {
        context.dataStore.edit {
            if (uri == null) {
                it.remove(STORAGE_URI)
            } else {
                it[STORAGE_URI] = uri
            }
        }
    }

    suspend fun saveVaultUri(uri: String?) {
        context.dataStore.edit {
            if (uri == null) it.remove(VAULT_URI) else it[VAULT_URI] = uri
        }
    }

    suspend fun saveHasShownGestureHints(shown: Boolean) {
        context.dataStore.edit {
            it[HAS_SHOWN_GESTURE_HINTS] = shown
        }
    }

    suspend fun saveOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[HAS_COMPLETED_ONBOARDING] = completed }
    }

    suspend fun saveViewMode(mode: String) {
        context.dataStore.edit { it[VIEW_MODE] = mode }
    }

    suspend fun saveAccentColor(color: Int) {
        context.dataStore.edit { it[ACCENT_COLOR] = color }
    }
}
