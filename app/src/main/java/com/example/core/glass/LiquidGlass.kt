package com.example.core.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.NavigationStyle
import com.example.ui.theme.LocalDDTokens
import kotlin.math.cos
import kotlin.math.sin

/**
 * Optical Light Studio Titanium / Dark Obsidian backdrop with subtle drifting
 * brushed-titanium arcs and soft prismatic depth orbs so translucent 3D crystal
 * glass refraction and caustics read vividly without cluttering content.
 */
@Composable
fun StudioBackdropCanvas(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalDDTokens.current
    val infinite = rememberInfiniteTransition(label = "studioDrift")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbPhase"
    )
    val effectiveDrift = if (tokens.reducedMotion) 0.35f else drift

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        tokens.backgroundTop,
                        tokens.background,
                        tokens.backgroundBottom
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            // Soft drifting titanium light orbs behind the glass UI
            val orb1Center = Offset(w * (0.18f + 0.08f * effectiveDrift), h * (0.16f + 0.04f * effectiveDrift))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (tokens.isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.85f),
                        Color.Transparent
                    ),
                    center = orb1Center,
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = orb1Center
            )

            if (tokens.causticsEnabled && !tokens.reducedTransparency) {
                val cyanOrb = Offset(w * (0.14f + 0.06f * (1f - effectiveDrift)), h * 0.48f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tokens.causticCyan.copy(alpha = if (tokens.isDark) 0.09f else 0.11f),
                            Color.Transparent
                        ),
                        center = cyanOrb,
                        radius = w * 0.52f
                    ),
                    radius = w * 0.52f,
                    center = cyanOrb
                )

                val amberOrb = Offset(w * (0.86f - 0.05f * effectiveDrift), h * 0.72f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tokens.causticAmber.copy(alpha = if (tokens.isDark) 0.07f else 0.09f),
                            Color.Transparent
                        ),
                        center = amberOrb,
                        radius = w * 0.48f
                    ),
                    radius = w * 0.48f,
                    center = amberOrb
                )
            }

            // Machined brushed-titanium concentric contour lines
            val ringColor = if (tokens.isDark) Color.White.copy(alpha = 0.035f) else Color(0xFF8C96A6).copy(alpha = 0.14f)
            val center = Offset(w * 0.82f, h * 0.14f)
            listOf(0.28f, 0.44f, 0.62f).forEach { factor ->
                drawCircle(
                    color = ringColor,
                    radius = w * factor,
                    center = center,
                    style = Stroke(width = 1.2f)
                )
            }
        }
        content()
    }
}

/**
 * Multi-layer Optical 3D Liquid Glass container:
 * - Offset cyan/amber chromatic dispersion caustic shadows
 * - Ambient occlusion drop shadow
 * - Diagonal Fresnel translucent fill
 * - Extruded top specular dome highlight & hairline edge rim (zero dark outlines)
 */
