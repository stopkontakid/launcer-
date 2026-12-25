package com.example.feature.saves

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.FormatUtils
import com.example.core.glass.GlassActionButton
import com.example.core.glass.GlassChip
import com.example.core.glass.GlassContainer
import com.example.core.glass.GlassSegmentedControl
import com.example.core.glass.TactilePrimaryButton
import com.example.data.local.SaveBackupEntity
import com.example.data.model.SaveCategory
import com.example.ui.theme.LocalDDTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavesScreen(
    viewModel: SavesViewModel,
    contentBottomPadding: PaddingValues = PaddingValues(bottom = 104.dp)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalDDTokens.current

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Memory Cards, 1 = Save States, 2 = Backups
    var importCategory by remember { mutableStateOf(SaveCategory.MEMORY_CARD) }
    var targetForExport by remember { mutableStateOf<SaveBackupEntity?>(null) }
    var targetForRestore by remember { mutableStateOf<SaveBackupEntity?>(null) }
    var targetForRename by remember { mutableStateOf<SaveBackupEntity?>(null) }
    var targetForDelete by remember { mutableStateOf<SaveBackupEntity?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importSaveIntoVault(uri, importCategory)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val item = targetForExport
        if (uri != null && item != null) {
            viewModel.exportBackup(item, uri)
        }
        targetForExport = null
    }

    val restoreDestPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val item = targetForRestore
        if (uri != null && item != null) {
            viewModel.prepareRestore(item, uri)
        }
        targetForRestore = null
    }

    val filtered = remember(state.allBackups, selectedTab) {
        when (selectedTab) {
            0 -> state.allBackups.filter { it.category == SaveCategory.MEMORY_CARD.name }
            1 -> state.allBackups.filter { it.category == SaveCategory.SAVE_STATE.name }
            else -> state.allBackups
        }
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
                    text = "DATA VAULT",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.accent
                )
                Text(
                    text = "Saves",
                    style = MaterialTheme.typography.displayMedium,
                    color = tokens.textPrimary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(
                    label = "Import",
                    icon = Icons.Outlined.FileUpload,
                    onClick = {
                        importCategory = if (selectedTab == 1) SaveCategory.SAVE_STATE else SaveCategory.MEMORY_CARD
                        importLauncher.launch(arrayOf("*/*"))
                    },
                    testTag = "saves_import_button"
                )
                GlassChip(
                    label = "Backup",
                    selected = true,
                    icon = Icons.Outlined.Backup,
                    onClick = {
                        importCategory = if (selectedTab == 1) SaveCategory.SAVE_STATE else SaveCategory.MEMORY_CARD
                        importLauncher.launch(arrayOf("*/*"))
                    },
                    testTag = "saves_backup_button"
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Available local vault space: ${FormatUtils.formatBytes(state.availableStorageBytes)} • SAF manual import/export",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textMuted
        )

        Spacer(modifier = Modifier.height(14.dp))
        GlassSegmentedControl(
            options = listOf("Mem Cards", "States", "Backups"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            testTagPrefix = "saves_tab"
        )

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

        if (state.isWorking) {
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = tokens.accent,
                trackColor = tokens.surface
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                GlassContainer(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (selectedTab == 1) Icons.Rounded.Bookmark else Icons.Outlined.SdCard,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = when (selectedTab) {
                                0 -> "No Memory Card Saves"
                                1 -> "No Save States"
                                else -> "No Backups Yet"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "PS2 Memory Cards (.ps2 / .mcd) and Emulator Save States (.p2s) are stored separately. Export from your emulator via Storage Access Framework and import here for safe checksum-verified backups.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        TactilePrimaryButton(
                            text = if (selectedTab == 1) "Import Save State" else "Import Memory Card",
                            icon = Icons.Rounded.Add,
                            onClick = {
                                importCategory = if (selectedTab == 1) {
                                    SaveCategory.SAVE_STATE
                                } else {
                                    SaveCategory.MEMORY_CARD
                                }
                                importLauncher.launch(arrayOf("*/*"))
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "saves_empty_import_button"
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = contentBottomPadding.calculateBottomPadding())
            ) {
                items(filtered, key = { it.id }) { item ->
                    SaveRow(
                        item = item,
                        onDuplicate = { viewModel.duplicateAsBackup(item) },
                        onExport = {
                            targetForExport = item
                            exportLauncher.launch(item.originalFileName)
                        },
                        onRestore = {
                            targetForRestore = item
                            restoreDestPicker.launch(arrayOf("*/*"))
                        },
                        onVerify = { viewModel.verifyBackupChecksum(item) },
                        onRename = { targetForRename = item },
                        onDelete = { targetForDelete = item }
                    )
                    HorizontalDivider(color = tokens.divider)
                }
            }
        }
    }

    val plan = state.restorePlan
    if (plan != null) {
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissRestorePlan,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.elevatedSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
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
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = tokens.warning,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Confirm Save Restore",
                        style = MaterialTheme.typography.headlineMedium,
                        color = tokens.textPrimary
                    )
                }
                Text(
                    text = "Restoring overwrites \"${plan.destinationName}\" with \"${plan.backup.displayName}\" (${FormatUtils.formatBytes(plan.backup.fileSizeBytes)}). This cannot be undone without a safety backup.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
                GlassContainer(
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "COMPATIBILITY CHECK",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accent
                        )
                        Text(
                            text = plan.compatibilityNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textPrimary
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Create safety backup first",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textPrimary
                    )
                    Switch(
                        checked = plan.createSafetyCopy,
                        onCheckedChange = viewModel::toggleSafetyCopy,
                        modifier = Modifier.testTag("restore_safety_backup_switch")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassActionButton(
                        text = "Cancel",
                        icon = Icons.Outlined.DeleteOutline,
                        onClick = viewModel::dismissRestorePlan,
                        modifier = Modifier.weight(1f)
                    )
                    TactilePrimaryButton(
                        text = "Overwrite & Restore",
                        icon = Icons.Outlined.Restore,
                        onClick = viewModel::executeConfirmedRestore,
                        modifier = Modifier.weight(1.3f),
                        testTag = "confirm_restore_button"
                    )
                }
            }
        }
    }

    targetForRename?.let { backup ->
        var text by remember(backup.id) { mutableStateOf(backup.displayName) }
        AlertDialog(
            onDismissRequest = { targetForRename = null },
            containerColor = tokens.elevatedSurface,
            title = { Text("Rename Backup", color = tokens.textPrimary) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Backup name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameBackup(backup, text)
                    targetForRename = null
                }) {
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

    targetForDelete?.let { backup ->
        AlertDialog(
            onDismissRequest = { targetForDelete = null },
            containerColor = tokens.elevatedSurface,
            title = { Text("Delete Backup?", color = tokens.textPrimary) },
            text = {
                Text(
                    "Permanently removes \"${backup.displayName}\" from DD Launcher's local vault.",
                    color = tokens.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteBackup(backup)
                    targetForDelete = null
                }) {
                    Text("Delete", color = tokens.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { targetForDelete = null }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SaveRow(
    item: SaveBackupEntity,
    onDuplicate: () -> Unit,
    onExport: () -> Unit,
    onRestore: () -> Unit,
    onVerify: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalDDTokens.current
    var expanded by remember { mutableStateOf(false) }
    val isMemCard = item.category == SaveCategory.MEMORY_CARD.name

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (isMemCard) Icons.Outlined.SdCard else Icons.Rounded.Bookmark,
            contentDescription = null,
            tint = tokens.accent,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = FormatUtils.formatShortDate(item.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textMuted
                )
                Text(
                    text = "• ${FormatUtils.formatBytes(item.fileSizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
                Text(
                    text = "• ${item.saveFormat}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textMuted
                )
            }
            Text(
                text = "${if (isMemCard) "Memory Card" else "Save State"} • SHA256 ${FormatUtils.shortenChecksum(item.checksumSha256)}",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Box {
            IconButton(
                onClick = { expanded = true },
                modifier = Modifier.testTag("save_menu_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = "Save backup options",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = tokens.elevatedSurface
            ) {
                DropdownMenuItem(
                    text = { Text("Restore to File…", color = tokens.textPrimary) },
                    leadingIcon = { Icon(Icons.Outlined.Restore, null, tint = tokens.accent) },
                    onClick = {
                        expanded = false
                        onRestore()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Export Copy…", color = tokens.textPrimary) },
                    leadingIcon = { Icon(Icons.Outlined.FileDownload, null, tint = tokens.textSecondary) },
                    onClick = {
                        expanded = false
                        onExport()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Duplicate Backup", color = tokens.textPrimary) },
                    leadingIcon = { Icon(Icons.Outlined.Backup, null, tint = tokens.textSecondary) },
                    onClick = {
                        expanded = false
                        onDuplicate()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Verify Checksum", color = tokens.textPrimary) },
                    leadingIcon = { Icon(Icons.Outlined.VerifiedUser, null, tint = tokens.textSecondary) },
                    onClick = {
                        expanded = false
                        onVerify()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Rename", color = tokens.textPrimary) },
                    leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = tokens.textSecondary) },
                    onClick = {
                        expanded = false
                        onRename()
                    }
                )
                HorizontalDivider(color = tokens.divider)
                DropdownMenuItem(
                    text = { Text("Delete Backup", color = tokens.error) },
                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = tokens.error) },
                    onClick = {
                        expanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}
