package com.example.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.glass.GlassChip
import com.example.core.glass.GlassSegmentedControl
import com.example.data.model.AccentTheme
import com.example.data.model.AppearanceSettings
import com.example.data.model.NavigationStyle
import com.example.data.model.ThemeMode
import com.example.data.repository.AppContainer
import com.example.ui.theme.LocalDDTokens
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    container: AppContainer,
    settings: AppearanceSettings,
    onOpenEmulatorCenter: () -> Unit,
    onOpenGraphicsGuide: () -> Unit,
    onOpenControllerCenter: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onOpenCloudSync: () -> Unit,
    contentBottomPadding: PaddingValues = PaddingValues(bottom = 104.dp)
) {
    val tokens = LocalDDTokens.current
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = contentBottomPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Column {
            Text("CONFIGURATION", style = MaterialTheme.typography.labelMedium, color = tokens.accent)
            Text("Settings", style = MaterialTheme.typography.displayMedium, color = tokens.textPrimary)
        }

        // Hub Links
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(tokens.secondaryBackground)
                .padding(horizontal = 16.dp)
        ) {
            SettingsNavRow(
                icon = Icons.Outlined.Memory,
                title = "Standalone Play! Core",
                subtitle = "Native NDK status, BIOS & launch diagnostics",
                onClick = onOpenEmulatorCenter,
                testTag = "settings_emulator_center"
            )
            HorizontalDivider(color = tokens.divider)
            SettingsNavRow(
                icon = Icons.Outlined.Tune,
                title = "Graphics & Performance Guide",
                subtitle = "Preset: ${settings.selectedGraphicsPreset.label}",
                onClick = onOpenGraphicsGuide,
                testTag = "settings_graphics_guide"
            )
            HorizontalDivider(color = tokens.divider)
            SettingsNavRow(
                icon = Icons.Outlined.Gamepad,
                title = "Controller Center",
                subtitle = "Live Android gamepad diagnostics",
                onClick = onOpenControllerCenter,
                testTag = "settings_controller_center"
            )
            HorizontalDivider(color = tokens.divider)
            SettingsNavRow(
                icon = Icons.Outlined.AutoAwesome,
                title = "AI Studio (Optional)",
                subtitle = "Offline-isolated • Never reads ISOs or saves",
                onClick = onOpenAiStudio,
                testTag = "settings_ai_studio"
            )
            HorizontalDivider(color = tokens.divider)
            SettingsNavRow(
                icon = Icons.Outlined.CloudSync,
                title = "Cloud Sync (Optional)",
                subtitle = "Google Sign-In • Metadata & preferences only",
                onClick = onOpenCloudSync,
                testTag = "settings_cloud_sync"
            )
        }

        // Appearance
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("APPEARANCE", style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
            TextButton(
                onClick = { scope.launch { container.preferences.resetAppearance() } },
                modifier = Modifier.testTag("settings_reset_appearance")
            ) {
                Icon(Icons.Outlined.RestartAlt, null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("Reset", color = tokens.accent)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Theme Mode", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            GlassSegmentedControl(
                options = ThemeMode.entries.map { it.label },
                selectedIndex = ThemeMode.entries.indexOf(settings.themeMode),
                onSelect = { idx ->
                    scope.launch { container.preferences.setThemeMode(ThemeMode.entries[idx]) }
                },
                testTagPrefix = "theme_mode"
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Accent Color", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AccentTheme.entries.forEach { accent ->
                    val selected = settings.accentTheme == accent
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { scope.launch { container.preferences.setAccentTheme(accent) } }
                            .padding(4.dp)
                            .testTag("accent_${accent.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(accent.colorHex))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) tokens.textPrimary else tokens.divider,
                                    shape = CircleShape
                                )
                        )
                        Text(
                            text = accent.label.substringBefore(' '),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) tokens.accent else tokens.textMuted
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(tokens.secondaryBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsSwitchRow(
                title = "Show Hero Artwork",
                checked = settings.showArtwork,
                onCheckedChange = { scope.launch { container.preferences.setShowArtwork(it) } }
            )
            HorizontalDivider(color = tokens.divider)
            SettingsSliderRow(
                title = "Background Dimming",
                value = settings.backgroundDim,
                valueLabel = "${(settings.backgroundDim * 100).toInt()}%",
                valueRange = 0f..0.85f,
                onValueChange = { scope.launch { container.preferences.setBackgroundDim(it) } }
            )
            HorizontalDivider(color = tokens.divider)
            SettingsSliderRow(
                title = "Glass Opacity",
                value = settings.glassTransparency,
                valueLabel = "${(settings.glassTransparency * 100).toInt()}%",
                valueRange = 0.45f..0.96f,
                onValueChange = { scope.launch { container.preferences.setGlassTransparency(it) } }
            )
            HorizontalDivider(color = tokens.divider)
            SettingsSliderRow(
                title = "Blur Intensity",
                value = settings.blurIntensity,
                valueLabel = "${(settings.blurIntensity * 100).toInt()}%",
                valueRange = 0f..1f,
                onValueChange = { scope.launch { container.preferences.setBlurIntensity(it) } }
            )
            HorizontalDivider(color = tokens.divider)
            SettingsSwitchRow(
                title = "Optical Caustics Dispersion",
                checked = settings.causticsEnabled,
                onCheckedChange = { scope.launch { container.preferences.setCausticsEnabled(it) } }
            )
            HorizontalDivider(color = tokens.divider)
            SettingsSwitchRow(
                title = "Liquid Droplet Press FX",
                checked = settings.dropletFxEnabled,
                onCheckedChange = { scope.launch { container.preferences.setDropletFxEnabled(it) } }
            )
            HorizontalDivider(color = tokens.divider)
            SettingsSwitchRow(
                title = "Reduced Transparency",
                checked = settings.reducedTransparency,
                onCheckedChange = { scope.launch { container.preferences.setReducedTransparency(it) } }
            )
            HorizontalDivider(color = tokens.divider)
            SettingsSwitchRow(
                title = "Reduced Motion",
                checked = settings.reducedMotion,
                onCheckedChange = { scope.launch { container.preferences.setReducedMotion(it) } }
            )
            HorizontalDivider(color = tokens.divider)
            SettingsSliderRow(
                title = "Animation Speed",
                value = settings.animationSpeed,
                valueLabel = "${"%.1f".format(settings.animationSpeed)}x",
                valueRange = 0.5f..2.0f,
                onValueChange = { scope.launch { container.preferences.setAnimationSpeed(it) } }
            )
            HorizontalDivider(color = tokens.divider)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Navigation Style", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NavigationStyle.entries.forEach { style ->
                        GlassChip(
                            label = style.label,
                            selected = settings.navigationStyle == style,
                            onClick = { scope.launch { container.preferences.setNavigationStyle(style) } }
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(tokens.secondaryBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("PRIVACY & OFFLINE FIRST", style = MaterialTheme.typography.labelSmall, color = tokens.accent)
            Text(
                "Core launcher features work offline with no account required. If you enable optional Cloud Sync, only profile metadata, save index checksums, and appearance preferences are synced behind Google Sign-In. Downhill Native Android never uploads ISOs, BIOS files, raw save files, or controller hardware info.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    val tokens = LocalDDTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = tokens.textMuted)
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalDDTokens.current
    Row(
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = tokens.textPrimary)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsSliderRow(
    title: String,
    value: Float,
    valueLabel: String,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val tokens = LocalDDTokens.current
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = tokens.textPrimary)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = tokens.accent)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = tokens.elevatedSurface
            )
        )
    }
}