@Composable
fun GlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    alphaOverride: Float? = null,
    elevated: Boolean = false,
    accentRim: Boolean = false,
    causticStrength: Float = 1f,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalDDTokens.current
    val useOpaque = tokens.reducedTransparency
    val baseAlpha = when {
        useOpaque -> 0.96f
        else -> (alphaOverride ?: tokens.glassTransparency).coerceIn(0.45f, 0.96f)
    }

    val topBorderColor = when {
        accentRim -> tokens.accent.copy(alpha = 0.65f)
        tokens.isDark -> Color.White.copy(alpha = if (useOpaque) 0.12f else 0.24f)
        else -> Color.White.copy(alpha = 0.92f)
    }
    val bottomBorderColor = when {
        accentRim -> tokens.accent.copy(alpha = 0.22f)
        tokens.isDark -> Color.White.copy(alpha = 0.05f)
        else -> Color(0xFFA9B4C6).copy(alpha = 0.36f)
    }
    val borderBrush = Brush.linearGradient(
        colors = listOf(topBorderColor, Color.White.copy(alpha = if (tokens.isDark) 0.08f else 0.42f), bottomBorderColor)
    )

    val glassFillBrush = if (tokens.isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF282F3B).copy(alpha = (baseAlpha * 0.95f).coerceIn(0.45f, 0.98f)),
                Color(0xFF171B23).copy(alpha = (baseAlpha * 0.78f).coerceIn(0.35f, 0.96f)),
                Color(0xFF202631).copy(alpha = (baseAlpha * 0.88f).coerceIn(0.42f, 0.96f))
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (baseAlpha + 0.18f).coerceIn(0.55f, 0.98f)),
                Color(0xFFF1F5FB).copy(alpha = (baseAlpha * 0.68f).coerceIn(0.36f, 0.94f)),
                Color(0xFFE7EEF8).copy(alpha = (baseAlpha * 0.82f).coerceIn(0.44f, 0.96f))
            )
        )
    }

    val drawCaustics = tokens.causticsEnabled && !useOpaque && causticStrength > 0f

    Box(
        modifier = modifier
            .drawBehind {
                if (drawCaustics && size.width > 0f && size.height > 0f) {
                    val cyanAlpha = (if (tokens.isDark) 0.16f else 0.18f) * causticStrength
                    val amberAlpha = (if (tokens.isDark) 0.13f else 0.17f) * causticStrength
                    val spread = if (elevated) 10.dp.toPx() else 6.dp.toPx()
                    val r = (size.height * 0.85f).coerceAtLeast(1f)
                    val cyanCenter = Offset(size.width * 0.18f - spread * 0.4f, size.height + spread * 0.25f)
                    val amberCenter = Offset(size.width * 0.82f + spread * 0.4f, size.height + spread * 0.25f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(tokens.causticCyan.copy(alpha = cyanAlpha), Color.Transparent),
                            center = cyanCenter,
                            radius = r * 1.45f
                        ),
                        radius = r * 1.45f,
                        center = cyanCenter
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(tokens.causticAmber.copy(alpha = amberAlpha), Color.Transparent),
                            center = amberCenter,
                            radius = r * 1.45f
                        ),
                        radius = r * 1.45f,
                        center = amberCenter
                    )
                }
            }
            .shadow(
                elevation = if (elevated) 18.dp else 10.dp,
                shape = shape,
                ambientColor = if (tokens.isDark) Color.Black.copy(alpha = 0.52f) else Color(0xFF1A2438).copy(alpha = 0.16f),
                spotColor = if (tokens.isDark) Color.Black.copy(alpha = 0.62f) else Color(0xFF1A2438).copy(alpha = 0.20f)
            )
            .clip(shape)
            .background(glassFillBrush)
            .border(width = 1.15.dp, brush = borderBrush, shape = shape)
            .drawWithContent {
                drawContent()
                if (!useOpaque) {
                    // Top curved Fresnel specular dome reflection
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.White.copy(alpha = if (tokens.isDark) 0.16f else 0.68f),
                                0.34f to Color.White.copy(alpha = 0.02f),
                                0.85f to Color.Transparent,
                                1.0f to if (tokens.isDark) Color.Black.copy(alpha = 0.16f) else Color(0xFF9AA8BE).copy(alpha = 0.18f)
                            )
                        )
                    )
                    // Sharp top specular rim hairline
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (tokens.isDark) 0.36f else 0.96f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.08f, 1.5f),
                        end = Offset(size.width * 0.92f, 1.5f),
                        strokeWidth = 2.0f
                    )
                }
            }
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassChip(
    label: String,
    selected: Boolean = false,
    icon: ImageVector? = null,
    statusDotColor: Color? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val tokens = LocalDDTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !tokens.reducedMotion) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 400f),
        label = "chipScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            tokens.accent.copy(alpha = if (tokens.isDark) 0.22f else 0.14f)
        } else {
            tokens.surface.copy(alpha = if (tokens.reducedTransparency) 0.96f else if (tokens.isDark) 0.65f else 0.78f)
        },
        animationSpec = tween(tokens.durationMs(180)),
        label = "chipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            tokens.accent.copy(alpha = 0.55f)
        } else {
            if (tokens.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.9f)
        },
        animationSpec = tween(tokens.durationMs(180)),
        label = "chipBorder"
    )
    val contentColor = if (selected) tokens.accent else tokens.textSecondary

    val baseMod = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .defaultMinSize(minHeight = if (onClick != null) 48.dp else 32.dp)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)

    Surface(
        shape = CircleShape,
        color = bgColor,
        shadowElevation = if (tokens.reducedTransparency) 0.dp else 4.dp,
        border = BorderStroke(1.dp, borderColor),
        modifier = baseMod.then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = tokens.accent),
                    role = Role.Button,
                    onClick = onClick
                )
            } else Modifier
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (statusDotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusDotColor)
                )
            }
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Volumetric Gel Core Primary CTA with:
 * - Bouncy spring press physics
 * - Traveling diagonal Fresnel specular sheen
 * - Offset cyan/amber caustics that intensify on press
 * - Lightweight metaball droplet detach/merge bloom on tap
 */
