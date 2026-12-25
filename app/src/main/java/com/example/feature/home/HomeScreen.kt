package com.example.feature.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.common.FormatUtils
import com.example.core.glass.GlassActionButton
import com.example.core.glass.GlassChip
import com.example.core.glass.GlassContainer
import com.example.core.glass.TactilePrimaryButton
import com.example.data.model.IsoAccessStatus
import com.example.ui.theme.LocalDDTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenLibrary: () -> Unit,
    onOpenSaves: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEmulatorCenter: () -> Unit,
    onOpenControllerCenter: () -> Unit,
    onOpenAiStudio: () -> Unit,
    contentBottomPadding: PaddingValues = PaddingValues(bottom = 104.dp)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalDDTokens.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshEmulatorStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importIsoUri(uri)
        }
    }

    val heroModel: Any = state.activeGame?.backgroundArtUri
        ?.takeIf { it.isNotBlank() }
        ?: R.drawable.img_dd_hero_banner

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
    ) {
        val isWide = maxWidth > maxHeight && maxWidth >= 600.dp

        if (state.settings.showArtwork) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_dd_hero_banner)
            } else null

            Crossfade(
                targetState = heroModel,
                animationSpec = tween(tokens.durationMs(320)),
                label = "heroArtwork"
            ) { model ->
                AsyncImage(
                    model = model,
                    contentDescription = "Downhill Domination hero artwork",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(if (isWide) 1f else 0.62f)
                )
            }

            // Atmospheric dark scrim transitioning cleanly into background
            val dim = state.settings.backgroundDim.coerceIn(0f, 0.85f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isWide) {
                            Brush.horizontalGradient(
                                0.0f to tokens.background.copy(alpha = (0.35f + dim * 0.4f).coerceAtMost(0.92f)),
                                0.52f to tokens.background.copy(alpha = (0.65f + dim * 0.3f).coerceAtMost(0.96f)),
                                1.0f to tokens.background
                            )
                        } else {
                            Brush.verticalGradient(
                                0.0f to tokens.background.copy(alpha = (0.38f + dim * 0.35f).coerceAtMost(0.85f)),
                                0.32f to tokens.background.copy(alpha = (0.18f + dim * 0.3f).coerceAtMost(0.75f)),
                                0.56f to tokens.background.copy(alpha = 0.88f),
                                0.68f to tokens.background,
                                1.0f to tokens.background
                            )
                        }
                    )
            )
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    HomeTopBar(
                        emulatorInstalled = state.emulatorStatus?.isInstalled == true,
                        emulatorName = state.emulatorStatus?.displayName ?: "Emulator",
                        onOpenEmulatorCenter = onOpenEmulatorCenter,
                        onOpenAiStudio = onOpenAiStudio,
                        onOpenSettings = onOpenSettings
                    )
                    HeroTitleBlock(state = state)
                }
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HomeActionCluster(
                        hasGame = state.activeGame != null,
                        onPlay = viewModel::playActiveGame,
                        onAddIso = { isoPicker.launch(arrayOf("*/*")) },
                        onOpenLibrary = onOpenLibrary,
                        onOpenSaves = onOpenSaves
                    )
                    HomeTelemetrySection(
                        state = state,
                        onOpenEmulatorCenter = onOpenEmulatorCenter,
                        onOpenControllerCenter = onOpenControllerCenter
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = contentBottomPadding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))
                HomeTopBar(
                    emulatorInstalled = state.emulatorStatus?.isInstalled == true,
                    emulatorName = state.emulatorStatus?.displayName ?: "Emulator",
                    onOpenEmulatorCenter = onOpenEmulatorCenter,
                    onOpenAiStudio = onOpenAiStudio,
                    onOpenSettings = onOpenSettings
                )

                Spacer(modifier = Modifier.height(if (state.settings.showArtwork) 128.dp else 28.dp))

                HeroTitleBlock(state = state)

                if (state.statusBanner != null) {
                    GlassContainer(
                        shape = RoundedCornerShape(14.dp),
                        accentRim = true,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.statusBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::clearBanner) {
                                Text("OK", color = tokens.accent)
                            }
                        }
                    }
                }

                HomeActionCluster(
                    hasGame = state.activeGame != null,
                    onPlay = viewModel::playActiveGame,
                    onAddIso = { isoPicker.launch(arrayOf("*/*")) },
                    onOpenLibrary = onOpenLibrary,
                    onOpenSaves = onOpenSaves
                )

                HomeTelemetrySection(
                    state = state,
                    onOpenEmulatorCenter = onOpenEmulatorCenter,
                    onOpenControllerCenter = onOpenControllerCenter
                )
            }
        }
    }

    val sheetState = state.launchSheet
    if (sheetState != null) {
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissLaunchSheet,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.elevatedSurface,
            contentColor = tokens.textPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            when (sheetState) {
                is LaunchSheetState.ManualHandoff -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = sheetState.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = sheetState.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                        HorizontalDivider(color = tokens.divider)
                        sheetState.steps.forEachIndexed { idx, step ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "0${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.accent
                                )
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textPrimary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GlassActionButton(
                                text = "Close",
                                icon = Icons.Outlined.Settings,
                                onClick = viewModel::dismissLaunchSheet,
                                modifier = Modifier.weight(1f)
                            )
                            TactilePrimaryButton(
                                text = "Open App",
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                onClick = { viewModel.openEmulatorDirectly(sheetState.emulatorId) },
                                modifier = Modifier.weight(1f),
                                testTag = "handoff_open_emulator_button"
                            )
                        }
                    }
                }
                is LaunchSheetState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = tokens.error,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = sheetState.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = tokens.textPrimary
                            )
                        }
                        Text(
                            text = sheetState.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        TactilePrimaryButton(
                            text = sheetState.recoveryLabel,
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            onClick = {
                                viewModel.dismissLaunchSheet()
                                when (sheetState.recoveryAction) {
                                    RecoveryAction.OPEN_LIBRARY,
                                    RecoveryAction.RELINK_ISO -> onOpenLibrary()
                                    RecoveryAction.OPEN_EMULATOR_CENTER -> onOpenEmulatorCenter()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "launch_error_recovery_button"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    emulatorInstalled: Boolean,
    emulatorName: String,
    onOpenEmulatorCenter: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val tokens = LocalDDTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(4.dp, 18.dp)
                    .clip(CircleShape)
                    .background(tokens.accent)
            )
            Text(
                text = "DD LAUNCHER",
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = tokens.textPrimary
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            GlassChip(
                label = if (emulatorInstalled) "READY" else "NO EMU",
                statusDotColor = if (emulatorInstalled) tokens.accent else tokens.warning,
                onClick = onOpenEmulatorCenter,
                testTag = "home_emulator_status_chip"
            )
            IconButton(
                onClick = onOpenAiStudio,
                modifier = Modifier.testTag("home_ai_studio_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = "Open optional AI Studio",
                    tint = tokens.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("home_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Open Settings",
                    tint = tokens.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun HeroTitleBlock(state: HomeUiState) {
    val tokens = LocalDDTokens.current
    val game = state.activeGame
    val accessStatus = game?.accessStatus?.let {
        runCatching { IsoAccessStatus.valueOf(it) }.getOrDefault(IsoAccessStatus.UNVERIFIED)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PLAYSTATION 2",
                style = MaterialTheme.typography.labelMedium,
                color = tokens.accent
            )
            if (game?.detectedRegion != null) {
                Text(
                    text = "•",
                    color = tokens.textMuted
                )
                Text(
                    text = game.detectedRegion,
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textSecondary
                )
            }
            if (game?.detectedSerial != null) {
                Text(
                    text = "•",
                    color = tokens.textMuted
                )
                Text(
                    text = game.detectedSerial,
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textSecondary
                )
            }
        }

        Text(
            text = "DOWNHILL\nDOMINATION",
            style = MaterialTheme.typography.displayLarge,
            color = tokens.textPrimary
        )

        if (game != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            when (accessStatus) {
                                IsoAccessStatus.READY -> tokens.accent
                                IsoAccessStatus.MISSING, IsoAccessStatus.PERMISSION_REVOKED -> tokens.error
                                else -> tokens.warning
                            }
                        )
                )
                Text(
                    text = "${game.displayName}  •  ${FormatUtils.formatBytes(game.fileSizeBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text = "No disc image linked yet. Add your .iso file to start.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary
            )
        }
    }
}

@Composable
private fun HomeActionCluster(
    hasGame: Boolean,
    onPlay: () -> Unit,
    onAddIso: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSaves: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (hasGame) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TactilePrimaryButton(
                    text = "Play Game",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onPlay,
                    modifier = Modifier.weight(1.4f),
                    testTag = "play_game_button"
                )
                GlassActionButton(
                    text = "Options",
                    icon = Icons.Outlined.Tune,
                    onClick = onOpenLibrary,
                    modifier = Modifier.weight(0.85f),
                    testTag = "home_options_button"
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassActionButton(
                    text = "Saves",
                    icon = Icons.Rounded.Save,
                    onClick = onOpenSaves,
                    modifier = Modifier.weight(1f),
                    testTag = "home_quick_saves_button"
                )
                GlassActionButton(
                    text = "Add ISO",
                    icon = Icons.Rounded.Add,
                    onClick = onAddIso,
                    modifier = Modifier.weight(1f),
                    testTag = "home_add_iso_button"
                )
            }
        } else {
            GlassContainer(
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "READY TO RIDE",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalDDTokens.current.accent
                    )
                    Text(
                        text = "Link your legal Downhill Domination .iso using Android's system file picker. The file remains in place—never copied into app storage.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalDDTokens.current.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TactilePrimaryButton(
                            text = "Add Game",
                            icon = Icons.Rounded.Add,
                            onClick = onAddIso,
                            modifier = Modifier.weight(1.3f),
                            testTag = "onboarding_add_game_button"
                        )
                        GlassActionButton(
                            text = "Library",
                            icon = Icons.Outlined.BookmarkBorder,
                            onClick = onOpenLibrary,
                            modifier = Modifier.weight(0.9f),
                            testTag = "onboarding_library_button"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTelemetrySection(
    state: HomeUiState,
    onOpenEmulatorCenter: () -> Unit,
    onOpenControllerCenter: () -> Unit
) {
    val tokens = LocalDDTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(tokens.secondaryBackground)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TelemetryRow(
            label = "LAST PLAYED",
            value = FormatUtils.formatTimestamp(state.activeGame?.lastPlayedAt)
        )
        HorizontalDivider(color = tokens.divider)
        TelemetryRow(
            label = "EMULATOR",
            value = state.emulatorStatus?.displayName ?: "Not selected",
            onClick = onOpenEmulatorCenter
        )
        HorizontalDivider(color = tokens.divider)
        TelemetryRow(
            label = "ACTIVE PROFILE",
            value = state.activeGame?.displayName ?: "None linked"
        )
        HorizontalDivider(color = tokens.divider)
        TelemetryRow(
            label = "SAVE BACKUPS",
            value = if (state.backupCount == 0) {
                "No backups yet"
            } else {
                val latest = state.latestBackup
                if (latest != null) {
                    "${state.backupCount} stored • ${FormatUtils.formatShortDate(latest.updatedAt)}"
                } else {
                    "${state.backupCount} stored"
                }
            }
        )
        HorizontalDivider(color = tokens.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 40.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenControllerCenter)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Gamepad,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "CONTROLLER TESTER",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textMuted
                )
            }
            Text(
                text = "Open",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.accent
            )
        }
    }
}

@Composable
private fun TelemetryRow(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null
) {
    val tokens = LocalDDTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .clickable(onClick = onClick)
                } else Modifier
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tokens.textMuted
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (onClick != null) tokens.accent else tokens.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
