package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentTheme
import com.example.data.model.AppearanceSettings
import com.example.data.model.GraphicsPreset
import com.example.data.model.NavigationStyle
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ddPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dd_launcher_preferences"
)

class PreferencesDataStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val SHOW_ARTWORK = booleanPreferencesKey("show_artwork")
        val BACKGROUND_DIM = floatPreferencesKey("background_dim")
        val GLASS_TRANSPARENCY = floatPreferencesKey("glass_transparency")
        val BLUR_INTENSITY = floatPreferencesKey("blur_intensity")
        val REDUCED_TRANSPARENCY = booleanPreferencesKey("reduced_transparency")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val ANIMATION_SPEED = floatPreferencesKey("animation_speed")
        val NAVIGATION_STYLE = stringPreferencesKey("navigation_style")
        val ACTIVE_GAME_ID = longPreferencesKey("active_game_id")
        val ACTIVE_EMULATOR_ID = stringPreferencesKey("active_emulator_id")
        val GRAPHICS_PRESET = stringPreferencesKey("graphics_preset")
    }

    val settingsFlow: Flow<AppearanceSettings> = context.ddPrefsDataStore.data.map { prefs ->
        AppearanceSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            accentTheme = prefs[Keys.ACCENT_THEME]?.let { runCatching { AccentTheme.valueOf(it) }.getOrNull() }
                ?: AccentTheme.FACTORY_LIME,
            showArtwork = prefs[Keys.SHOW_ARTWORK] ?: true,
            backgroundDim = (prefs[Keys.BACKGROUND_DIM] ?: 0.38f).coerceIn(0f, 0.85f),
            glassTransparency = (prefs[Keys.GLASS_TRANSPARENCY] ?: 0.68f).coerceIn(0.45f, 0.96f),
            blurIntensity = (prefs[Keys.BLUR_INTENSITY] ?: 0.65f).coerceIn(0f, 1f),
            reducedTransparency = prefs[Keys.REDUCED_TRANSPARENCY] ?: false,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            animationSpeed = (prefs[Keys.ANIMATION_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            navigationStyle = prefs[Keys.NAVIGATION_STYLE]?.let {
                runCatching { NavigationStyle.valueOf(it) }.getOrNull()
            } ?: NavigationStyle.FLOATING_CAPSULE,
            activeGameId = prefs[Keys.ACTIVE_GAME_ID],
            activeEmulatorId = prefs[Keys.ACTIVE_EMULATOR_ID] ?: DDDatabase.ID_NETHER_AETHER,
            selectedGraphicsPreset = prefs[Keys.GRAPHICS_PRESET]?.let {
                runCatching { GraphicsPreset.valueOf(it) }.getOrNull()
            } ?: GraphicsPreset.BALANCED
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.ddPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentTheme(accent: AccentTheme) {
        context.ddPrefsDataStore.edit { it[Keys.ACCENT_THEME] = accent.name }
    }

    suspend fun setShowArtwork(show: Boolean) {
        context.ddPrefsDataStore.edit { it[Keys.SHOW_ARTWORK] = show }
    }

    suspend fun setBackgroundDim(dim: Float) {
        context.ddPrefsDataStore.edit { it[Keys.BACKGROUND_DIM] = dim.coerceIn(0f, 0.85f) }
    }

    suspend fun setGlassTransparency(alpha: Float) {
        context.ddPrefsDataStore.edit { it[Keys.GLASS_TRANSPARENCY] = alpha.coerceIn(0.45f, 0.96f) }
    }

    suspend fun setBlurIntensity(intensity: Float) {
        context.ddPrefsDataStore.edit { it[Keys.BLUR_INTENSITY] = intensity.coerceIn(0f, 1f) }
    }

    suspend fun setReducedTransparency(enabled: Boolean) {
        context.ddPrefsDataStore.edit { it[Keys.REDUCED_TRANSPARENCY] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.ddPrefsDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setAnimationSpeed(speed: Float) {
        context.ddPrefsDataStore.edit { it[Keys.ANIMATION_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setNavigationStyle(style: NavigationStyle) {
        context.ddPrefsDataStore.edit { it[Keys.NAVIGATION_STYLE] = style.name }
    }

    suspend fun setActiveGameId(gameId: Long?) {
        context.ddPrefsDataStore.edit { prefs ->
            if (gameId == null) prefs.remove(Keys.ACTIVE_GAME_ID) else prefs[Keys.ACTIVE_GAME_ID] = gameId
        }
    }

    suspend fun setActiveEmulatorId(emulatorId: String) {
        context.ddPrefsDataStore.edit { it[Keys.ACTIVE_EMULATOR_ID] = emulatorId }
    }

    suspend fun setGraphicsPreset(preset: GraphicsPreset) {
        context.ddPrefsDataStore.edit { it[Keys.GRAPHICS_PRESET] = preset.name }
    }

    suspend fun resetAppearance() {
        context.ddPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = ThemeMode.DARK.name
            prefs[Keys.ACCENT_THEME] = AccentTheme.FACTORY_LIME.name
            prefs[Keys.SHOW_ARTWORK] = true
            prefs[Keys.BACKGROUND_DIM] = 0.38f
            prefs[Keys.GLASS_TRANSPARENCY] = 0.68f
            prefs[Keys.BLUR_INTENSITY] = 0.65f
            prefs[Keys.REDUCED_TRANSPARENCY] = false
            prefs[Keys.REDUCED_MOTION] = false
            prefs[Keys.ANIMATION_SPEED] = 1.0f
            prefs[Keys.NAVIGATION_STYLE] = NavigationStyle.FLOATING_CAPSULE.name
        }
    }
}