@Composable
fun TactilePrimaryButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String = "primary_action_button"
) {
    val tokens = LocalDDTokens.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && !tokens.reducedMotion && enabled) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 380f),
        label = "primaryScale"
    )
    val liftY by animateDpAsState(
        targetValue = if (pressed && !tokens.reducedMotion && enabled) 2.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
        label = "primaryLift"
    )

    // Traveling Fresnel sheen
    val sheenTransition = rememberInfiniteTransition(label = "btnSheen")
    val sheenProgress by sheenTransition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheenX"
    )

    // Liquid droplet burst on press
    val dropletBurst = remember { Animatable(0f) }
    LaunchedEffect(pressed) {
        if (pressed && tokens.dropletFxEnabled && !tokens.reducedMotion && enabled) {
            dropletBurst.snapTo(0.05f)
            dropletBurst.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.58f, stiffness = 260f)
            )
        } else if (!pressed && dropletBurst.value > 0f) {
            dropletBurst.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 340f)
            )
        }
    }

    val fgColor = if (enabled) tokens.onAccent else tokens.textMuted
    val coreBrush = if (enabled) {
        Brush.radialGradient(
            colors = listOf(
                tokens.accent.copy(alpha = 0.92f),
                tokens.accent,
                if (tokens.isDark) Color.White.copy(alpha = 0.85f) else Color(0xFF4F596B)
            ),
            radius = 520f
        )
    } else {
        Brush.linearGradient(listOf(tokens.elevatedSurface, tokens.elevatedSurface))
    }

    Box(
        modifier = modifier
            .offset(y = liftY)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                if (enabled && tokens.causticsEnabled && !tokens.reducedTransparency) {
                    val intensity = if (pressed) 1.45f else 1f
                    drawRoundRect(
                        color = tokens.causticCyan.copy(alpha = 0.20f * intensity),
                        topLeft = Offset(-4.dp.toPx(), 6.dp.toPx()),
                        size = Size(size.width * 0.65f, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                    drawRoundRect(
                        color = tokens.causticAmber.copy(alpha = 0.20f * intensity),
                        topLeft = Offset(size.width * 0.35f + 4.dp.toPx(), 6.dp.toPx()),
                        size = Size(size.width * 0.65f, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                }
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .shadow(
                    elevation = if (enabled) 16.dp else 0.dp,
                    shape = CircleShape,
                    ambientColor = tokens.accent.copy(alpha = 0.36f),
                    spotColor = Color.Black.copy(alpha = 0.30f)
                )
                .clip(CircleShape)
                .background(coreBrush)
                .border(
                    width = 1.4.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (enabled) 0.92f else 0.25f),
                            tokens.accent.copy(alpha = 0.35f)
                        )
                    ),
                    shape = CircleShape
                )
                .drawWithContent {
                    drawContent()
                    if (enabled && !tokens.reducedMotion) {
                        val sx = size.width * sheenProgress
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.28f),
                                    Color.Transparent
                                ),
                                start = Offset(sx - 90f, 0f),
                                end = Offset(sx + 60f, size.height)
                            )
                        )
                    }
                    // Inner dome top gloss
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.85f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.14f, 2f),
                        end = Offset(size.width * 0.86f, 2f),
                        strokeWidth = 2.4f
                    )
                }
                .testTag(testTag)
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = ripple(color = fgColor.copy(alpha = 0.25f)),
                    role = Role.Button,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                )
                .padding(horizontal = 24.dp, vertical = 15.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Detached liquid crystal droplets orbiting outwards on tap (metaball-inspired)
        val p = dropletBurst.value
        if (p > 0.01f && tokens.dropletFxEnabled && !tokens.reducedMotion) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val angles = listOf(-0.4f, 0.35f, 2.75f, 3.5f, 1.57f, -1.57f)
                val cx = size.width / 2f
                val cy = size.height / 2f
                angles.forEachIndexed { idx, angle ->
                    val reach = (size.height * 0.42f + 16.dp.toPx()) * p
                    val dx = cos(angle).toFloat() * reach * (if (idx < 4) 2.2f else 0.9f)
                    val dy = sin(angle).toFloat() * reach
                    val r = ((4.dp.toPx() + (idx % 2) * 2.5.dp.toPx()) * (1f - p * 0.45f)).coerceAtLeast(1f)
                    val glowRadius = (r * 2.2f).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.85f * (1f - p * 0.4f)),
                                (if (idx % 2 == 0) tokens.causticCyan else tokens.causticAmber).copy(alpha = 0.45f * (1f - p * 0.4f)),
                                Color.Transparent
                            ),
                            center = Offset(cx + dx, cy + dy),
                            radius = glowRadius
                        ),
                        radius = glowRadius,
                        center = Offset(cx + dx, cy + dy)
                    )
                }
            }
        }
    }
}

