package com.wscwm

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.min

@Composable
internal fun PreviewCanvasBox(
    previewBitmap: ImageBitmap?,
    previewW: Int,
    previewH: Int,
    cropPlan: CropPlan,
    trimRightPx: Int,
    trimBottomPx: Int,
    hasWatermark: Boolean,
    watermarkPreview: ImageBitmap?,
    watermarkPosition: String,
    watermarkX: Int,
    watermarkY: Int,
    removeWatermarkMargin: Boolean = false,
    addTimestamp: Boolean = false,
    timestampPosition: String = "bottom-center",
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current.density
    Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (previewBitmap != null) {
            Image(
                bitmap = previewBitmap,
                contentDescription = "Live screenshot preview",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "09:41",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Start)
                )
                Text(
                    text = "${previewW}×${previewH} Homescreen",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant)
                        .align(Alignment.CenterHorizontally)
                )
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val topPx = (cropPlan.top.toFloat() / previewH) * size.height
            val leftPx = (cropPlan.left.toFloat() / previewW) * size.width
            val keptW = (cropPlan.width.toFloat() / previewW) * size.width
            val keptH = (cropPlan.height.toFloat() / previewH) * size.height
            val shade = Color(0x88000000)

            if (!cropPlan.bypassCrop) {
                if (topPx > 0f) {
                    drawRect(shade, Offset.Zero, Size(size.width, min(topPx, size.height)))
                }
                if (topPx + keptH < size.height) {
                    drawRect(shade, Offset(0f, topPx + keptH), Size(size.width, size.height - (topPx + keptH)))
                }
                if (leftPx > 0f) {
                    drawRect(shade, Offset(0f, topPx), Size(min(leftPx, size.width), keptH))
                }
                if (leftPx + keptW < size.width) {
                    drawRect(shade, Offset(leftPx + keptW, topPx), Size(size.width - (leftPx + keptW), keptH))
                }
            }

            val borderStrokePx = 2.dp.toPx()
            val halfStroke = borderStrokePx / 2f
            val rOuter = (cornerRadius.toPx() - halfStroke).coerceAtLeast(0f)
            val borderLeft = (leftPx + halfStroke).coerceIn(0f, size.width)
            val borderTop = (topPx + halfStroke).coerceIn(0f, size.height)
            val borderRight = (leftPx + keptW - halfStroke).coerceAtLeast(borderLeft + 1f)
            val borderBottom = (topPx + keptH - halfStroke).coerceAtLeast(borderTop + 1f)
            val noTop = cropPlan.bypassCrop || cropPlan.top == 0
            val noLeft = cropPlan.bypassCrop || cropPlan.left == 0
            val noRight = cropPlan.bypassCrop || trimRightPx == 0
            val noBottom = cropPlan.bypassCrop || trimBottomPx == 0

            val borderPath = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = borderLeft,
                        top = borderTop,
                        right = borderRight,
                        bottom = borderBottom,
                        topLeftCornerRadius = if (noTop && noLeft) CornerRadius(rOuter) else CornerRadius.Zero,
                        topRightCornerRadius = if (noTop && noRight) CornerRadius(rOuter) else CornerRadius.Zero,
                        bottomRightCornerRadius = if (noBottom && noRight) CornerRadius(rOuter) else CornerRadius.Zero,
                        bottomLeftCornerRadius = if (noBottom && noLeft) CornerRadius(rOuter) else CornerRadius.Zero
                    )
                )
            }
            drawPath(
                path = borderPath,
                color = accentColor,
                style = Stroke(width = borderStrokePx)
            )

            val canvasScaleX = keptW / cropPlan.width.toFloat()
            val canvasScaleY = keptH / cropPlan.height.toFloat()
            val wm = watermarkPreview
            if (hasWatermark && wm != null) {
                val placement = ImageProcessor.planWatermark(
                    cropW = cropPlan.width,
                    cropH = cropPlan.height,
                    wmW = wm.width,
                    wmH = wm.height,
                    position = watermarkPosition,
                    customX = watermarkX,
                    customY = watermarkY,
                    removeMargin = removeWatermarkMargin
                )
                drawImage(
                    image = wm,
                    dstOffset = IntOffset(
                        (leftPx + placement.x * canvasScaleX).toInt(),
                        (topPx + placement.y * canvasScaleY).toInt()
                    ),
                    dstSize = IntSize(
                        (placement.width * canvasScaleX).toInt().coerceAtLeast(1),
                        (placement.height * canvasScaleY).toInt().coerceAtLeast(1)
                    )
                )
            }
            if (addTimestamp) {
                val tsScale = min(canvasScaleX, canvasScaleY)
                drawIntoCanvas { canvas ->
                    ImageProcessor.drawTimestamp(
                        canvas = canvas.nativeCanvas,
                        originX = leftPx,
                        originY = topPx,
                        cropW = keptW,
                        cropH = keptH,
                        density = density,
                        position = timestampPosition,
                        removeMargin = removeWatermarkMargin,
                        scaleFactor = tsScale
                    )
                }
            }
        }
    }
}

