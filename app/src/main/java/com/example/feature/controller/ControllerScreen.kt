package com.example.feature.controller

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.glass.GlassChip
import com.example.core.glass.GlassContainer
import com.example.ui.theme.LocalDDTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControllerScreen(
    viewModel: ControllerViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tokens = LocalDDTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("controller_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = tokens.textPrimary)
                }
                Column {
                    Text("INPUT DIAGNOSTICS", style = MaterialTheme.typography.labelMedium, color = tokens.accent)
                    Text("Controller Center", style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
                }
            }
            IconButton(onClick = { viewModel.refreshDevices("Refreshed device list.") }) {
                Icon(Icons.Rounded.Refresh, "Refresh gamepads", tint = tokens.textSecondary)
            }
        }

        GlassContainer(
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CONNECTED DEVICES", style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
                if (state.controllers.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.Gamepad, null, tint = tokens.textMuted, modifier = Modifier.size(20.dp))
                        Text(
                            "No Bluetooth or USB gamepad detected. Pair a PS3/PS4/PS5 or HID controller to test live inputs.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }
                } else {
                    state.controllers.forEachIndexed { idx, device ->
                        if (idx > 0) HorizontalDivider(color = tokens.divider)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(device.name, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                Text(
                                    if (device.isGamepad) "Gamepad • ID ${device.deviceId}" else "Joystick • ID ${device.deviceId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textMuted
                                )
                            }
                            GlassChip(label = "ONLINE", statusDotColor = tokens.accent)
                        }
                    }
                }
            }
        }

        GlassContainer(
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("LIVE TELEMETRY", style = MaterialTheme.typography.labelSmall, color = tokens.accent)
                Text(state.lastEventSummary, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    StickVisualizer(
                        label = "LEFT STICK",
                        x = state.leftStickX,
                        y = state.leftStickY,
                        modifier = Modifier.weight(1f)
                    )
                    StickVisualizer(
                        label = "RIGHT STICK",
                        x = state.rightStickX,
                        y = state.rightStickY,
                        modifier = Modifier.weight(1f)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TriggerBar("L2 TRIGGER", state.leftTrigger)
                    TriggerBar("R2 TRIGGER", state.rightTrigger)
                }

                val allButtons = listOf(
                    "A / Cross", "B / Circle", "X / Square", "Y / Triangle",
                    "L1", "R1", "L2", "R2", "L3", "R3",
                    "Select", "Start", "D-Up", "D-Down", "D-Left", "D-Right"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allButtons.forEach { label ->
                        val active = label in state.pressedButtons
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) tokens.accent else tokens.surface)
                                .border(1.dp, if (active) tokens.accent else tokens.divider, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) tokens.onAccent else tokens.textSecondary
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "Note: Button mapping must be configured inside your emulator's Controller Settings. DD Launcher cannot remotely rewrite emulator bindings.",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textMuted
        )
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun StickVisualizer(
    label: String,
    x: Float,
    y: Float,
    modifier: Modifier = Modifier
) {
    val tokens = LocalDDTokens.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(tokens.secondaryBackground)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    color = tokens.divider,
                    radius = radius * 0.9f,
                    center = center,
                    style = Stroke(width = 2f)
                )
                drawLine(
                    color = tokens.divider.copy(alpha = 0.6f),
                    start = Offset(center.x, 8f),
                    end = Offset(center.x, size.height - 8f),
                    strokeWidth = 1.5f
                )
                drawLine(
                    color = tokens.divider.copy(alpha = 0.6f),
                    start = Offset(8f, center.y),
                    end = Offset(size.width - 8f, center.y),
                    strokeWidth = 1.5f
                )
                val dotCenter = Offset(
                    x = center.x + x * (radius * 0.72f),
                    y = center.y + y * (radius * 0.72f)
                )
                drawCircle(
                    color = tokens.accent,
                    radius = radius * 0.16f,
                    center = dotCenter
                )
            }
        }
        Text(
            text = "${"%.2f".format(x)}, ${"%.2f".format(y)}",
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary
        )
    }
}

@Composable
private fun TriggerBar(label: String, value: Float) {
    val tokens = LocalDDTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
        }
        LinearProgressIndicator(
            progress = { value },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
            color = tokens.accent,
            trackColor = tokens.surface
        )
    }
}
