package com.example.feature.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Memory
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
import com.example.core.emulator.NativeCoreStatus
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
                viewModel.refreshCoreStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.importIsoUri(uri) }

    val biosPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.importBiosUri(uri) }

    val heroModel: Any = state.activeGame?.backgroundArtUri
        ?.takeIf { it.isNotBlank() }
        ?: R.drawable.img_dd_hero_banner

    val isCoreReady = state.coreStatus is NativeCoreStatus.Ready || state.coreStatus is NativeCoreStatus.Bundled

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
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
                    contentDescription = "Downhill Native hero artwork",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    alpha = if (tokens.isDark) 0.72f else 0.36f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(if (isWide) 1f else 0.56f)
                        .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                )
            }

            // Studio atmospheric blend into Light Studio Titanium / Dark Obsidian canvas
            val dim = state.settings.backgroundDim.coerceIn(0f, 0.85f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to tokens.backgroundTop.copy(alpha = (0.35f + dim * 0.4f).coerceAtMost(0.85f)),
                            0.30f to tokens.background.copy(alpha = (0.45f + dim * 0.35f).coerceAtMost(0.88f)),
                            0.55f to tokens.background.copy(alpha = 0.90f),
                            0.72f to Color.Transparent
                        )
                    )
            )
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    HomeTopBar(
                        coreReady = isCoreReady,
                        onOpenCoreStatus = viewModel::showCoreStatusDialog,
                        onOpenAiStudio = onOpenAiStudio,
                        onOpenSettings = onOpenSettings
                    )
                    HeroTitleBlock(state = state)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HomeActionCluster(
                        hasGame = state.activeGame != null,
                        onPlay = viewModel::playActiveGame,
                        onAddIso = { isoPicker.launch(arrayOf("*/*")) },
                        onPickBios = { biosPicker.launch(arrayOf("*/*")) },
                        onOpenLibrary = onOpenLibrary,
                        onOpenSaves = onOpenSaves
                    )
                    HomeTelemetrySection(
                        state = state,
                        onOpenCoreStatus = viewModel::showCoreStatusDialog,
                        onOpenControllerCenter = onOpenControllerCenter,
                        onPickBios = { biosPicker.launch(arrayOf("*/*")) }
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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))
                HomeTopBar(
                    coreReady = isCoreReady,
                    onOpenCoreStatus = viewModel::showCoreStatusDialog,
                    onOpenAiStudio = onOpenAiStudio,
                    onOpenSettings = onOpenSettings
                )

                Spacer(modifier = Modifier.height(if (state.settings.showArtwork) 84.dp else 18.dp))

                HeroTitleBlock(state = state)

                if (state.statusBanner != null) {
                    GlassContainer(
                        shape = RoundedCornerShape(18.dp),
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
                    onPickBios = { biosPicker.launch(arrayOf("*/*")) },
                    onOpenLibrary = onOpenLibrary,
                    onOpenSaves = onOpenSaves
                )

                HomeTelemetrySection(
                    state = state,
                    onOpenCoreStatus = viewModel::showCoreStatusDialog,
                    onOpenControllerCenter = onOpenControllerCenter,
                    onPickBios = { biosPicker.launch(arrayOf("*/*")) }
                )
            }
        }
    }

    val sheetState = state.launchSheet
    if (sheetState != null) {
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissLaunchSheet,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.surface,
            contentColor = tokens.textPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            when (sheetState) {
                is LaunchSheetState.CoreInfo -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassChip(
                            label = if (sheetState.canProceedToGameplay) "NATIVE CORE READY" else "HONEST STATUS",
                            icon = Icons.Outlined.Memory,
                            statusDotColor = if (sheetState.canProceedToGameplay) tokens.success else tokens.warning
                        )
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
                            if (sheetState.canProceedToGameplay && sheetState.isoUri != null) {
                                TactilePrimaryButton(
                                    text = "Launch",
                                    icon = Icons.Rounded.PlayArrow,
                                    onClick = {
                                        viewModel.launchGameplayActivity(
                                            sheetState.isoUri,
                                            sheetState.isoName ?: "Downhill Domination"
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "core_info_launch_button"
                                )
                            } else {
                                TactilePrimaryButton(
                                    text = "Core Center",
                                    icon = Icons.Outlined.Memory,
                                    onClick = {
                                        viewModel.dismissLaunchSheet()
                                        onOpenEmulatorCenter()
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "core_info_center_button"
                                )
                            }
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
                            icon = Icons.Rounded.Add,
                            onClick = {
                                viewModel.dismissLaunchSheet()
                                when (sheetState.recoveryAction) {
                                    RecoveryAction.OPEN_LIBRARY,
                                    RecoveryAction.RELINK_ISO -> onOpenLibrary()
                                    RecoveryAction.OPEN_CORE_INFO -> Unit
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
    coreReady: Boolean,
    onOpenCoreStatus: () -> Unit,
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
            Image(
                painter = painterResource(R.drawable.ic_downhill_native_logo),
                contentDescription = "Downhill Native Android logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
            )
            Text(
                text = "DOWNHILL NATIVE",
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = tokens.textPrimary
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            GlassChip(
                label = if (coreReady) "CORE OK" else "PLAY! NDK",
                statusDotColor = if (coreReady) tokens.success else tokens.warning,
                onClick = onOpenCoreStatus,
                testTag = "home_core_status_chip"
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

    GlassContainer(
        shape = RoundedCornerShape(28.dp),
        alphaOverride = if (tokens.isDark) 0.56f else 0.72f,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_downhill_native_logo),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "PLAYSTATION 2 • STANDALONE",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                    Text(
                        text = "DOWNHILL NATIVE",
                        style = MaterialTheme.typography.displayMedium,
                        color = tokens.textPrimary
                    )
                }
            }

            if (game != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when (accessStatus) {
                                    IsoAccessStatus.READY -> tokens.success
                                    IsoAccessStatus.MISSING, IsoAccessStatus.PERMISSION_REVOKED -> tokens.error
                                    else -> tokens.warning
                                }
                            )
                    )
                    Text(
                        text = "${game.displayName} • ${FormatUtils.formatBytes(game.fileSizeBytes)}" +
                            (game.detectedSerial?.let { " • $it" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = "Select your Downhill Domination .iso file. Zero-copy /proc/self/fd/ opens large ISOs directly inside the embedded Play! core.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
            }
        }
    }
}

@Composable
private fun HomeActionCluster(
    hasGame: Boolean,
    onPlay: () -> Unit,
    onAddIso: () -> Unit,
    onPickBios: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSaves: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (hasGame) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TactilePrimaryButton(
                    text = "Play Game",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onPlay,
                    modifier = Modifier.weight(1.35f),
                    testTag = "play_game_button"
                )
                GlassActionButton(
                    text = "Options",
                    icon = Icons.Outlined.Tune,
                    onClick = onOpenLibrary,
                    modifier = Modifier.weight(0.9f),
                    testTag = "home_options_button"
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassActionButton(
                    text = "Saves",
                    icon = Icons.Rounded.Save,
                    onClick = onOpenSaves,
                    modifier = Modifier.weight(1f),
                    testTag = "home_quick_saves_button"
                )
                GlassActionButton(
                    text = "Select BIOS",
                    icon = Icons.Outlined.Memory,
                    onClick = onPickBios,
                    modifier = Modifier.weight(1f),
                    testTag = "home_select_bios_button"
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TactilePrimaryButton(
                    text = "Add Game ISO",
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassActionButton(
                    text = "Select BIOS",
                    icon = Icons.Outlined.Memory,
                    onClick = onPickBios,
                    modifier = Modifier.weight(1f),
                    testTag = "home_select_bios_button"
                )
                GlassActionButton(
                    text = "Saves",
                    icon = Icons.Rounded.Save,
                    onClick = onOpenSaves,
                    modifier = Modifier.weight(1f),
                    testTag = "home_quick_saves_button"
                )
            }
        }
    }
}

@Composable
private fun HomeTelemetrySection(
    state: HomeUiState,
    onOpenCoreStatus: () -> Unit,
    onOpenControllerCenter: () -> Unit,
    onPickBios: () -> Unit
) {
    val tokens = LocalDDTokens.current
    val coreLabel = when (state.coreStatus) {
        is NativeCoreStatus.Bundled -> "Bundled (Lazy Load)"
        is NativeCoreStatus.Ready -> "Play! Core Ready"
        is NativeCoreStatus.Missing -> "NDK Build Required"
        is NativeCoreStatus.Error -> "Core Error"
        else -> "Checking…"
    }

    GlassContainer(
        shape = RoundedCornerShape(24.dp),
        alphaOverride = if (tokens.isDark) 0.54f else 0.72f,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TelemetryRow(
                label = "ENGINE",
                value = coreLabel,
                onClick = onOpenCoreStatus
            )
            HorizontalDivider(color = tokens.divider.copy(alpha = 0.7f))
            TelemetryRow(
                label = "BIOS FILE",
                value = state.settings.biosFileName ?: "Tap to select (Optional)",
                onClick = onPickBios
            )
            HorizontalDivider(color = tokens.divider.copy(alpha = 0.7f))
            TelemetryRow(
                label = "ISO ACCESS",
                value = "Zero-Copy /proc/self/fd/"
            )
            HorizontalDivider(color = tokens.divider.copy(alpha = 0.7f))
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
            HorizontalDivider(color = tokens.divider.copy(alpha = 0.7f))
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
                        text = "CONTROLLER CENTER",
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
