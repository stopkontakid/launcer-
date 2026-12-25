package com.example.core.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.NavigationStyle
import com.example.ui.theme.LocalDDTokens

/**
 * Selective Liquid Glass container with adaptive transparency, subtle top specular sheen,
 * thin luminous hairline border, and automatic opaque fallback when reducedTransparency
 * is enabled or native blur is unavailable.
 */
@Composable
fun GlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    alphaOverride: Float? = null,
    elevated: Boolean = false,
    accentRim: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalDDTokens.current
    val useOpaque = tokens.reducedTransparency || !tokens.supportsNativeBlur
    val baseSurface = if (elevated) tokens.elevatedSurface else tokens.surface
    val alpha = when {
        tokens.reducedTransparency -> 0.98f
        useOpaque -> 0.94f
        else -> (alphaOverride ?: tokens.glassTransparency).coerceIn(0.45f, 0.96f)
    }

    val topBorderColor = when {
        accentRim -> tokens.accent.copy(alpha = 0.55f)
        tokens.isDark -> Color.White.copy(alpha = if (useOpaque) 0.10f else 0.18f)
        else -> Color.White.copy(alpha = 0.72f)
    }
    val bottomBorderColor = when {
        accentRim -> tokens.accent.copy(alpha = 0.18f)
        tokens.isDark -> Color.White.copy(alpha = 0.04f)
        else -> Color.Black.copy(alpha = 0.08f)
    }
    val borderBrush = Brush.verticalGradient(listOf(topBorderColor, bottomBorderColor))

    val innerSheenBrush = if (tokens.isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (useOpaque) 0.03f else 0.075f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.08f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.55f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.03f)
            )
        )
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (elevated) 16.dp else 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f)
            )
            .clip(shape)
            .background(baseSurface.copy(alpha = alpha))
            .background(innerSheenBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .drawWithContent {
                drawContent()
                // Subtle top edge refraction line
                if (!tokens.reducedTransparency) {
                    drawLine(
                        color = if (tokens.isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.85f),
                        start = Offset(size.width * 0.12f, 1f),
                        end = Offset(size.width * 0.88f, 1f),
                        strokeWidth = 1.2f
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
        targetValue = if (pressed && !tokens.reducedMotion) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chipScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            tokens.accent.copy(alpha = if (tokens.isDark) 0.18f else 0.16f)
        } else {
            tokens.surface.copy(alpha = if (tokens.reducedTransparency) 0.96f else 0.72f)
        },
        animationSpec = tween(tokens.durationMs(180)),
        label = "chipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) tokens.accent.copy(alpha = 0.65f) else tokens.divider,
        animationSpec = tween(tokens.durationMs(180)),
        label = "chipBorder"
    )
    val contentColor = if (selected) tokens.accent else tokens.textSecondary

    val baseMod = modifier
        .scale(scale)
        .defaultMinSize(minHeight = if (onClick != null) 48.dp else 30.dp)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)

    Surface(
        shape = CircleShape,
        color = bgColor,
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
        targetValue = if (pressed && !tokens.reducedMotion && enabled) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "primaryBtnScale"
    )
    val bgColor = if (enabled) tokens.accent else tokens.elevatedSurface
    val fgColor = if (enabled) tokens.onAccent else tokens.textMuted

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        shadowElevation = if (enabled) 10.dp else 0.dp,
        modifier = modifier
            .scale(scale)
            .defaultMinSize(minHeight = 54.dp)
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
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !tokens.reducedMotion) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "glassBtnScale"
    )
    GlassContainer(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .scale(scale)
            .defaultMinSize(minHeight = 54.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = tokens.accent),
                role = Role.Button,
                onClick = onClick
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
        shape = RoundedCornerShape(14.dp),
        alphaOverride = 0.72f,
        contentPadding = PaddingValues(4.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val count = options.size.coerceAtLeast(1)
            val itemWidth = maxWidth / count
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = if (tokens.reducedMotion) tween(0) else spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "segmentIndicator"
            )
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(itemWidth)
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tokens.accent)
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
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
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
    val outerHorizontalPadding = if (isCompactDock) 12.dp else 20.dp
    val capsuleShape = if (isCompactDock) RoundedCornerShape(20.dp) else CircleShape
    val capsuleHeight: Dp = if (isCompactDock) 58.dp else 64.dp
    val selectedIndex = destinations.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)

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
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "navPillOffset"
                )
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .fillMaxHeight()
                        .clip(capsuleShape)
                        .background(tokens.accent.copy(alpha = if (tokens.isDark) 0.16f else 0.14f))
                        .border(
                            1.dp,
                            tokens.accent.copy(alpha = 0.38f),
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
                                    modifier = Modifier.size(21.dp)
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
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        alphaOverride = 0.78f,
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 6.dp),
        modifier = modifier.width(74.dp)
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
