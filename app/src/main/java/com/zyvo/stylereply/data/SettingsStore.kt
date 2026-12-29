package com.zyvo.stylereply.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "stylereply_settings")

data class AppSettings(
    val apiKey: String = "",
    val model: String = "gemini-2.5-flash",
    val design: String = "2",
    val customBaseUrl: String = ""
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val API_KEY = stringPreferencesKey("api_key")
        val MODEL = stringPreferencesKey("model")
        val DESIGN = stringPreferencesKey("design")
        val CUSTOM_BASE_URL = stringPreferencesKey("custom_base_url")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            apiKey = prefs[Keys.API_KEY] ?: "",
            model = prefs[Keys.MODEL] ?: "gemini-2.5-flash",
            design = prefs[Keys.DESIGN] ?: "2",
            customBaseUrl = GeminiClient.sanitizeBaseUrl(prefs[Keys.CUSTOM_BASE_URL] ?: "")
        )
    }

    suspend fun setApiKey(value: String) = context.dataStore.edit { it[Keys.API_KEY] = value.trim() }
    suspend fun setModel(value: String) = context.dataStore.edit { it[Keys.MODEL] = value.trim() }
    suspend fun setDesign(value: String) = context.dataStore.edit { it[Keys.DESIGN] = value }
    suspend fun setCustomBaseUrl(value: String) = context.dataStore.edit {
        it[Keys.CUSTOM_BASE_URL] = GeminiClient.sanitizeBaseUrl(value)
    }
}
