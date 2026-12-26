package com.wscwm

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.util.function.Consumer
import kotlin.math.max
import kotlin.math.roundToInt

private fun loadWatermarkThumbnail(file: File, maxPx: Int): ImageBitmap? {
    if (!file.exists()) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val maxDim = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxDim / (sample * 2) >= maxPx) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

class QuickWatermarkActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val blurRadiusPx = (24f * resources.displayMetrics.density).roundToInt()
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val attrs = window.attributes
            attrs.blurBehindRadius = blurRadiusPx
            attrs.dimAmount = 0.25f
            window.attributes = attrs
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val attrs = window.attributes
            attrs.dimAmount = 0.50f
            window.attributes = attrs
        }

        setContent {
            val context = LocalContext.current
            val darkTheme = isSystemInDarkTheme()
            var blurEnabled by remember {
                mutableStateOf(
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        windowManager.isCrossWindowBlurEnabled
                )
            }
            DisposableEffect(this) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val listener = Consumer<Boolean> { enabled ->
                        blurEnabled = enabled
                        val attrs = window.attributes
                        attrs.dimAmount = if (enabled) 0.25f else 0.50f
                        window.attributes = attrs
                    }
                    windowManager.addCrossWindowBlurEnabledListener(listener)
                    onDispose { windowManager.removeCrossWindowBlurEnabledListener(listener) }
                } else {
                    onDispose {}
                }
            }
            val colorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkTheme) darkColorScheme() else lightColorScheme()
            }
            MaterialTheme(colorScheme = colorScheme) {
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.onSurface
                ) {
                    QuickWatermarkPopup(
                        blurEnabled = blurEnabled,
                        onOpenApp = { expandSection ->
                            val openIntent = Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                if (expandSection != null) {
                                    putExtra(MainActivity.EXTRA_EXPAND_SECTION, expandSection)
                                }
                            }
                            startActivity(openIntent)
                            finish()
                        },
                        onClose = { finish() }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickWatermarkPopup(
    blurEnabled: Boolean,
    onOpenApp: (String?) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_settings", Context.MODE_PRIVATE) }
    val imagePreview = remember { loadWatermarkThumbnail(File(context.filesDir, "watermark.png"), maxPx = 256) }
    var textWm by remember { mutableStateOf(prefs.readTextWatermark()) }
    val hasImage = remember { imagePreview != null }
    val hasText = textWm.hasText

    var wmMode by remember { mutableStateOf(prefs.readWatermarkMode(hasImageFile = hasImage)) }
    var addTimestamp by remember { mutableStateOf(prefs.getBoolean("add_timestamp", false)) }
    val effectiveTimestamp = if (wmMode == "text" && hasText) textWm.appendTimestamp else addTimestamp
    var missingHint by remember { mutableStateOf<String?>(null) }

    val modes = listOf(
        Triple("none", "None", true),
        Triple("image", "Image", hasImage),
        Triple("text", "Text", hasText)
    )
    val selectedIndex = modes.indexOfFirst { it.first == wmMode }.coerceAtLeast(0)

    BackHandler(onBack = onClose)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            )
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                alpha = if (blurEnabled) 0.88f else 1f
            ),
            tonalElevation = 6.dp,
            modifier = Modifier
                .widthIn(max = 260.dp)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_stat_cwm),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Watermark",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f))
                            .padding(4.dp)
                    ) {
                        val segmentWidth = maxWidth / modes.size
                        val indicatorOffset by animateDpAsState(
                            targetValue = segmentWidth * selectedIndex,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "watermarkPillOffset"
                        )

                        Box(
                            modifier = Modifier
                                .offset(x = indicatorOffset)
                                .width(segmentWidth)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                        )

                        Row(modifier = Modifier.fillMaxSize()) {
                            modes.forEach { (value, label, configured) ->
                                val isSelected = wmMode == value
                                val textColor by animateColorAsState(
                                    targetValue = if (isSelected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    label = "watermarkPillColor"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(18.dp))
                                        .alpha(if (configured) 1f else 0.50f)
                                        .clickable(role = Role.RadioButton) {
                                            if (!configured) {
                                                missingHint = label
                                            } else {
                                                missingHint = null
                                                wmMode = value
                                                prefs.edit().putString("wm_mode", value).apply()
                                                ImageProcessor.requestQuickTileUpdate(context)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = textColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    val previewSlotState = when {
                        missingHint != null -> "missing_${missingHint!!.lowercase()}"
                        wmMode == "image" && imagePreview != null -> "image"
                        wmMode == "text" && hasText -> "text"
                        else -> "none"
                    }
                    val slotShape = RoundedCornerShape(14.dp)
                    val slotBg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(slotShape)
                            .background(slotBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Crossfade(
                            targetState = previewSlotState,
                            label = "watermarkPreviewSlot"
                        ) { state ->
                            when (state) {
                                "image" -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { onOpenApp("watermark") }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val bmp = imagePreview
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = "Saved image watermark",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxHeight()
                                            )
                                        }
                                    }
                                }
                                "text" -> {
                                    val colorInt = remember(textWm.colorHex) {
                                        ImageProcessor.parseTextColorInt(textWm.colorHex)
                                    }
                                    val isDarkText = remember(colorInt) {
                                        ImageProcessor.isDarkColorInt(colorInt)
                                    }
                                    val previewShadow = if (textWm.shadow) {
                                        Shadow(
                                            color = if (isDarkText) Color.White.copy(alpha = 0.75f) else Color.Black.copy(alpha = 0.8f),
                                            offset = Offset(1f, 1.5f),
                                            blurRadius = 3f
                                        )
                                    } else {
                                        null
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { onOpenApp("watermark") },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(modifier = Modifier.fillMaxSize()) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .background(Color.White)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .background(Color.Black)
                                            )
                                        }
                                        Text(
                                            text = ImageProcessor.sanitizeWatermarkText(textWm.text).trim(),
                                            style = TextStyle(
                                                color = Color(colorInt).copy(alpha = textWm.opacity.coerceIn(0.35f, 1f)),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                shadow = previewShadow
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        )
                                    }
                                }
                                "missing_image", "missing_text" -> {
                                    val target = if (state == "missing_image") "Image" else "Text"
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { onOpenApp("watermark") }
                                            .padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${target} not set · Tap to set up",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                else -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "No watermark",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Switch) {
                            if (wmMode == "text" && hasText) {
                                val updated = textWm.copy(appendTimestamp = !textWm.appendTimestamp)
                                textWm = updated
                                prefs.writeTextWatermark(updated)
                            } else {
                                val next = !addTimestamp
                                addTimestamp = next
                                prefs.edit().putBoolean("add_timestamp", next).apply()
                            }
                            ImageProcessor.requestQuickTileUpdate(context)
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Timestamp",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = effectiveTimestamp,
                        onCheckedChange = null,
                        modifier = Modifier.scale(0.82f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { onOpenApp(null) }) {
                        Text("Open app")
                    }
                    TextButton(onClick = onClose) {
                        Text(
                            text = "Close",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
