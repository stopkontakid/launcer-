package com.example.ui.theme

import android.app.Activity
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AccentTheme
import com.example.data.model.AppearanceSettings
import com.example.data.model.NavigationStyle
import com.example.data.model.ThemeMode

@Immutable
data class DDVisualTokens(
    val isDark: Boolean,
    val background: Color,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val secondaryBackground: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val causticCyan: Color = CausticCyan,
    val causticAmber: Color = CausticAmber,
    val warning: Color = StatusWarning,
    val error: Color = StatusError,
    val success: Color = StatusSuccess,
    val glassTransparency: Float = 0.62f,
    val blurIntensity: Float = 0.75f,
    val reducedTransparency: Boolean = false,
    val reducedMotion: Boolean = false,
    val animationSpeed: Float = 1.0f,
    val showArtwork: Boolean = true,
    val backgroundDim: Float = 0.24f,
    val navigationStyle: NavigationStyle = NavigationStyle.FLOATING_CAPSULE,
    val causticsEnabled: Boolean = true,
    val dropletFxEnabled: Boolean = true,
    val supportsNativeBlur: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
) {
    fun durationMs(baseMs: Int): Int {
        if (reducedMotion) return 0
        val speed = animationSpeed.coerceIn(0.5f, 2.0f)
        return (baseMs / speed).toInt().coerceIn(0, 600)
    }
}

val LocalDDTokens = staticCompositionLocalOf {
    DDVisualTokens(
        isDark = false,
        background = LightBackground,
        backgroundTop = LightBackgroundTop,
        backgroundBottom = LightBackgroundBottom,
        secondaryBackground = LightSecondaryBg,
        surface = LightSurface,
        elevatedSurface = LightElevatedSurface,
        divider = LightDivider,
        textPrimary = LightTextPrimary,
        textSecondary = LightTextSecondary,
        textMuted = LightTextMuted,
        accent = TitaniumAnodized,
        onAccent = Color.White
    )
}

private val DDShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun DDLauncherTheme(
    settings: AppearanceSettings = AppearanceSettings(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val rawAccent = Color(settings.accentTheme.colorHex)
    val accent = when {
        !isDark && settings.accentTheme == AccentTheme.TITANIUM_SILVER -> TitaniumAnodized
        !isDark && settings.accentTheme == AccentTheme.MONOCHROME -> TitaniumDeep
        !isDark && settings.accentTheme == AccentTheme.FACTORY_LIME -> Color(0xFF5D7A00)
        isDark && settings.accentTheme == AccentTheme.TITANIUM_SILVER -> TitaniumBright
        else -> rawAccent
    }
    val onAccent = if (accent.luminance() > 0.45f) Color(0xFF111419) else Color(0xFFF7F9FC)

    val context = LocalContext.current
    val systemAnimatorScale = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1.0f
        )
    }.getOrDefault(1.0f)
    val effectiveReducedMotion = settings.reducedMotion || systemAnimatorScale == 0f

    val tokens = if (isDark) {
        DDVisualTokens(
            isDark = true,
            background = ObsidianBackground,
            backgroundTop = ObsidianBackgroundTop,
            backgroundBottom = ObsidianBackgroundBottom,
            secondaryBackground = ObsidianSecondaryBg,
            surface = ObsidianSurface,
            elevatedSurface = ObsidianElevatedSurface,
            divider = ObsidianDivider,
            textPrimary = ObsidianTextPrimary,
            textSecondary = ObsidianTextSecondary,
            textMuted = ObsidianTextMuted,
            accent = accent,
            onAccent = onAccent,
            glassTransparency = settings.glassTransparency,
            blurIntensity = settings.blurIntensity,
            reducedTransparency = settings.reducedTransparency,
            reducedMotion = effectiveReducedMotion,
            animationSpeed = settings.animationSpeed,
            showArtwork = settings.showArtwork,
            backgroundDim = settings.backgroundDim,
            navigationStyle = settings.navigationStyle,
            causticsEnabled = settings.causticsEnabled,
            dropletFxEnabled = settings.dropletFxEnabled
        )
    } else {
        DDVisualTokens(
            isDark = false,
            background = LightBackground,
            backgroundTop = LightBackgroundTop,
            backgroundBottom = LightBackgroundBottom,
            secondaryBackground = LightSecondaryBg,
            surface = LightSurface,
            elevatedSurface = LightElevatedSurface,
            divider = LightDivider,
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary,
            textMuted = LightTextMuted,
            accent = accent,
            onAccent = onAccent,
            glassTransparency = settings.glassTransparency,
            blurIntensity = settings.blurIntensity,
            reducedTransparency = settings.reducedTransparency,
            reducedMotion = effectiveReducedMotion,
            animationSpeed = settings.animationSpeed,
            showArtwork = settings.showArtwork,
            backgroundDim = settings.backgroundDim,
            navigationStyle = settings.navigationStyle,
            causticsEnabled = settings.causticsEnabled,
            dropletFxEnabled = settings.dropletFxEnabled
        )
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = ObsidianElevatedSurface,
            onPrimaryContainer = accent,
            secondary = ObsidianTextSecondary,
            onSecondary = ObsidianBackground,
            background = ObsidianBackground,
            onBackground = ObsidianTextPrimary,
            surface = ObsidianSurface,
            onSurface = ObsidianTextPrimary,
            surfaceVariant = ObsidianElevatedSurface,
            onSurfaceVariant = ObsidianTextSecondary,
            outline = ObsidianDivider,
            error = StatusError,
            onError = ObsidianBackground
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = LightElevatedSurface,
            onPrimaryContainer = accent,
            secondary = TitaniumCore,
            onSecondary = Color.White,
            background = LightBackground,
            onBackground = LightTextPrimary,
            surface = LightSurface,
            onSurface = LightTextPrimary,
            surfaceVariant = LightElevatedSurface,
            onSurfaceVariant = LightTextSecondary,
            outline = LightDivider,
            error = StatusError,
            onError = Color.White
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalDDTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DDLauncherTypography,
            shapes = DDShapes,
            content = content
        )
    }
}