@Composable
internal fun EnlargedPreviewDialog(
    previewBitmap: ImageBitmap?,
    previewW: Int,
    previewH: Int,
    cropPlan: CropPlan,
    trimRightPx: Int,
    trimBottomPx: Int,
    hasWatermark: Boolean,
    watermarkPreview: ImageBitmap?,
    watermarkPosition: String,
    watermarkX: Int,
    watermarkY: Int,
    removeWatermarkMargin: Boolean = false,
    addTimestamp: Boolean = false,
    timestampPosition: String = "bottom-center",
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val onSurfaceColor = MaterialTheme.colorScheme.onSurface
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            val maxW = maxWidth * 0.80f
            val maxH = (maxHeight * 0.80f).coerceAtMost((maxHeight - 72.dp).coerceAtLeast(160.dp))
            val aspect = (previewW.toFloat() / previewH.toFloat()).coerceIn(0.25f, 3.5f)
            val fitW: Dp
            val fitH: Dp
            if (maxW / aspect <= maxH) {
                fitW = maxW
                fitH = maxW / aspect
            } else {
                fitH = maxH
                fitW = maxH * aspect
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.60f)),
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .size(fitW, fitH)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                ) {
                    PreviewCanvasBox(
                        previewBitmap = previewBitmap,
                        previewW = previewW,
                        previewH = previewH,
                        cropPlan = cropPlan,
                        trimRightPx = trimRightPx,
                        trimBottomPx = trimBottomPx,
                        hasWatermark = hasWatermark,
                        watermarkPreview = watermarkPreview,
                        watermarkPosition = watermarkPosition,
                        watermarkX = watermarkX,
                        watermarkY = watermarkY,
                        removeWatermarkMargin = removeWatermarkMargin,
                        addTimestamp = addTimestamp,
                        timestampPosition = timestampPosition,
                        cornerRadius = 16.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .semantics { contentDescription = "Close enlarged preview" }
                    ) {
                        Canvas(modifier = Modifier.size(14.dp)) {
                            val stroke = 2.dp.toPx()
                            drawLine(
                                color = onSurfaceColor,
                                start = Offset.Zero,
                                end = Offset(size.width, size.height),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = onSurfaceColor,
                                start = Offset(size.width, 0f),
                                end = Offset(0f, size.height),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun InfoDialog(
    appVersionName: String,
    section: String,
    onToggleSection: () -> Unit,
    onDismiss: () -> Unit
) {
    GlassDialog(onDismiss = onDismiss) {
        Text(
            text = if (section == "info") "Screenshot CWM" else "Instructions for Use",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        if (section == "info") {
            val context = LocalContext.current
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${appVersionName} • weaked",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Screenshot Crop, Watermark.",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Open-source, 100% offline and no unnecessary permissions. Automatically detects and trims fullscreen & long screenshots, applies an optional PNG watermark or timestamp, and copies the image to your clipboard.",
                    style = MaterialTheme.typography.bodyMedium
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                Text(
                    text = "Get releases on GitHub or track via Obtainium",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/ur-weaked/wSCWM/releases")
                                )
                            )
                        },
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("GitHub Releases", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%257B%2522id%2522%253A%2522com.wscwm%2522%252C%2522url%2522%253A%2522https%253A%252F%252Fgithub.com%252Fur-weaked%252FwSCWM%2522%252C%2522author%2522%253A%2522ur-weaked%2522%252C%2522name%2522%253A%2522Screenshot%2520CWM%2522%257D")
                                )
                            )
                        },
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Add to Obtainium", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("1. Allow permissions", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Grant Notifications and Storage permissions so the app can run and save screenshots.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("2. Select screenshot & folder", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Pick a fullscreen screenshot for the top preview and connect your Screenshots folder.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("3. Set crop settings", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Set how much you want to trim from each side for Portrait and Landscape, then tap Save.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("4. Add a watermark", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("You may add a .PNG watermark or enable Add Timestamp, choose its position, and tap Save.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("Tap Start Auto-Edit at the bottom when you're ready.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text("Tip: Set App Battery Usage to Unrestricted in Android Settings so Auto-Edit stays active.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Close")
            }
            Button(
                onClick = onToggleSection,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (section == "info") "Instructions" else "Back")
            }
        }
    }
}

@Composable
internal fun ClearWatermarkDialog(
    watermarkName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    GlassDialog(onDismiss = onDismiss) {
        Text(
            text = "Clear Watermark?",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Remove ${watermarkName}? Screenshots will still crop and save without an overlay until you pick a new PNG.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear")
            }
        }
    }
}
