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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.common.FormatUtils
import com.example.core.glass.GlassChip
import com.example.core.glass.GlassContainer
import com.example.core.glass.TactilePrimaryButton
import com.example.data.local.LaunchRecordEntity
import com.example.data.model.AppearanceSettings
import com.example.data.model.GraphicsGuideCatalog
import com.example.data.model.GraphicsPreset
import com.example.data.repository.AppContainer
import com.example.integration.emulator.EmulatorRegistry
import com.example.ui.theme.LocalDDTokens
import kotlinx.coroutines.launch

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
    val adapters = remember { EmulatorRegistry.getAllAdapters() }
    val selectedAdapter = EmulatorRegistry.getAdapter(settings.activeEmulatorId)
    val activeSnapshot = selectedAdapter.inspectStatus(context)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("emulator_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = tokens.textPrimary)
            }
            Column {
                Text("INTEGRATIONS", style = MaterialTheme.typography.labelMedium, color = tokens.accent)
                Text("Emulator Center", style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
            }
        }

        GlassContainer(
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(activeSnapshot.displayName, style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                    GlassChip(
                        label = if (activeSnapshot.isInstalled) "INSTALLED" else "MISSING",
                        statusDotColor = if (activeSnapshot.isInstalled) tokens.accent else tokens.warning
                    )
                }
                Text(activeSnapshot.statusDetail, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                HorizontalDivider(color = tokens.divider)
                CapabilityRow("Direct ISO Launch Intent", if (activeSnapshot.supportsDirectIsoBoot) "Supported" else "Manual Handoff")
                CapabilityRow("External Settings Injection", "Not exposed by emulator")
                CapabilityRow("Direct Save Folder Access", "Use SAF Import / Export")
                CapabilityRow(
                    "Last Launch Result",
                    latestLaunch?.let { "${if (it.success) "OK" else "Failed"} • ${FormatUtils.formatShortDate(it.launchedAt)}" } ?: "None recorded"
                )
                Spacer(modifier = Modifier.height(2.dp))
                TactilePrimaryButton(
                    text = "Open Emulator App",
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = { selectedAdapter.openEmulatorApp(context) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "open_emulator_app_button"
                )
            }
        }

        Text("SELECT EMULATOR ADAPTER", style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.secondaryBackground, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            adapters.forEachIndexed { idx, adapter ->
                if (idx > 0) HorizontalDivider(color = tokens.divider)
                val snap = adapter.inspectStatus(context)
                val selected = adapter.emulatorId == settings.activeEmulatorId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch { container.preferences.setActiveEmulatorId(adapter.emulatorId) }
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(adapter.displayName, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        Text(
                            if (adapter.packageName.isNotBlank()) adapter.packageName else "Any emulator • Guided handoff",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textMuted
                        )
                    }
                    if (selected) {
                        Icon(Icons.Rounded.CheckCircle, "Selected", tint = tokens.accent)
                    } else {
                        Text(if (snap.isInstalled) "Select" else "Missing", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                    }
                }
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
                    Text("Preset: ${settings.selectedGraphicsPreset.label} • Reference only", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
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
                Text("TROUBLESHOOTING", style = MaterialTheme.typography.labelSmall, color = tokens.warning)
                Text("• If direct boot opens only the emulator menu, verify your ISO folder is added inside NetherSX2 / AetherSX2.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                Text("• Android restricts direct access to another app's private memory cards. Export saves via the emulator, then import them in Saves.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                Text("• DD Launcher does not boost CPU/RAM or alter emulator FPS on its own.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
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
            .background(tokens.background)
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
                Text("RECOMMENDED GUIDE", style = MaterialTheme.typography.labelMedium, color = tokens.warning)
                Text("Graphics & Tuning", style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
            }
        }

        GlassContainer(
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Because NetherSX2 and AetherSX2 do not expose a public configuration API, these presets act as recommended manual configuration guides rather than automatically applied settings.",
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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.secondaryBackground, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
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
