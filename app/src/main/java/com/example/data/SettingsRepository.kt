package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "sea_shore_settings")

enum class GraphicsQuality(val label: String, val waterGridRes: Int, val terrainGridRes: Int) {
    HIGH("High (Ultra Waves)", 48, 76),
    MEDIUM("Balanced", 36, 62),
    OPTIMIZED("Battery Saver", 26, 48);

    companion object {
        fun safeValueOf(raw: String?): GraphicsQuality =
            entries.firstOrNull { it.name == raw } ?: HIGH
    }
}

enum class WeatherPreference(val label: String) {
    DYNAMIC("Dynamic Cycle"),
    SUNNY("Tropical Noon"),
    SUNSET("Golden Sunset"),
    RAIN("Tropical Storm"),
    NIGHT("Starry Night");

    companion object {
        fun safeValueOf(raw: String?): WeatherPreference =
            entries.firstOrNull { it.name == raw } ?: DYNAMIC
    }
}

enum class OrientationMode(val label: String) {
    LANDSCAPE("Landscape (Default)"),
    AUTO("Auto-Rotate"),
    PORTRAIT("Portrait");

    companion object {
        fun safeValueOf(raw: String?): OrientationMode =
            entries.firstOrNull { it.name == raw } ?: LANDSCAPE
    }
}

data class GameSettings(
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val weatherPreference: WeatherPreference = WeatherPreference.DYNAMIC,
    val cameraSensitivity: Float = 1.0f,
    val orientationMode: OrientationMode = OrientationMode.LANDSCAPE
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val MUSIC = booleanPreferencesKey("music_enabled")
        val SFX = booleanPreferencesKey("sfx_enabled")
        val GRAPHICS = stringPreferencesKey("graphics_quality")
        val WEATHER = stringPreferencesKey("weather_preference")
        val SENSITIVITY = floatPreferencesKey("camera_sensitivity")
        val ORIENTATION = stringPreferencesKey("orientation_mode")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        GameSettings(
            musicEnabled = prefs[Keys.MUSIC] ?: true,
            sfxEnabled = prefs[Keys.SFX] ?: true,
            graphicsQuality = GraphicsQuality.safeValueOf(prefs[Keys.GRAPHICS]),
            weatherPreference = WeatherPreference.safeValueOf(prefs[Keys.WEATHER]),
            cameraSensitivity = (prefs[Keys.SENSITIVITY] ?: 1.0f).coerceIn(0.4f, 2.2f),
            orientationMode = OrientationMode.safeValueOf(prefs[Keys.ORIENTATION])
        )
    }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = GameSettings(
                musicEnabled = prefs[Keys.MUSIC] ?: true,
                sfxEnabled = prefs[Keys.SFX] ?: true,
                graphicsQuality = GraphicsQuality.safeValueOf(prefs[Keys.GRAPHICS]),
                weatherPreference = WeatherPreference.safeValueOf(prefs[Keys.WEATHER]),
                cameraSensitivity = prefs[Keys.SENSITIVITY] ?: 1.0f,
                orientationMode = OrientationMode.safeValueOf(prefs[Keys.ORIENTATION])
            )
            val updated = transform(current)
            prefs[Keys.MUSIC] = updated.musicEnabled
            prefs[Keys.SFX] = updated.sfxEnabled
            prefs[Keys.GRAPHICS] = updated.graphicsQuality.name
            prefs[Keys.WEATHER] = updated.weatherPreference.name
            prefs[Keys.SENSITIVITY] = updated.cameraSensitivity
            prefs[Keys.ORIENTATION] = updated.orientationMode.name
        }
    }
}
