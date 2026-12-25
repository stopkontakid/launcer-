package com.example.feature.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.common.FormatUtils
import com.example.core.glass.GlassChip
import com.example.core.glass.GlassContainer
import com.example.core.glass.TactilePrimaryButton
import com.example.data.local.GameProfileEntity
import com.example.data.model.IsoAccessStatus
import com.example.ui.theme.LocalDDTokens

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    contentBottomPadding: PaddingValues = PaddingValues(bottom = 104.dp)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalDDTokens.current

    var targetForReplace by remember { mutableStateOf<GameProfileEntity?>(null) }
    var targetForCover by remember { mutableStateOf<GameProfileEntity?>(null) }
    var targetForHero by remember { mutableStateOf<GameProfileEntity?>(null) }
    var targetForRename by remember { mutableStateOf<GameProfileEntity?>(null) }
    var targetForRemove by remember { mutableStateOf<GameProfileEntity?>(null) }

    val importIsoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.importIso(uri) }

    val replaceIsoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val profile = targetForReplace
        if (uri != null && profile != null) {
            viewModel.replaceIso(profile, uri)
        }
        targetForReplace = null
    }

    val coverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val profile = targetForCover
        if (uri != null && profile != null) {
            viewModel.updateArtwork(profile, uri, isCover = true)
        }
        targetForCover = null
    }

    val heroPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val profile = targetForHero
        if (uri != null && profile != null) {
            viewModel.updateArtwork(profile, uri, isCover = false)
        }
        targetForHero = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "ISO LIBRARY",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.accent
                )
                Text(
                    text = "Game Profiles",
                    style = MaterialTheme.typography.displayMedium,
                    color = tokens.textPrimary
                )
            }
            GlassChip(
                label = "Add ISO",
                selected = true,
                icon = Icons.Rounded.Add,
                onClick = { importIsoLauncher.launch(arrayOf("*/*")) },
                testTag = "library_add_iso_button"
            )
        }

        if (state.statusMessage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            GlassContainer(
                shape = RoundedCornerShape(14.dp),
                accentRim = true,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = viewModel::clearMessage) {
                        Text("OK", color = tokens.accent)
                    }
                }
            }
        }

        if (state.isBusy) {
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = tokens.accent,
                trackColor = tokens.surface
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (state.profiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                GlassContainer(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DiscFull,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "No Disc Image Linked",
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Select your Downhill Domination .iso file from internal or SD storage. DD Launcher keeps persistent URI references and never copies gigabytes of game data.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        TactilePrimaryButton(
                            text = "Import .iso File",
                            icon = Icons.Rounded.Add,
                            onClick = { importIsoLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "library_empty_import_button"
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = contentBottomPadding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(state.profiles, key = { it.id }) { profile ->
                    val isActive = profile.id == state.activeGameId
                    val checksumState = state.checksumProgress?.takeIf { it.gameId == profile.id }
                    ProfileRow(
                        profile = profile,
                        isActive = isActive,
                        checksumProgress = checksumState?.progress,
                        onSelect = { viewModel.selectActiveGame(profile.id) },
                        onRename = { targetForRename = profile },
                        onReplaceIso = {
                            targetForReplace = profile
                            replaceIsoLauncher.launch(arrayOf("*/*"))
                        },
                        onPickCover = {
                            targetForCover = profile
                            coverPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onPickHero = {
                            targetForHero = profile
                            heroPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onVerify = { viewModel.verifyReadability(profile) },
                        onChecksum = { viewModel.calculateChecksum(profile) },
                        onCancelChecksum = viewModel::cancelChecksum,
                        onRemove = { targetForRemove = profile }
                    )
                    HorizontalDivider(
                        color = tokens.divider,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                }
            }
        }
    }

    targetForRename?.let { profile ->
        var text by remember(profile.id) { mutableStateOf(profile.displayName) }
        AlertDialog(
            onDismissRequest = { targetForRename = null },
            containerColor = tokens.elevatedSurface,
            title = { Text("Rename Profile", color = tokens.textPrimary) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Profile name") },
                    modifier = Modifier.fillMaxWidth().testTag("rename_profile_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameProfile(profile, text)
                        targetForRename = null
                    },
                    modifier = Modifier.testTag("rename_profile_confirm")
                ) {
                    Text("Save", color = tokens.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { targetForRename = null }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }

    targetForRemove?.let { profile ->
        AlertDialog(
            onDismissRequest = { targetForRemove = null },
            containerColor = tokens.elevatedSurface,
            title = { Text("Remove Launcher Profile?", color = tokens.textPrimary) },
            text = {
                Text(
                    "Removes \"${profile.displayName}\" from DD Launcher only. Your original file (${profile.fileName}) will NOT be deleted.",
                    color = tokens.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeProfileOnly(profile)
                        targetForRemove = null
                    },
                    modifier = Modifier.testTag("remove_profile_confirm")
                ) {
                    Text("Remove Profile", color = tokens.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { targetForRemove = null }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun ProfileRow(
    profile: GameProfileEntity,
    isActive: Boolean,
    checksumProgress: Float?,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onReplaceIso: () -> Unit,
    onPickCover: () -> Unit,
    onPickHero: () -> Unit,
    onVerify: () -> Unit,
    onChecksum: () -> Unit,
    onCancelChecksum: () -> Unit,
    onRemove: () -> Unit
) {
    val tokens = LocalDDTokens.current
    var menuExpanded by remember { mutableStateOf(false) }
    val status = runCatching { IsoAccessStatus.valueOf(profile.accessStatus) }
        .getOrDefault(IsoAccessStatus.UNVERIFIED)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_dd_cover_art)
    } else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.surface)
            ) {
                AsyncImage(
                    model = profile.coverArtUri ?: R.drawable.img_dd_cover_art,
                    contentDescription = "${profile.displayName} cover",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isActive) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Active profile",
                            tint = tokens.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = profile.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = profile.fileName,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = FormatUtils.formatBytes(profile.fileSizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted
                    )
                    if (profile.detectedSerial != null) {
                        Text(
                            text = "${profile.detectedSerial} • ${profile.detectedRegion ?: "—"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accent
                        )
                    }
                }

                Text(
                    text = profile.storageLocation,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                when (status) {
                                    IsoAccessStatus.READY -> tokens.accent
                                    IsoAccessStatus.MISSING, IsoAccessStatus.PERMISSION_REVOKED -> tokens.error
                                    IsoAccessStatus.UNVERIFIED -> tokens.warning
                                }
                            )
                    )
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (status) {
                            IsoAccessStatus.READY -> tokens.textSecondary
                            IsoAccessStatus.MISSING, IsoAccessStatus.PERMISSION_REVOKED -> tokens.error
                            IsoAccessStatus.UNVERIFIED -> tokens.warning
                        }
                    )
                    if (profile.checksumSha256 != null) {
                        Text(
                            text = "• SHA256 ${FormatUtils.shortenChecksum(profile.checksumSha256)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("profile_menu_${profile.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Profile actions",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = tokens.elevatedSurface
                ) {
                    DropdownMenuItem(
                        text = { Text("Set Active", color = tokens.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = tokens.accent) },
                        onClick = {
                            menuExpanded = false
                            onSelect()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Rename Profile", color = tokens.textPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = tokens.textSecondary) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Replace ISO File", color = tokens.textPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.SwapHoriz, null, tint = tokens.textSecondary) },
                        onClick = {
                            menuExpanded = false
                            onReplaceIso()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Custom Cover Art", color = tokens.textPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.Image, null, tint = tokens.textSecondary) },
                        onClick = {
                            menuExpanded = false
                            onPickCover()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Custom Hero Backdrop", color = tokens.textPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.Image, null, tint = tokens.textSecondary) },
                        onClick = {
                            menuExpanded = false
                            onPickHero()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Verify Readability", color = tokens.textPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.VerifiedUser, null, tint = tokens.textSecondary) },
                        onClick = {
                            menuExpanded = false
                            onVerify()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Calculate SHA-256", color = tokens.textPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.VerifiedUser, null, tint = tokens.textSecondary) },
                        onClick = {
                            menuExpanded = false
                            onChecksum()
                        }
                    )
                    HorizontalDivider(color = tokens.divider)
                    DropdownMenuItem(
                        text = { Text("Remove Profile Only", color = tokens.error) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = tokens.error) },
                        onClick = {
                            menuExpanded = false
                            onRemove()
                        }
                    )
                }
            }
        }

        if (checksumProgress != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "SHA-256 ${(checksumProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.accent
                    )
                    LinearProgressIndicator(
                        progress = { checksumProgress },
                        modifier = Modifier.fillMaxWidth(),
                        color = tokens.accent,
                        trackColor = tokens.surface
                    )
                }
                IconButton(onClick = onCancelChecksum) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancel checksum calculation",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
