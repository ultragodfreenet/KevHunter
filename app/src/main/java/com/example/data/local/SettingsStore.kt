package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kevSettingsDataStore by preferencesDataStore(name = "kevhunter_settings")

data class AppSettings(
    val timeoutMs: Int = 5000,
    val defaultCarrier: String = "MTN",
    val glowAnimationsEnabled: Boolean = true,
    val localAvatarUri: String = ""
)

class SettingsStore(private val context: Context) {
    private val timeoutKey = intPreferencesKey("timeout_ms")
    private val carrierKey = stringPreferencesKey("default_carrier")
    private val glowKey = booleanPreferencesKey("glow_animations")
    private val avatarKey = stringPreferencesKey("local_avatar_uri")

    val settings: Flow<AppSettings> = context.kevSettingsDataStore.data.map { prefs ->
        AppSettings(
            timeoutMs = prefs[timeoutKey] ?: 5000,
            defaultCarrier = prefs[carrierKey] ?: "MTN",
            glowAnimationsEnabled = prefs[glowKey] ?: true,
            localAvatarUri = prefs[avatarKey] ?: ""
        )
    }

    suspend fun setTimeoutMs(value: Int) {
        context.kevSettingsDataStore.edit { it[timeoutKey] = value.coerceIn(1500, 15000) }
    }

    suspend fun setDefaultCarrier(value: String) {
        context.kevSettingsDataStore.edit { it[carrierKey] = value }
    }

    suspend fun setGlowAnimations(value: Boolean) {
        context.kevSettingsDataStore.edit { it[glowKey] = value }
    }

    suspend fun setLocalAvatarUri(uri: String) {
        context.kevSettingsDataStore.edit { it[avatarKey] = uri }
    }
}
