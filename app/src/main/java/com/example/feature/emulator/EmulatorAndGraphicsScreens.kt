package com.example.feature.emulator

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.common.FormatUtils
import com.example.core.emulator.NativeCoreBridge
import com.example.core.emulator.NativeCoreStatus
import com.example.core.glass.GlassChip
import com.example.core.glass.GlassContainer
import com.example.core.glass.TactilePrimaryButton
import com.example.data.local.LaunchRecordEntity
import com.example.data.model.AppearanceSettings
import com.example.data.model.GraphicsGuideCatalog
import com.example.data.model.GraphicsPreset
import com.example.data.repository.AppContainer
import com.example.ui.theme.LocalDDTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EmulatorCenterScreen(
    container: AppContainer,
    settings: AppearanceSettings,
    latestLaunch: LaunchRecordEntity?,
    onBack: () -> Unit,
    onOpenGraphicsGuide: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tokens = LocalDDTokens.current
    var coreStatus by remember(context) { mutableStateOf(NativeCoreBridge.inspectBundleStatus(context)) }
    var probing by remember { mutableStateOf(false) }
    val isReady = coreStatus is NativeCoreStatus.Bundled ||
        coreStatus is NativeCoreStatus.Ready ||
        coreStatus is NativeCoreStatus.Running ||
        coreStatus is NativeCoreStatus.Paused
    val statusBadge = when (coreStatus) {
        is NativeCoreStatus.Bundled -> "BUNDLED"
        is NativeCoreStatus.Ready -> "CORE READY"
        is NativeCoreStatus.Running -> "RUNNING"
        is NativeCoreStatus.Paused -> "PAUSED"
        is NativeCoreStatus.Missing -> "NDK PENDING"
        is NativeCoreStatus.Error -> "ERROR"
    }
    val statusDetail = when (val s = coreStatus) {
        is NativeCoreStatus.Bundled -> "libdownhill_host.so and libplay_libretro.so are bundled. Loading is deferred until Play Game or Test Core Load is tapped."
        is NativeCoreStatus.Ready -> "Embedded host and Play! Libretro core (${s.coreName}) loaded cleanly."
        is NativeCoreStatus.Running -> "Active standalone Play! session is running in-process."
        is NativeCoreStatus.Paused -> "Standalone Play! session is paused."
        is NativeCoreStatus.Missing -> s.reason
        is NativeCoreStatus.Error -> s.message
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("emulator_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = tokens.textPrimary)
                }
                Column {
                    Text("STANDALONE ENGINE", style = MaterialTheme.typography.labelMedium, color = tokens.accent)
                    Text("Play! Core Center", style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
                }
            }
            IconButton(
                onClick = { coreStatus = NativeCoreBridge.inspectBundleStatus(context) },
                modifier = Modifier.testTag("core_probe_refresh_button")
            ) {
                Icon(Icons.Rounded.Refresh, "Refresh bundled core check", tint = tokens.textSecondary)
            }
        }

        GlassContainer(
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(18.dp),
            accentRim = isReady,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Play! Libretro Core", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                    GlassChip(
                        label = statusBadge,
                        statusDotColor = if (isReady) tokens.success else tokens.warning
                    )
                }
                Text(statusDetail, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                HorizontalDivider(color = tokens.divider)
                CapabilityRow("Execution Mode", "Standalone In-Process (No External App)")
                CapabilityRow("Native Host Library", "libdownhill_host.so")
                CapabilityRow("Embedded PS2 Core", "libplay_libretro.so (arm64-v8a)")
                CapabilityRow("Large ISO Streaming", "Zero-copy /proc/self/fd/<fd>")
                CapabilityRow("BIOS File", settings.biosFileName ?: "Not selected (Play! HLE mode)")
                CapabilityRow(
                    "Last Launch Result",
                    latestLaunch?.let { "${if (it.success) "OK" else "Failed"} • ${FormatUtils.formatShortDate(it.launchedAt)}" } ?: "None recorded"
                )
                Spacer(modifier = Modifier.height(2.dp))
                TactilePrimaryButton(
                    text = if (probing) "Testing Core Load…" else "Test Core Load (On Demand)",
                    icon = Icons.Outlined.Memory,
                    enabled = !probing,
                    onClick = {
                        scope.launch {
                            probing = true
                            val result = withContext(Dispatchers.IO) {
                                NativeCoreBridge.probeStatus(context)
                            }
                            coreStatus = result
                            probing = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "recheck_native_core_button"
                )
            }
        }

        GlassContainer(
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenGraphicsGuide)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Graphics & Performance Guide", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                    Text("Preset: ${settings.selectedGraphicsPreset.label} • Reference tuning", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                }
                Text("View", style = MaterialTheme.typography.labelLarge, color = tokens.accent)
            }
        }

        GlassContainer(
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("BUILD & DEVICE NOTES", style = MaterialTheme.typography.labelSmall, color = tokens.warning)
                Text("• Downhill Native Android launches PS2 ISOs strictly inside its own Activity using jpd002/Play- compiled with -DBUILD_LIBRETRO_CORE=ON.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                Text("• Cloud preview builds omit the Android NDK, so libplay_libretro.so and libdownhill_host.so are compiled by GitHub Actions (arm64-v8a, android-35).", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                Text("• Selected SAF ISOs stay in place and open via ParcelFileDescriptor (/proc/self/fd/<fd>) without copying gigabytes into internal storage.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun GraphicsGuideScreen(
    container: AppContainer,
    settings: AppearanceSettings,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val tokens = LocalDDTokens.current
    val items = remember(settings.selectedGraphicsPreset) {
        GraphicsGuideCatalog.recommendationsFor(settings.selectedGraphicsPreset)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("graphics_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = tokens.textPrimary)
            }
            Column {
                Text("REFERENCE TUNING", style = MaterialTheme.typography.labelMedium, color = tokens.warning)
                Text("Graphics & Tuning", style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
            }
        }

        GlassContainer(
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "These presets document recommended PS2 rendering targets for the standalone Play! Libretro core on arm64-v8a devices. Actual FPS depends on your phone SoC and game compatibility in Play!.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GraphicsPreset.entries.forEach { preset ->
                GlassChip(
                    label = preset.label,
                    selected = settings.selectedGraphicsPreset == preset,
                    onClick = {
                        scope.launch { container.preferences.setGraphicsPreset(preset) }
                    },
                    testTag = "preset_${preset.name.lowercase()}"
                )
            }
        }

        Text(
            text = settings.selectedGraphicsPreset.summary,
            style = MaterialTheme.typography.titleMedium,
            color = tokens.accent
        )

        GlassContainer(
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                items.forEachIndexed { idx, rec ->
                    if (idx > 0) HorizontalDivider(color = tokens.divider)
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(rec.title, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            Text(rec.recommendedValue, style = MaterialTheme.typography.labelMedium, color = tokens.accent)
                        }
                        Text("${rec.category} • ${rec.rationale}", style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun CapabilityRow(label: String, value: String) {
    val tokens = LocalDDTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
        Text(value, style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
    }
}
