package com.example.feature.cloud

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.common.FormatUtils
import com.example.core.glass.GlassActionButton
import com.example.core.glass.GlassChip
import com.example.core.glass.GlassContainer
import com.example.core.glass.TactilePrimaryButton
import com.example.data.cloud.CloudSyncRepository
import com.example.data.repository.AppContainer
import com.example.ui.theme.LocalDDTokens
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

@Composable
fun CloudSyncScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalDDTokens.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val isFirebaseReady = remember(context) {
        try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }
    var currentUser by remember {
        mutableStateOf(if (isFirebaseReady) Firebase.auth.currentUser else null)
    }
    var authError by remember {
        mutableStateOf<String?>(
            if (isFirebaseReady) null
            else "Cloud Sync is unavailable in this build (google-services.json was not included)."
        )
    }

    DisposableEffect(isFirebaseReady) {
        if (!isFirebaseReady) return@DisposableEffect onDispose {}
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(isFirebaseReady) {
        if (isFirebaseReady && currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("cloud_sync_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = tokens.textPrimary)
                }
                Column {
                    Text("OPTIONAL FIREBASE", style = MaterialTheme.typography.labelMedium, color = tokens.accent)
                    Text("Cloud Sync", style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
                }
            }
            if (currentUser != null) {
                IconButton(
                    onClick = {
                        signOutFromCloud(credentialManager, scope) {
                            currentUser = null
                        }
                    },
                    modifier = Modifier.testTag("cloud_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, "Sign out", tint = tokens.textSecondary)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        GlassChip(
            label = "Metadata & preferences only • Never uploads ISOs or saves",
            icon = Icons.Outlined.Shield,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))

        val user = currentUser
        if (user == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                GlassContainer(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.CloudSync,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "Sync Settings Across Devices",
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Sign in with Google to sync your launcher profile catalog, save backup index checksums, and appearance preferences using Firebase Firestore. ISO images and raw save files always stay strictly on your device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                        authError?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.error
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        GoogleSignInButton(
                            onAuthSuccess = {
                                authError = null
                                currentUser = Firebase.auth.currentUser
                            },
                            onAuthError = { msg -> authError = msg },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            val uid = user.uid
            key(uid) {
                val repo = remember(context) { CloudSyncRepository(context) }
                val viewModel: CloudSyncViewModel = viewModel(
                    key = uid,
                    factory = CloudSyncViewModel.factory(uid, container, repo)
                )
                CloudSyncContent(
                    email = user.email ?: "Signed in",
                    viewModel = viewModel
                )
            }
        }
    }
}

@Composable
private fun CloudSyncContent(
    email: String,
    viewModel: CloudSyncViewModel
) {
    val tokens = LocalDDTokens.current
    val profilesState by viewModel.cloudProfiles.collectAsStateWithLifecycle()
    val savesState by viewModel.cloudSaves.collectAsStateWithLifecycle()
    val prefsState by viewModel.cloudPreferences.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlassContainer(
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.CloudDone, null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                    Text(email, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                }
                if (isSyncing) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = tokens.accent,
                        trackColor = tokens.surface
                    )
                }
                TactilePrimaryButton(
                    text = if (isSyncing) "Syncing…" else "Sync Local Metadata to Cloud",
                    icon = Icons.Outlined.CloudSync,
                    enabled = !isSyncing,
                    onClick = viewModel::syncAllMetadataToCloud,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "cloud_sync_push_button"
                )
                statusMessage?.let { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = tokens.accent, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::clearMessage) {
                            Text("OK", color = tokens.accent)
                        }
                    }
                }
            }
        }

        // Cloud Preferences
        Text("CLOUD PREFERENCES", style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
        when (val p = prefsState) {
            CloudListState.Loading -> Text("Loading…", style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
            is CloudListState.Error -> Text(p.message, style = MaterialTheme.typography.bodySmall, color = tokens.error)
            is CloudListState.Success -> {
                val cloudPrefs = p.data
                if (cloudPrefs == null) {
                    Text("No cloud preferences saved yet. Tap Sync above to upload.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                } else {
                    GlassContainer(
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "${cloudPrefs.themeMode} • ${cloudPrefs.accentTheme.replace('_', ' ')} • ${cloudPrefs.selectedGraphicsPreset.replace('_', ' ')}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary
                            )
                            GlassActionButton(
                                text = "Apply Cloud Preferences Here",
                                icon = Icons.Outlined.Download,
                                onClick = { viewModel.applyCloudPreferencesToDevice(cloudPrefs) },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "cloud_apply_prefs_button"
                            )
                        }
                    }
                }
            }
        }

        // Cloud Game Profile Metadata
        Text("SYNCED GAME PROFILES", style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
        when (val g = profilesState) {
            CloudListState.Loading -> Text("Loading…", style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
            is CloudListState.Error -> Text(g.message, style = MaterialTheme.typography.bodySmall, color = tokens.error)
            is CloudListState.Success -> {
                if (g.data.isEmpty()) {
                    Text("No profile metadata synced yet.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tokens.secondaryBackground, RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        g.data.forEachIndexed { idx, profile ->
                            if (idx > 0) HorizontalDivider(color = tokens.divider)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(profile.displayName, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                    Text(
                                        "${profile.fileName} • ${FormatUtils.formatBytes(profile.fileSizeBytes)}" +
                                            (profile.detectedSerial?.let { " • $it" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textMuted
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteCloudProfile(profile.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, "Remove from cloud", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Cloud Save Catalog
        Text("SYNCED SAVE CATALOG INDEX", style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
        when (val s = savesState) {
            CloudListState.Loading -> Text("Loading…", style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
            is CloudListState.Error -> Text(s.message, style = MaterialTheme.typography.bodySmall, color = tokens.error)
            is CloudListState.Success -> {
                if (s.data.isEmpty()) {
                    Text("No save catalog entries synced yet.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tokens.secondaryBackground, RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        s.data.forEachIndexed { idx, entry ->
                            if (idx > 0) HorizontalDivider(color = tokens.divider)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.displayName, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                    Text(
                                        "${entry.category} • ${entry.saveFormat} • ${FormatUtils.formatBytes(entry.fileSizeBytes)} • ${FormatUtils.shortenChecksum(entry.checksumSha256)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textMuted
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteCloudSaveEntry(entry.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, "Remove from cloud", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(28.dp))
    }
}