@Composable
fun GlassActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val tokens = LocalDDTokens.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !tokens.reducedMotion) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 400f),
        label = "glassBtnScale"
    )
    GlassContainer(
        shape = CircleShape,
        causticStrength = if (pressed) 1.35f else 0.85f,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .defaultMinSize(minHeight = 54.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = tokens.accent),
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.textPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "segment"
) {
    val tokens = LocalDDTokens.current
    GlassContainer(
        shape = CircleShape,
        alphaOverride = 0.72f,
        causticStrength = 0.7f,
        contentPadding = PaddingValues(4.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val count = options.size.coerceAtLeast(1)
            val itemWidth = maxWidth / count
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = if (tokens.reducedMotion) tween(0) else spring(
                    dampingRatio = 0.68f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "segmentIndicator"
            )
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(itemWidth)
                    .height(42.dp)
                    .shadow(6.dp, CircleShape, ambientColor = tokens.accent.copy(alpha = 0.25f))
                    .clip(CircleShape)
                    .background(tokens.accent)
                    .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, label ->
                    val selected = index == selectedIndex
                    val fg by animateColorAsState(
                        targetValue = if (selected) tokens.onAccent else tokens.textSecondary,
                        animationSpec = tween(tokens.durationMs(160)),
                        label = "segText"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 42.dp)
                            .clip(CircleShape)
                            .testTag("${testTagPrefix}_$index")
                            .clickable(
                                role = Role.Tab,
                                onClick = { onSelect(index) }
                            )
                            .padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun FloatingGlassNavCapsule(
    destinations: List<NavDestination>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalDDTokens.current
    val haptic = LocalHapticFeedback.current
    val isCompactDock = tokens.navigationStyle == NavigationStyle.COMPACT_DOCK
    val outerHorizontalPadding = if (isCompactDock) 12.dp else 18.dp
    val capsuleShape = if (isCompactDock) RoundedCornerShape(22.dp) else CircleShape
    val capsuleHeight: Dp = if (isCompactDock) 60.dp else 66.dp
    val selectedIndex = destinations.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)

    val dropletPulse = remember { Animatable(0f) }
    LaunchedEffect(selectedIndex) {
        if (tokens.dropletFxEnabled && !tokens.reducedMotion) {
            dropletPulse.snapTo(1f)
            dropletPulse.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 240f))
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = outerHorizontalPadding, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassContainer(
            shape = capsuleShape,
            elevated = true,
            alphaOverride = 0.78f,
            causticStrength = 1.1f,
            contentPadding = PaddingValues(5.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(capsuleHeight)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                val count = destinations.size.coerceAtLeast(1)
                val slotWidth = maxWidth / count
                val indicatorOffset by animateDpAsState(
                    targetValue = slotWidth * selectedIndex,
                    animationSpec = if (tokens.reducedMotion) tween(0) else spring(
                        dampingRatio = 0.62f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "navPillOffset"
                )
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val swell = 1f + dropletPulse.value * 0.08f
                            scaleX = swell
                            scaleY = 1f - dropletPulse.value * 0.06f
                        }
                        .clip(capsuleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    if (tokens.isDark) tokens.accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.94f),
                                    tokens.accent.copy(alpha = if (tokens.isDark) 0.14f else 0.14f)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            if (tokens.isDark) tokens.accent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.98f),
                            capsuleShape
                        )
                )
                Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    destinations.forEach { dest ->
                        val selected = dest.route == currentRoute
                        val tint by animateColorAsState(
                            targetValue = if (selected) tokens.accent else tokens.textSecondary,
                            animationSpec = tween(tokens.durationMs(180)),
                            label = "navTint"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected && !tokens.reducedMotion) 1.08f else 1f,
                            animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
                            label = "navIconScale"
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(capsuleShape)
                                .testTag("nav_${dest.route}")
                                .clickable(
                                    role = Role.Tab,
                                    onClick = {
                                        if (!selected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onNavigate(dest.route)
                                        }
                                    }
                                )
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                    tint = tint,
                                    modifier = Modifier
                                        .size(21.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                )
                                if (!isCompactDock) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tint,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingGlassNavRail(
    destinations: List<NavDestination>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalDDTokens.current
    val haptic = LocalHapticFeedback.current
    GlassContainer(
        shape = RoundedCornerShape(26.dp),
        elevated = true,
        alphaOverride = 0.78f,
        causticStrength = 1.0f,
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 6.dp),
        modifier = modifier.width(76.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            destinations.forEach { dest ->
                val selected = dest.route == currentRoute
                val bg by animateColorAsState(
                    targetValue = if (selected) tokens.accent.copy(alpha = 0.16f) else Color.Transparent,
                    animationSpec = tween(tokens.durationMs(180)),
                    label = "railBg"
                )
                val tint by animateColorAsState(
                    targetValue = if (selected) tokens.accent else tokens.textSecondary,
                    animationSpec = tween(tokens.durationMs(180)),
                    label = "railTint"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 60.dp, height = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(bg)
                        .then(
                            if (selected) Modifier.border(
                                1.dp,
                                tokens.accent.copy(alpha = 0.4f),
                                RoundedCornerShape(16.dp)
                            ) else Modifier
                        )
                        .testTag("nav_rail_${dest.route}")
                        .clickable(
                            role = Role.Tab,
                            onClick = {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNavigate(dest.route)
                                }
                            }
                        )
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = dest.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
