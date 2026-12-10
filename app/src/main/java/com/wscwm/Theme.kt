package com.wscwm

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

internal val AppGreen = Color(0xFF348658)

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
    onSurfaceVariant = Color(0xFFB3C7BA),
    outline = Color(0xFF3B6E52),
    outlineVariant = Color(0xFF2D5940)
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
    onSurfaceVariant = Color(0xFF3E5949),
    outline = Color(0xFF5D8E72),
    outlineVariant = Color(0xFF92BCA3)
)

@Composable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        content = {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    )
}

@Composable
internal fun CollapsibleGlassCard(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                if (!expanded) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            val chevronColor = MaterialTheme.colorScheme.onSurfaceVariant
            Canvas(modifier = Modifier.size(20.dp)) {
                val leftX = size.width * 0.22f
                val midX = size.width * 0.5f
                val rightX = size.width * 0.78f
                val topY = size.height * 0.34f
                val bottomY = size.height * 0.66f
                val path = Path().apply {
                    if (expanded) {
                        moveTo(leftX, bottomY)
                        lineTo(midX, topY)
                        lineTo(rightX, bottomY)
                    } else {
                        moveTo(leftX, topY)
                        lineTo(midX, bottomY)
                        lineTo(rightX, topY)
                    }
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

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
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
internal fun GlassDialog(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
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
