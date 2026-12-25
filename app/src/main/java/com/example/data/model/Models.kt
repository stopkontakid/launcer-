package com.example.data.model

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class AccentTheme(val label: String, val colorHex: Long) {
    FACTORY_LIME("Factory Lime", 0xFFC5EF43),
    TITANIUM_SILVER("Titanium Silver", 0xFFC4CBD4),
    RACING_RED("Racing Red", 0xFFE5484D),
    ELECTRIC_BLUE("Electric Blue", 0xFF4B9BFF),
    DESERT_SAND("Desert Sand", 0xFFD6B485),
    MONOCHROME("Monochrome", 0xFFF4F5F7)
}

enum class NavigationStyle(val label: String) {
    FLOATING_CAPSULE("Floating Capsule"),
    COMPACT_DOCK("Compact Dock")
}

enum class SaveCategory(val label: String) {
    MEMORY_CARD("Memory Card"),
    SAVE_STATE("Save State")
}

enum class IsoAccessStatus(val label: String) {
    READY("Ready"),
    MISSING("File Missing"),
    PERMISSION_REVOKED("Access Revoked"),
    UNVERIFIED("Unverified")
}

enum class EmulatorLaunchMode(val label: String) {
    DIRECT_INTENT("Direct Intent"),
    MANUAL_HANDOFF("Manual Handoff")
}

enum class GraphicsPreset(val label: String, val summary: String) {
    BATTERY_SAVER("Battery Saver", "1x Native • Lower thermal draw"),
    BALANCED("Balanced", "2x Resolution • Smooth daily play"),
    PERFORMANCE("Performance", "1.5x • Fast speed-focused tuning"),
    HIGH_QUALITY("High Quality", "3x–4x • Maximum visual sharpness"),
    CUSTOM("Custom", "User-chosen emulator settings")
}

data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val accentTheme: AccentTheme = AccentTheme.TITANIUM_SILVER,
    val showArtwork: Boolean = true,
    val backgroundDim: Float = 0.24f,
    val glassTransparency: Float = 0.62f,
    val blurIntensity: Float = 0.75f,
    val reducedTransparency: Boolean = false,
    val reducedMotion: Boolean = false,
    val animationSpeed: Float = 1.0f,
    val navigationStyle: NavigationStyle = NavigationStyle.FLOATING_CAPSULE,
    val activeGameId: Long? = null,
    val activeEmulatorId: String = "standalone_play_core",
    val selectedGraphicsPreset: GraphicsPreset = GraphicsPreset.BALANCED,
    val biosUri: String? = null,
    val biosFileName: String? = null,
    val causticsEnabled: Boolean = true,
    val dropletFxEnabled: Boolean = true
)

data class GraphicsSettingRecommendation(
    val category: String,
    val title: String,
    val recommendedValue: String,
    val rationale: String
)

