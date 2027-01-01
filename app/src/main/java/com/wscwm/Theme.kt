package com.wscwm

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

internal val AppGreen = Color(0xFF348658)

internal val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

internal val AppTypography = Typography()

@Composable
internal fun appUnsavedColor(): Color =
    if (isSystemInDarkTheme()) Color(0xFFFBBF24) else Color(0xFFB45309)

internal val AppDarkColorScheme = darkColorScheme(
    primary = AppGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF205437),
    onPrimaryContainer = Color(0xFFD5F5E3),
    secondary = Color(0xFF4BA372),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF255F3E),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF53B07B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF1D4D32),
    onTertiaryContainer = Color(0xFFD5F5E3),
    background = Color(0xFF0B110E),
    onBackground = Color(0xFFE9F2EC),
    surface = Color(0xFF101914),
    onSurface = Color(0xFFE9F2EC),
    surfaceVariant = Color(0xFF17261E),
    onSurfaceVariant = Color(0xFFB9CCC0),
    surfaceContainerLowest = Color(0xFF080D0A),
    surfaceContainerLow = Color(0xFF121C16),
    surfaceContainer = Color(0xFF16231C),
    surfaceContainerHigh = Color(0xFF1D2E24),
    surfaceContainerHighest = Color(0xFF24382C),
    outline = Color(0xFF3E7054),
    outlineVariant = Color(0xFF2A503B),
    error = Color(0xFFF28B82),
    onError = Color(0xFF4E0E0B),
    errorContainer = Color(0xFF5C1D1A),
    onErrorContainer = Color(0xFFFCE2E0)
)

internal val AppLightColorScheme = lightColorScheme(
    primary = AppGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EFE0),
    onPrimaryContainer = Color(0xFF0E3822),
    secondary = Color(0xFF276B45),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE9D8),
    onSecondaryContainer = Color(0xFF0E3822),
    tertiary = Color(0xFF348658),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD5EFE0),
    onTertiaryContainer = Color(0xFF0E3822),
    background = Color(0xFFF3F8F5),
    onBackground = Color(0xFF102017),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF102017),
    surfaceVariant = Color(0xFFE4EFE8),
    onSurfaceVariant = Color(0xFF3B5646),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEDF5F0),
    surfaceContainer = Color(0xFFE5F0E9),
    surfaceContainerHigh = Color(0xFFDCEAE2),
    surfaceContainerHighest = Color(0xFFD2E3D9),
    outline = Color(0xFF5D8E72),
    outlineVariant = Color(0xFFA0C5AF),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

internal fun appExpandTransition(durationMillis: Int = 180): EnterTransition =
    fadeIn(tween(durationMillis = durationMillis.coerceAtMost(140))) +
        expandVertically(
            animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing)
        )

internal fun appCollapseTransition(durationMillis: Int = 150): ExitTransition =
    fadeOut(tween(durationMillis = durationMillis.coerceAtMost(100))) +
        shrinkVertically(
            animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing)
        )

@Composable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.2.dp, borderColor),
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    )
}

@Composable
internal fun CollapsibleGlassCard(
    title: String,
    summary: String,
    expanded: Boolean,
    unsaved: Boolean = false,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val unsavedColor = appUnsavedColor()
    val showCollapsedUnsaved = !expanded && unsaved
    val targetBorderColor = if (showCollapsedUnsaved) {
        unsavedColor.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
    }
    val cardBorderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = tween(durationMillis = 220),
        label = "cardBorder"
    )
    val summaryColor by animateColorAsState(
        targetValue = if (showCollapsedUnsaved) unsavedColor else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 200),
        label = "summaryColor"
    )
    GlassCard(borderColor = cardBorderColor) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                AnimatedVisibility(
                    visible = !expanded,
                    enter = fadeIn(tween(durationMillis = 140)),
                    exit = ExitTransition.None
                ) {
                    Text(
                        text = if (showCollapsedUnsaved) "Unsaved · ${summary}" else summary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (showCollapsedUnsaved) FontWeight.Medium else FontWeight.Normal,
                        color = summaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            ExpandChevron(expanded = expanded)
        }

        AnimatedVisibility(
            visible = expanded,
            enter = appExpandTransition(durationMillis = 190),
            exit = appCollapseTransition(durationMillis = 150)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
internal fun ExpandChevron(expanded: Boolean) {
    val chevronColor = MaterialTheme.colorScheme.onSurfaceVariant
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing),
        label = "chevronRotation"
    )
    Canvas(
        modifier = Modifier
            .size(20.dp)
            .graphicsLayer { rotationZ = rotation }
    ) {
        val leftX = size.width * 0.22f
        val midX = size.width * 0.5f
        val rightX = size.width * 0.78f
        val topY = size.height * 0.34f
        val bottomY = size.height * 0.66f
        val path = Path().apply {
            moveTo(leftX, topY)
            lineTo(midX, bottomY)
            lineTo(rightX, topY)
        }
        drawPath(
            path = path,
            color = chevronColor,
            style = Stroke(
                width = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
internal fun CircularToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (checked) AppGreen else MaterialTheme.colorScheme.outline,
        animationSpec = tween(durationMillis = 180),
        label = "toggleBorder"
    )
    val fillColor by animateColorAsState(
        targetValue = if (checked) AppGreen else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "toggleFill"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .clickable(enabled = enabled, role = Role.Checkbox) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(fillColor)
                .border(1.8.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = checked,
                enter = scaleIn(initialScale = 0.55f, animationSpec = tween(160)) + fadeIn(tween(140)),
                exit = scaleOut(targetScale = 0.55f, animationSpec = tween(120)) + fadeOut(tween(100))
            ) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.14f, size.height * 0.52f)
                        lineTo(size.width * 0.40f, size.height * 0.78f)
                        lineTo(size.width * 0.86f, size.height * 0.24f)
                    }
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }
    }
}

@Composable
internal fun GlassDialog(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}
