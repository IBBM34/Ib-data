package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ibDataStore by preferencesDataStore(name = "ibdata_preferences")

class ThemePreferencesRepository(private val context: Context) {
    private val darkModeKey = booleanPreferencesKey("dark_mode_enabled")
    private val hideBalanceKey = booleanPreferencesKey("hide_wallet_balance")

    val darkModeFlow: Flow<Boolean> = context.ibDataStore.data.map { prefs ->
        prefs[darkModeKey] ?: false
    }

    val hideBalanceFlow: Flow<Boolean> = context.ibDataStore.data.map { prefs ->
        prefs[hideBalanceKey] ?: false
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.ibDataStore.edit { prefs ->
            prefs[darkModeKey] = enabled
        }
    }

    suspend fun setHideBalance(hidden: Boolean) {
        context.ibDataStore.edit { prefs ->
            prefs[hideBalanceKey] = hidden
        }
    }
}