object GraphicsGuideCatalog {
    fun recommendationsFor(preset: GraphicsPreset): List<GraphicsSettingRecommendation> =
        when (preset) {
            GraphicsPreset.BATTERY_SAVER -> listOf(
                GraphicsSettingRecommendation("Display", "Internal Resolution", "1x Native", "Lowest GPU load and longest battery life."),
                GraphicsSettingRecommendation("Renderer", "Graphics Backend", "Vulkan", "Lower driver overhead on most modern chipsets."),
                GraphicsSettingRecommendation("Display", "Aspect Ratio", "4:3 Original", "Authentic framing with fewer rendered pixels."),
                GraphicsSettingRecommendation("Quality", "Texture Filtering", "Bilinear (PS2)", "Avoids anisotropic sampling overhead."),
                GraphicsSettingRecommendation("Quality", "Anti-Aliasing", "Off", "Saves fill-rate on mobile GPUs."),
                GraphicsSettingRecommendation("Timing", "Frame Limiter / VSync", "Enabled (100%)", "Prevents wasted frames beyond NTSC/PAL rate."),
                GraphicsSettingRecommendation("Post", "Shaders & Grading", "Off (Default)", "Brightness 50 • Contrast 50 • Saturation 50."),
                GraphicsSettingRecommendation("Overlay", "FPS / Frame Time", "Off", "Reduces UI overlay compositing.")
            )
            GraphicsPreset.BALANCED -> listOf(
                GraphicsSettingRecommendation("Display", "Internal Resolution", "2x Native (~720p)", "Crisp geometry while maintaining stable headroom."),
                GraphicsSettingRecommendation("Renderer", "Graphics Backend", "Vulkan", "Preferred on Adreno/Mali GPUs; try OpenGL if artifacts appear."),
                GraphicsSettingRecommendation("Display", "Aspect Ratio", "Widescreen (16:9)", "Enable emulator widescreen patch if compatible."),
                GraphicsSettingRecommendation("Quality", "Texture Filtering", "Bilinear (Smooth)", "Clean trail textures without harsh shimmer."),
                GraphicsSettingRecommendation("Quality", "Anisotropic Filtering", "4x", "Sharpens downhill dirt tracks at shallow angles."),
                GraphicsSettingRecommendation("Timing", "Frame Limiter / VSync", "Enabled • No Frame Skip", "Preserves smooth motion down steep runs."),
                GraphicsSettingRecommendation("Post", "Shaders & Grading", "Subtle FXAA", "Brightness 50 • Contrast 52 • Saturation 50."),
                GraphicsSettingRecommendation("Overlay", "FPS / Frame Time", "FPS Only (Optional)", "Verify steady speed during heavy dust/particles.")
            )
            GraphicsPreset.PERFORMANCE -> listOf(
                GraphicsSettingRecommendation("Display", "Internal Resolution", "1x–1.5x Native", "Prioritizes full speed on mid-range hardware."),
                GraphicsSettingRecommendation("Renderer", "Graphics Backend", "Vulkan", "Best throughput on modern SoCs."),
                GraphicsSettingRecommendation("Display", "Aspect Ratio", "4:3 Original", "Minimal overdraw during high-speed descents."),
                GraphicsSettingRecommendation("Quality", "Texture Filtering", "Nearest / PS2", "Fastest texture sampling path."),
                GraphicsSettingRecommendation("Quality", "Anisotropic / AA", "Off", "Frees GPU bandwidth for particle scenes."),
                GraphicsSettingRecommendation("Timing", "Frame Skipping", "Off (1 max if needed)", "Only skip frames if hardware drops below 100%."),
                GraphicsSettingRecommendation("Overlay", "FPS / Frame Time", "FPS + Frame Time", "Useful for tuning EE cycle rate on device.")
            )
            GraphicsPreset.HIGH_QUALITY -> listOf(
                GraphicsSettingRecommendation("Display", "Internal Resolution", "3x–4x Native (1080p+)", "Flagship-tier sharpness for large displays & tablets."),
                GraphicsSettingRecommendation("Renderer", "Graphics Backend", "Vulkan", "Pair with OpenGL fallback if shadow issues arise."),
                GraphicsSettingRecommendation("Display", "Aspect Ratio", "Widescreen (16:9)", "Cinematic view with widescreen patch enabled."),
                GraphicsSettingRecommendation("Quality", "Texture Filtering", "Bilinear (Forced)", "Smooth alpine skies and UI plates."),
                GraphicsSettingRecommendation("Quality", "Anisotropic Filtering", "8x–16x", "Maximum clarity on distant mountain switchbacks."),
                GraphicsSettingRecommendation("Quality", "Anti-Aliasing", "FXAA / CAS", "Softens jagged bike spokes and rock edges."),
                GraphicsSettingRecommendation("Post", "Brightness / Contrast", "52 / 54 / 52", "Subtle clarity lift in shadowed forest sections."),
                GraphicsSettingRecommendation("Overlay", "FPS / Frame Time", "Optional", "Monitor thermal throttling over long sessions.")
            )
            GraphicsPreset.CUSTOM -> listOf(
                GraphicsSettingRecommendation("Display", "Internal Resolution", "User Defined", "Adjust directly in the emulator's Graphics tab."),
                GraphicsSettingRecommendation("Renderer", "Graphics Backend", "Vulkan or OpenGL", "Test both backends per device driver."),
                GraphicsSettingRecommendation("Display", "Aspect Ratio", "4:3 or 16:9", "Match display preference and patch support."),
                GraphicsSettingRecommendation("Quality", "Filtering / AA / Shaders", "Manual", "Keep brightness, contrast, and saturation balanced."),
                GraphicsSettingRecommendation("Timing", "VSync / Frame Limiter", "Recommended On", "Prevents runaway frame pacing and audio drift.")
            )
        }
}
