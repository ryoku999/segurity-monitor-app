package com.example.securitymonitor.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class MonitorSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val zoneId: String = "America/Lima",
    val permissionRequested: Boolean = false,
)

private val Context.monitorDataStore by preferencesDataStore("monitor-settings")

class MonitorPreferences(context: Context) {
    private val store = context.applicationContext.monitorDataStore
    private val themeKey = stringPreferencesKey("theme")
    private val zoneKey = stringPreferencesKey("zone")
    private val permissionRequestedKey = booleanPreferencesKey("receive_sms_requested")

    val settings: Flow<MonitorSettings> = store.data.catch { error ->
        if (error !is IOException) throw error
        emit(emptyPreferences())
    }.map { values ->
        MonitorSettings(
            theme = ThemeMode.entries.find { it.name == values[themeKey] } ?: ThemeMode.SYSTEM,
            zoneId = values[zoneKey] ?: MonitorSettings().zoneId,
            permissionRequested = values[permissionRequestedKey] ?: false,
        )
    }

    suspend fun setTheme(mode: ThemeMode) {
        store.edit { it[themeKey] = mode.name }
    }

    suspend fun setZone(zoneId: String) {
        val zone = ZoneId.of(zoneId)
        store.edit { it[zoneKey] = zone.id }
    }

    suspend fun setPermissionRequested(requested: Boolean) {
        store.edit { it[permissionRequestedKey] = requested }
    }
}
