package com.example.feature.gameplay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.core.emulator.NativeCoreBridge
import com.example.core.emulator.NativeCoreStatus
import com.example.core.glass.GlassActionButton
import com.example.core.glass.GlassChip
import com.example.core.glass.GlassContainer
import com.example.core.glass.TactilePrimaryButton
import com.example.data.model.AppearanceSettings
import com.example.ui.theme.DDLauncherTheme
import com.example.ui.theme.LocalDDTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class GameplayActivity : ComponentActivity() {

    companion object {
        const val EXTRA_ISO_URI = "extra_iso_uri"
        const val EXTRA_ISO_NAME = "extra_iso_name"

        fun createIntent(context: Context, isoUri: String, isoName: String): Intent {
            return Intent(context, GameplayActivity::class.java).apply {
                putExtra(EXTRA_ISO_URI, isoUri)
                putExtra(EXTRA_ISO_NAME, isoName)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        val isoUriString = intent.getStringExtra(EXTRA_ISO_URI)
        val isoName = intent.getStringExtra(EXTRA_ISO_NAME) ?: "Downhill Domination"

        setContent {
            DDLauncherTheme(settings = AppearanceSettings()) {
                GameplayScreenContent(
                    isoUriString = isoUriString,
                    isoName = isoName,
                    onExit = { finish() }
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val retroId = mapKeyCodeToRetroButton(event.keyCode)
        if (retroId != null) {
            when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    NativeCoreBridge.setButtonState(retroId, true)
                    return true
                }
                KeyEvent.ACTION_UP -> {
                    NativeCoreBridge.setButtonState(retroId, false)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_MOVE) {
            NativeCoreBridge.setAxisState(NativeCoreBridge.AXIS_LEFT_X, event.getAxisValue(MotionEvent.AXIS_X))
            NativeCoreBridge.setAxisState(NativeCoreBridge.AXIS_LEFT_Y, event.getAxisValue(MotionEvent.AXIS_Y))
            NativeCoreBridge.setAxisState(NativeCoreBridge.AXIS_RIGHT_X, event.getAxisValue(MotionEvent.AXIS_Z))
            NativeCoreBridge.setAxisState(NativeCoreBridge.AXIS_RIGHT_Y, event.getAxisValue(MotionEvent.AXIS_RZ))
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onPause() {
        super.onPause()
        NativeCoreBridge.setPaused(true)
    }

    override fun onResume() {
        super.onResume()
        NativeCoreBridge.setPaused(false)
    }

    override fun onDestroy() {
        NativeCoreBridge.stopGame()
        super.onDestroy()
    }

    private fun mapKeyCodeToRetroButton(keyCode: Int): Int? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> NativeCoreBridge.BTN_CROSS
        KeyEvent.KEYCODE_BUTTON_B -> NativeCoreBridge.BTN_CIRCLE
        KeyEvent.KEYCODE_BUTTON_X -> NativeCoreBridge.BTN_SQUARE
        KeyEvent.KEYCODE_BUTTON_Y -> NativeCoreBridge.BTN_TRIANGLE
        KeyEvent.KEYCODE_BUTTON_L1 -> NativeCoreBridge.BTN_L1
        KeyEvent.KEYCODE_BUTTON_R1 -> NativeCoreBridge.BTN_R1
        KeyEvent.KEYCODE_BUTTON_L2 -> NativeCoreBridge.BTN_L2
        KeyEvent.KEYCODE_BUTTON_R2 -> NativeCoreBridge.BTN_R2
        KeyEvent.KEYCODE_BUTTON_START -> NativeCoreBridge.BTN_START
        KeyEvent.KEYCODE_BUTTON_SELECT -> NativeCoreBridge.BTN_SELECT
        KeyEvent.KEYCODE_DPAD_UP -> NativeCoreBridge.BTN_DPAD_UP
        KeyEvent.KEYCODE_DPAD_DOWN -> NativeCoreBridge.BTN_DPAD_DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> NativeCoreBridge.BTN_DPAD_LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> NativeCoreBridge.BTN_DPAD_RIGHT
        else -> null
    }
}

@Composable
private fun GameplayScreenContent(
    isoUriString: String?,
    isoName: String,
    onExit: () -> Unit
) {
    val tokens = LocalDDTokens.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var status by remember { mutableStateOf<NativeCoreStatus>(NativeCoreStatus.Ready("Initializing…")) }
    var surfaceReady by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var frames by remember { mutableLongStateOf(0L) }

    var retryTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isoUriString, surfaceReady, retryTick) {
        val bundled = NativeCoreBridge.inspectBundleStatus(context)
        if (bundled is NativeCoreStatus.Missing || bundled is NativeCoreStatus.Error) {
            status = bundled
            return@LaunchedEffect
        }
        // If the previous boot crashed with a native signal, surface the exact stage instead of loop-crashing
        if (retryTick == 0L) {
            val prevLog = NativeCoreBridge.readLastBootLog(context)
            if (prevLog != null && prevLog.contains("CRASH_SIGNAL=")) {
                val tail = prevLog.lineSequence().toList().takeLast(14).joinToString("\n")
                status = NativeCoreStatus.Error(
                    "Previous Play! boot crashed.\n$tail\n\nTap Back to Launcher, or Retry after checking ISO/BIOS."
                )
                return@LaunchedEffect
            }
        } else {
            NativeCoreBridge.clearLastBootLog(context)
        }
        if (!surfaceReady) {
            return@LaunchedEffect
        }
        if (isoUriString.isNullOrBlank()) {
            status = NativeCoreStatus.Error("No ISO disc image URI was provided.")
            return@LaunchedEffect
        }
        val result = withContext(Dispatchers.IO) {
            val probe = NativeCoreBridge.probeStatus(context)
            if (probe is NativeCoreStatus.Missing) {
                return@withContext Result.failure<String>(IllegalStateException(probe.reason))
            }
            if (probe is NativeCoreStatus.Error) {
                return@withContext Result.failure<String>(IllegalStateException(probe.message))
            }
            NativeCoreBridge.startGameWithZeroCopyUri(context, Uri.parse(isoUriString))
        }
        status = result.fold(
            onSuccess = { fdPath -> NativeCoreStatus.Running(isoName, fdPath) },
            onFailure = { err ->
                val logTail = NativeCoreBridge.readLastBootLog(context)
                    ?.lineSequence()?.toList()?.takeLast(12)?.joinToString("\n")
                val baseMsg = err.localizedMessage ?: "Failed to boot ISO in Play! core."
                NativeCoreStatus.Error(
                    if (!logTail.isNullOrBlank()) "$baseMsg\n\n$logTail" else baseMsg
                )
            }
        )
    }

    LaunchedEffect(status) {
        while (status is NativeCoreStatus.Running) {
            frames = NativeCoreBridge.frameCount()
            delay(500L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10))
    ) {
        // Real Native Video Surface (zero simulated frames)
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            NativeCoreBridge.attachSurface(holder.surface)
                            surfaceReady = true
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            surfaceReady = false
                            NativeCoreBridge.detachSurface()
                        }
                    })
                }
            }
        )

        // Honest Core Status Overlay when native Play! .so isn't bundled or fails to boot
        when (val s = status) {
            is NativeCoreStatus.Missing, is NativeCoreStatus.Error -> {
                val title = if (s is NativeCoreStatus.Missing) "Standalone Play! Core Missing" else "Unable to Boot Disc"
                val message = when (s) {
                    is NativeCoreStatus.Missing -> s.reason
                    is NativeCoreStatus.Error -> s.message
                    else -> ""
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFFECEFF4), Color(0xFFDCE2EC))
                            )
                        )
                        .safeDrawingPadding()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassContainer(
                        shape = RoundedCornerShape(28.dp),
                        elevated = true,
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier.fillMaxWidth(0.86f)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.Start,
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        ) {
                            GlassChip(
                                label = "NO FAKE EMULATION",
                                icon = Icons.Outlined.Info,
                                statusDotColor = tokens.warning
                            )
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (s is NativeCoreStatus.Error) {
                                    GlassActionButton(
                                        text = "Retry Boot",
                                        icon = Icons.Rounded.Refresh,
                                        onClick = {
                                            status = NativeCoreStatus.Ready("Retrying…")
                                            retryTick++
                                        },
                                        modifier = Modifier.weight(1f),
                                        testTag = "gameplay_retry_button"
                                    )
                                }
                                TactilePrimaryButton(
                                    text = "Back to Launcher",
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    onClick = onExit,
                                    modifier = Modifier.weight(1f),
                                    testTag = "gameplay_exit_button"
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                // Top Floating Glass Telemetry Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .safeDrawingPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onExit,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .testTag("gameplay_back_icon")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Exit gameplay", tint = Color.White)
                        }
                        Text(
                            text = isoName,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                        GlassChip(
                            label = if (paused) "Paused" else "Frames: $frames",
                            statusDotColor = if (paused) tokens.warning else tokens.success
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                paused = !paused
                                NativeCoreBridge.setPaused(paused)
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .testTag("gameplay_pause_button")
                        ) {
                            Icon(
                                if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                if (paused) "Resume" else "Pause",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = { NativeCoreBridge.resetGame() },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .testTag("gameplay_reset_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, "Reset core", tint = Color.White)
                        }
                    }
                }

                // Translucent Liquid Glass Virtual DualShock 2 Overlay
                AnimatedVisibility(
                    visible = showControls && !paused,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    VirtualGlassControllerOverlay()
                }

                // Pause Drawer
                AnimatedVisibility(
                    visible = paused,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    GlassContainer(
                        shape = RoundedCornerShape(26.dp),
                        elevated = true,
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier.width(300.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Session Paused", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                            TactilePrimaryButton(
                                text = "Resume",
                                icon = Icons.Rounded.PlayArrow,
                                onClick = {
                                    paused = false
                                    NativeCoreBridge.setPaused(false)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            GlassActionButton(
                                text = if (showControls) "Hide Touch Pad" else "Show Touch Pad",
                                icon = Icons.Outlined.Info,
                                onClick = { showControls = !showControls },
                                modifier = Modifier.fillMaxWidth()
                            )
                            GlassActionButton(
                                text = "Exit to Home",
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                onClick = onExit,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualGlassControllerOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 18.dp)
    ) {
        // Shoulder triggers (top edges)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 56.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPadButton("L2", NativeCoreBridge.BTN_L2, width = 62.dp, height = 42.dp)
                GlassPadButton("L1", NativeCoreBridge.BTN_L1, width = 62.dp, height = 42.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPadButton("R1", NativeCoreBridge.BTN_R1, width = 62.dp, height = 42.dp)
                GlassPadButton("R2", NativeCoreBridge.BTN_R2, width = 62.dp, height = 42.dp)
            }
        }

        // Left D-Pad
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(164.dp)
        ) {
            GlassPadButton("▲", NativeCoreBridge.BTN_DPAD_UP, modifier = Modifier.align(Alignment.TopCenter))
            GlassPadButton("▼", NativeCoreBridge.BTN_DPAD_DOWN, modifier = Modifier.align(Alignment.BottomCenter))
            GlassPadButton("◀", NativeCoreBridge.BTN_DPAD_LEFT, modifier = Modifier.align(Alignment.CenterStart))
            GlassPadButton("▶", NativeCoreBridge.BTN_DPAD_RIGHT, modifier = Modifier.align(Alignment.CenterEnd))
        }

        // Center Start / Select
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            GlassPadButton("SELECT", NativeCoreBridge.BTN_SELECT, width = 76.dp, height = 40.dp)
            GlassPadButton("START", NativeCoreBridge.BTN_START, width = 76.dp, height = 40.dp)
        }

        // Right Face Buttons
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(164.dp)
        ) {
            GlassPadButton("△", NativeCoreBridge.BTN_TRIANGLE, modifier = Modifier.align(Alignment.TopCenter))
            GlassPadButton("✕", NativeCoreBridge.BTN_CROSS, modifier = Modifier.align(Alignment.BottomCenter))
            GlassPadButton("□", NativeCoreBridge.BTN_SQUARE, modifier = Modifier.align(Alignment.CenterStart))
            GlassPadButton("○", NativeCoreBridge.BTN_CIRCLE, modifier = Modifier.align(Alignment.CenterEnd))
        }
    }
}

@Composable
private fun GlassPadButton(
    label: String,
    retroButtonId: Int,
    modifier: Modifier = Modifier,
    width: Dp = 54.dp,
    height: Dp = 54.dp
) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "padScale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .size(width = width, height = height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (pressed) 0.42f else 0.24f),
                        Color.White.copy(alpha = if (pressed) 0.22f else 0.10f)
                    )
                )
            )
            .border(
                width = 1.2.dp,
                color = Color.White.copy(alpha = if (pressed) 0.92f else 0.52f),
                shape = CircleShape
            )
            .pointerInput(retroButtonId) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    NativeCoreBridge.setButtonState(retroButtonId, true)
                    waitForUpOrCancellation()
                    pressed = false
                    NativeCoreBridge.setButtonState(retroButtonId, false)
                }
            }
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = if (label.length > 2) 10.sp else 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
