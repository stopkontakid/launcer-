package com.example.feature.aistudio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.glass.GlassActionButton
import com.example.core.glass.GlassChip
import com.example.core.glass.GlassContainer
import com.example.core.glass.GlassSegmentedControl
import com.example.core.glass.TactilePrimaryButton
import com.example.ui.theme.LocalDDTokens

@Composable
fun AiStudioScreen(
    viewModel: AiStudioViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalDDTokens.current
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Chat, 1 = Analyze, 2 = Art

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("ai_studio_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = tokens.textPrimary)
                }
                Column {
                    Text("OPTIONAL ONLINE", style = MaterialTheme.typography.labelMedium, color = tokens.accent)
                    Text("AI Studio", style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
                }
            }
            if (activeTab == 0 && state.messages.isNotEmpty()) {
                IconButton(onClick = viewModel::clearChat) {
                    Icon(Icons.Outlined.DeleteSweep, "Clear chat", tint = tokens.textSecondary)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        GlassChip(
            label = "Offline-Isolated • Never reads ISOs or saves",
            icon = Icons.Outlined.Shield,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))
        GlassSegmentedControl(
            options = listOf("Crew Chat", "Analyze", "Artwork"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            testTagPrefix = "ai_tab"
        )
        Spacer(modifier = Modifier.height(12.dp))

        when (activeTab) {
            0 -> CrewChatTab(state = state, viewModel = viewModel, modifier = Modifier.weight(1f))
            1 -> ImageAnalyzeTab(state = state, viewModel = viewModel, modifier = Modifier.weight(1f))
            else -> ArtworkGeneratorTab(state = state, viewModel = viewModel, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun CrewChatTab(
    state: AiStudioUiState,
    viewModel: AiStudioViewModel,
    modifier: Modifier = Modifier
) {
    val tokens = LocalDDTokens.current
    var input by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChatModelTier.entries.forEach { tier ->
                GlassChip(
                    label = tier.label,
                    selected = state.selectedModel == tier,
                    onClick = { viewModel.selectModel(tier) },
                    testTag = "ai_model_${tier.name.lowercase()}"
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AssistantRole.entries.forEach { role ->
                GlassChip(
                    label = role.label,
                    selected = state.selectedRole == role,
                    onClick = { viewModel.selectRole(role) },
                    testTag = "ai_role_${role.name.lowercase()}"
                )
            }
        }

        if (state.messages.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                GlassContainer(
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${state.selectedRole.label} • ${state.selectedModel.modelId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accent
                        )
                        Text(
                            text = "Ask about NetherSX2 tuning, Downhill Domination lines, or Android storage troubleshooting. Deep mode uses High Thinking.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (msg.isUser) tokens.accent else tokens.surface)
                                .border(
                                    1.dp,
                                    if (msg.isUser) tokens.accent else tokens.divider,
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!msg.isUser && msg.modelLabel != null) {
                                    Text(
                                        text = msg.modelLabel.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.accent
                                    )
                                }
                                Text(
                                    text = msg.text.ifEmpty { "Thinking…" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (msg.isUser) tokens.onAccent else tokens.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.chatError != null) {
            Text(
                text = state.chatError,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask crew assistant…") },
                modifier = Modifier.weight(1f).testTag("ai_chat_input"),
                maxLines = 3
            )
            IconButton(
                enabled = !state.chatBusy && input.isNotBlank(),
                onClick = {
                    val toSend = input
                    input = ""
                    viewModel.sendChatMessage(toSend)
                },
                modifier = Modifier.testTag("ai_chat_send_button")
            ) {
                if (state.chatBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = tokens.accent
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message",
                        tint = if (input.isNotBlank()) tokens.accent else tokens.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageAnalyzeTab(
    state: AiStudioUiState,
    viewModel: AiStudioViewModel,
    modifier: Modifier = Modifier
) {
    val tokens = LocalDDTokens.current
    var question by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.setAnalysisPhoto(uri) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Analyze a screenshot or controller photo with gemini-4-neon. Only the image you explicitly pick is sent.",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary
        )
        GlassActionButton(
            text = if (state.selectedPhotoBitmap == null) "Pick Screenshot / Photo" else "Change Image",
            icon = Icons.Rounded.PhotoLibrary,
            onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "ai_analyze_pick_button"
        )
        state.selectedPhotoBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Selected image for analysis",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.surface)
            )
        }
        OutlinedTextField(
            value = question,
            onValueChange = { question = it },
            label = { Text("Optional question") },
            placeholder = { Text("e.g., Check graphics settings or visual artifacts") },
            modifier = Modifier.fillMaxWidth().testTag("ai_analyze_question_input")
        )
        TactilePrimaryButton(
            text = "Analyze with Gemini",
            icon = Icons.Outlined.AutoAwesome,
            enabled = state.selectedPhotoBitmap != null && state.analysisState !is AsyncTextState.Loading,
            onClick = { viewModel.analyzeSelectedPhoto(question) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "ai_analyze_submit_button"
        )
        when (val res = state.analysisState) {
            is AsyncTextState.Loading -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = tokens.accent)
                Text("Analyzing image…", style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
            }
            is AsyncTextState.Streaming -> GlassContainer(
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(res.text, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
            }
            is AsyncTextState.Success -> GlassContainer(
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(res.text, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
            }
            is AsyncTextState.Error -> Text(
                text = res.message,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.error
            )
            AsyncTextState.Idle -> Unit
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtworkGeneratorTab(
    state: AiStudioUiState,
    viewModel: AiStudioViewModel,
    modifier: Modifier = Modifier
) {
    val tokens = LocalDDTokens.current
    var prompt by remember {
        mutableStateOf("Editorial moody downhill mountain biking poster at dusk, wet slate boulders, obsidian shadows, muted lime accent")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Generate custom cover or hero backdrop art using gemini-nano-banana-3. Select an aspect ratio below.",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ArtworkAspectRatio.entries.forEach { ratio ->
                GlassChip(
                    label = ratio.label,
                    selected = state.selectedAspectRatio == ratio,
                    onClick = { viewModel.selectAspectRatio(ratio) },
                    testTag = "ai_ratio_${ratio.label.replace(':', '_')}"
                )
            }
        }
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Artwork prompt") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("ai_artwork_prompt_input")
        )
        TactilePrimaryButton(
            text = "Generate Artwork (${state.selectedAspectRatio.label})",
            icon = Icons.Outlined.Image,
            enabled = prompt.isNotBlank() && state.artworkState !is ArtworkGenState.Loading,
            onClick = { viewModel.generateArtwork(prompt) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "ai_artwork_generate_button"
        )

        when (val art = state.artworkState) {
            ArtworkGenState.Loading -> GlassContainer(
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CircularProgressIndicator(color = tokens.accent)
                    Text(
                        text = "Generating ${state.selectedAspectRatio.label} artwork (may take 30–60s)…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary
                    )
                }
            }
            is ArtworkGenState.Success -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(
                        bitmap = art.bitmap.asImageBitmap(),
                        contentDescription = "Generated custom artwork",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(tokens.surface)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassActionButton(
                            text = "Use as Cover",
                            icon = Icons.Outlined.Image,
                            onClick = { viewModel.applyGeneratedArtworkToActiveProfile(asHeroBackground = false) },
                            modifier = Modifier.weight(1f)
                        )
                        TactilePrimaryButton(
                            text = "Use as Hero",
                            icon = Icons.Outlined.Image,
                            onClick = { viewModel.applyGeneratedArtworkToActiveProfile(asHeroBackground = true) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            is ArtworkGenState.Error -> Text(
                text = art.message,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.error
            )
            ArtworkGenState.Idle -> Unit
        }
        state.artworkNotice?.let { notice ->
            Text(text = notice, style = MaterialTheme.typography.bodySmall, color = tokens.accent)
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}
