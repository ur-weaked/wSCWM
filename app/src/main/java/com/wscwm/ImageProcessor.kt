package com.wscwm

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.service.quicksettings.TileService
import android.util.DisplayMetrics
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class TrimInsets(
    val top: Int = 0,
    val left: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0
) {
    val hasAny: Boolean
        get() = top > 0 || left > 0 || right > 0 || bottom > 0
}

data class CropPlan(
    val bypassCrop: Boolean,
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int
)

data class WatermarkPlacement(
    val x: Float,
    val y: Float,
    val width: Int,
    val height: Int
)

data class TextWatermarkConfig(
    val text: String = "",
    val colorHex: String = "#FFFFFF",
    val shadow: Boolean = true,
    val outline: Boolean = false,
    val sizeDp: Int = 14,
    val opacity: Float = 0.85f,
    val layout: String = "single",
    val rotationDeg: Int = -30,
    val spacingDp: Int = 72,
    val appendTimestamp: Boolean = false
) {
    val hasText: Boolean
        get() = text.trim().isNotEmpty()
}

data class ProcessOutcome(
    val success: Boolean,
    val cropBypassed: Boolean = false,
    val outputWidth: Int = 0,
    val outputHeight: Int = 0,
    val outputSize: Long = 0L,
    val skippedWrite: Boolean = false
)

private class CountingOutputStream(private val target: OutputStream) : OutputStream() {
    var bytesWritten: Long = 0L
        private set

    override fun write(b: Int) {
        target.write(b)
        bytesWritten++
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        target.write(b, off, len)
        bytesWritten += len
    }

    override fun flush() {
        target.flush()
    }

    override fun close() {
        target.close()
    }
}

fun SharedPreferences.readTrim(prefix: String): TrimInsets = TrimInsets(
    top = getInt("${prefix}_trim_top", 0).coerceAtLeast(0),
    left = getInt("${prefix}_trim_left", 0).coerceAtLeast(0),
    right = getInt("${prefix}_trim_right", 0).coerceAtLeast(0),
    bottom = getInt("${prefix}_trim_bottom", 0).coerceAtLeast(0)
)

fun SharedPreferences.writeTrim(prefix: String, trim: TrimInsets) {
    edit()
        .putInt("${prefix}_trim_top", trim.top)
        .putInt("${prefix}_trim_left", trim.left)
        .putInt("${prefix}_trim_right", trim.right)
        .putInt("${prefix}_trim_bottom", trim.bottom)
        .apply()
}

fun SharedPreferences.readWatermarkMode(hasImageFile: Boolean): String {
    val raw = getString("wm_mode", null)
    return when (raw) {
        "none", "image", "text" -> raw
        else -> if (hasImageFile) "image" else "none"
    }
}

data class WatermarkPositionConfig(
    val position: String = "bottom-right",
    val x: Int = 24,
    val y: Int = 24
)

fun SharedPreferences.readWatermarkPositionConfig(mode: String): WatermarkPositionConfig {
    val prefix = if (mode == "text") "wm_text" else "wm_image"
    val legacyPos = getString("wm_position", "bottom-right") ?: "bottom-right"
    val legacyX = getInt("wm_x", 24).coerceAtLeast(0)
    val legacyY = getInt("wm_y", 24).coerceAtLeast(0)
    return WatermarkPositionConfig(
        position = getString("${prefix}_position", legacyPos) ?: legacyPos,
        x = getInt("${prefix}_x", legacyX).coerceAtLeast(0),
        y = getInt("${prefix}_y", legacyY).coerceAtLeast(0)
    )
}

fun SharedPreferences.Editor.putWatermarkPositionConfig(
    mode: String,
    config: WatermarkPositionConfig
): SharedPreferences.Editor {
    val prefix = if (mode == "text") "wm_text" else "wm_image"
    return putString("${prefix}_position", config.position)
        .putInt("${prefix}_x", config.x.coerceAtLeast(0))
        .putInt("${prefix}_y", config.y.coerceAtLeast(0))
}

fun SharedPreferences.readWatermarkMargin(): Int {
    if (contains("wm_margin")) {
        return getInt("wm_margin", 24).coerceAtLeast(0)
    }
    return if (getBoolean("remove_wm_margin", false)) 0 else 24
}

fun SharedPreferences.readTextWatermark(): TextWatermarkConfig = TextWatermarkConfig(
    text = ImageProcessor.sanitizeWatermarkText(getString("text_wm_text", "") ?: ""),
    colorHex = getString("text_wm_color", "#FFFFFF") ?: "#FFFFFF",
    shadow = getBoolean("text_wm_shadow", true),
    outline = getBoolean("text_wm_outline", false),
    sizeDp = getInt("text_wm_size", 14).coerceIn(10, 40),
    opacity = getFloat("text_wm_opacity", 0.85f).coerceIn(0.15f, 1.0f),
    layout = if (getString("text_wm_layout", "single") == "repeating") "repeating" else "single",
    rotationDeg = getInt("text_wm_rotation", -30).coerceIn(-45, 45),
    spacingDp = getInt("text_wm_spacing", 72).coerceIn(32, 160),
    appendTimestamp = if (contains("text_wm_append_timestamp")) {
        getBoolean("text_wm_append_timestamp", false)
    } else {
        getBoolean("add_timestamp", false)
    }
)

fun SharedPreferences.writeTextWatermark(config: TextWatermarkConfig) {
    val clean = ImageProcessor.sanitizeWatermarkText(config.text).trim()
    edit()
        .putString("text_wm_text", clean)
        .putString("text_wm_color", config.colorHex)
        .putBoolean("text_wm_shadow", config.shadow)
        .putBoolean("text_wm_outline", config.outline)
        .putInt("text_wm_size", config.sizeDp.coerceIn(10, 40))
        .putFloat("text_wm_opacity", config.opacity.coerceIn(0.15f, 1.0f))
        .putString("text_wm_layout", if (config.layout == "repeating") "repeating" else "single")
        .putInt("text_wm_rotation", config.rotationDeg.coerceIn(-45, 45))
        .putInt("text_wm_spacing", config.spacingDp.coerceIn(32, 160))
        .putBoolean("text_wm_append_timestamp", config.appendTimestamp)
        .apply()
}

fun SharedPreferences.readNotifTapAction(): String =
    if (getString("notif_tap_action", "app") == "popup") "popup" else "app"

fun SharedPreferences.readNotifActions(): Set<String> {
    if (!contains("notif_actions")) {
        return ImageProcessor.DEFAULT_NOTIF_ACTIONS.toSet()
    }
    val raw = getStringSet("notif_actions", emptySet())?.toMutableSet() ?: mutableSetOf()
    val hasLegacyMode = contains("notif_wm_action_mode")
    if (hasLegacyMode) {
        if (
            raw.contains(ImageProcessor.NOTIF_ACTION_WATERMARK) &&
            !raw.contains(ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP) &&
            getString("notif_wm_action_mode", null) == "popup"
        ) {
            raw.remove(ImageProcessor.NOTIF_ACTION_WATERMARK)
            raw.add(ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP)
        }
        edit()
            .putStringSet("notif_actions", raw.toSet())
            .remove("notif_wm_action_mode")
            .apply()
    }
    val filtered = ImageProcessor.ALL_NOTIF_ACTIONS.filter { raw.contains(it) }.toMutableList()
    if (
        filtered.contains(ImageProcessor.NOTIF_ACTION_WATERMARK) &&
        filtered.contains(ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP)
    ) {
        filtered.remove(ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP)
    }
    return filtered.take(ImageProcessor.NOTIF_MAX_ACTIONS).toSet()
}

fun SharedPreferences.readEffectiveNotifActions(): Set<String> {
    val saved = readNotifActions()
    return if (readNotifTapAction() == "popup") {
        saved - ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP
    } else {
        saved
    }
}

object ImageProcessor {

    const val TEXT_WATERMARK_MAX_LENGTH = 12
    const val NOTIF_ACTION_POWER = "power"
    const val NOTIF_ACTION_WATERMARK = "watermark"
    const val NOTIF_ACTION_WATERMARK_POPUP = "watermark_popup"
    const val NOTIF_ACTION_TIMESTAMP = "timestamp"
    const val NOTIF_ACTION_EXIT = "exit"
    const val NOTIF_MAX_ACTIONS = 3

    val DEFAULT_NOTIF_ACTIONS = listOf(
        NOTIF_ACTION_POWER,
        NOTIF_ACTION_WATERMARK,
        NOTIF_ACTION_EXIT
    )

    val ALL_NOTIF_ACTIONS = listOf(
        NOTIF_ACTION_POWER,
        NOTIF_ACTION_WATERMARK,
        NOTIF_ACTION_WATERMARK_POPUP,
        NOTIF_ACTION_TIMESTAMP,
        NOTIF_ACTION_EXIT
    )

    val TEXT_WATERMARK_COLORS = listOf(
        "White" to "#FFFFFF",
        "Black" to "#111827",
        "Gray" to "#94A3B8",
        "Emerald" to "#348658",
        "Red" to "#EF4444",
        "Blue" to "#3B82F6",
        "Baby Pink" to "#F48FB1"
    )

    fun sanitizeWatermarkText(raw: String): String =
        raw.replace("\r\n", " ").replace("\n", " ").replace("\r", " ").take(TEXT_WATERMARK_MAX_LENGTH)

    fun availableWatermarkModes(hasImage: Boolean, hasText: Boolean): List<String> =
        buildList {
            add("none")
            if (hasImage) add("image")
            if (hasText) add("text")
        }

    fun nextWatermarkMode(currentMode: String, hasImage: Boolean, hasText: Boolean): String {
        val modes = availableWatermarkModes(hasImage, hasText)
        if (modes.size <= 1) return "none"
        val idx = modes.indexOf(currentMode)
        return modes[(idx + 1) % modes.size]
    }

    fun resolveActiveWatermarkLabel(activeMode: String, hasImage: Boolean, hasText: Boolean): String =
        when (activeMode) {
            "image" -> if (hasImage) "Image" else "None"
            "text" -> if (hasText) "Text" else "None"
            else -> "None"
        }

    fun formatWatermarkStateLabel(
        activeMode: String,
        hasImage: Boolean,
        hasText: Boolean,
        addTimestamp: Boolean,
        hasAnyTrim: Boolean
    ): String {
        val label = resolveActiveWatermarkLabel(activeMode, hasImage, hasText)
        return when {
            label == "Image" && addTimestamp -> "Image + Timestamp"
            label == "Image" -> "Image"
            label == "Text" && addTimestamp -> "Text + Timestamp"
            label == "Text" -> "Text"
            addTimestamp -> "Timestamp only"
            hasAnyTrim -> "Crop only"
            else -> "None"
        }
    }

    fun formatQuickTileLabel(
        activeMode: String,
        hasImage: Boolean,
        hasText: Boolean,
        addTimestamp: Boolean,
        hasAnyTrim: Boolean = true
    ): String {
        val label = resolveActiveWatermarkLabel(activeMode, hasImage, hasText)
        return when {
            label == "Image" && addTimestamp -> "Image + TS"
            label == "Image" -> "Image"
            label == "Text" && addTimestamp -> "Text + TS"
            label == "Text" -> "Text"
            addTimestamp -> "Timestamp"
            hasAnyTrim -> "Crop only"
            else -> "Copy only"
        }
    }

    fun requestQuickTileUpdate(context: Context) {
        try {
            TileService.requestListeningState(
                context.applicationContext,
                ComponentName(context.applicationContext, ScreenshotTileService::class.java)
            )
        } catch (_: Exception) {
        }
    }

    fun buildTextWatermarkLabel(
        text: String,
        addTimestamp: Boolean,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val clean = sanitizeWatermarkText(text).trim()
        if (!addTimestamp) return clean
        val ts = formatTimestampText(timestampMs)
        return if (clean.isNotEmpty()) "${clean} • ${ts}" else ts
    }

    fun parseTextColorInt(colorHex: String): Int {
        return try {
            android.graphics.Color.parseColor(colorHex)
        } catch (_: Exception) {
            android.graphics.Color.WHITE
        }
    }

    fun isDarkColorInt(colorInt: Int): Boolean {
        val lum = (
            0.299f * android.graphics.Color.red(colorInt) +
            0.587f * android.graphics.Color.green(colorInt) +
            0.114f * android.graphics.Color.blue(colorInt)
        ) / 255f
        return lum < 0.25f
    }

    private fun resolveOutlineColorInt(colorInt: Int): Int =
        if (isDarkColorInt(colorInt)) {
            android.graphics.Color.argb(230, 255, 255, 255)
        } else {
            android.graphics.Color.argb(230, 0, 0, 0)
        }

    private fun resolveShadowColorInt(colorInt: Int, shadowAlpha: Int): Int =
        if (isDarkColorInt(colorInt)) {
            android.graphics.Color.argb(shadowAlpha, 255, 255, 255)
        } else {
            android.graphics.Color.argb(shadowAlpha, 0, 0, 0)
        }

    fun getDeviceScreenSize(context: Context): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && context is Activity) {
            val bounds = context.windowManager.currentWindowMetrics.bounds
            return bounds.width().coerceAtLeast(1) to bounds.height().coerceAtLeast(1)
        }
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        if (display != null) {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            display.getRealMetrics(metrics)
            if (metrics.widthPixels > 0 && metrics.heightPixels > 0) {
                return metrics.widthPixels to metrics.heightPixels
            }
        }
        val res = context.resources.displayMetrics
        return res.widthPixels.coerceAtLeast(1) to res.heightPixels.coerceAtLeast(1)
    }

    fun shouldSwapLandscapeSides(context: Context): Boolean {
        return try {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val rotation = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
            rotation == Surface.ROTATION_270
        } catch (_: Exception) {
            false
        }
    }

    fun planCrop(
        srcW: Int,
        srcH: Int,
        refW: Int,
        refH: Int,
        portrait: TrimInsets,
        landscape: TrimInsets
    ): CropPlan {
        val isLandscape = srcW > srcH
        val refMin = min(refW.coerceAtLeast(1), refH.coerceAtLeast(1))
        val refMax = max(refW.coerceAtLeast(1), refH.coerceAtLeast(1))
        val expectedW = if (isLandscape) refMax else refMin
        val expectedH = if (isLandscape) refMin else refMax

        if (srcW < expectedW || srcH < expectedH) {
            return CropPlan(
                bypassCrop = true,
                left = 0,
                top = 0,
                width = srcW.coerceAtLeast(1),
                height = srcH.coerceAtLeast(1)
            )
        }

        val trim = if (isLandscape) landscape else portrait
        val left = trim.left.coerceIn(0, (srcW - 1).coerceAtLeast(0))
        val top = trim.top.coerceIn(0, (srcH - 1).coerceAtLeast(0))
        val width = (srcW - left - trim.right.coerceAtLeast(0)).coerceIn(1, (srcW - left).coerceAtLeast(1))
        val height = (srcH - top - trim.bottom.coerceAtLeast(0)).coerceIn(1, (srcH - top).coerceAtLeast(1))
        return CropPlan(bypassCrop = false, left = left, top = top, width = width, height = height)
    }

    fun planPositionBox(
        cropW: Int,
        cropH: Int,
        boxW: Int,
        boxH: Int,
        position: String,
        customX: Int,
        customY: Int,
        margin: Float
    ): Pair<Float, Float> {
        val maxX = (cropW - boxW).toFloat().coerceAtLeast(0f)
        val maxY = (cropH - boxH).toFloat().coerceAtLeast(0f)
        return when (position) {
            "top-left" -> min(margin, maxX) to min(margin, maxY)
            "top-right" -> (cropW - boxW - margin).coerceAtLeast(0f) to min(margin, maxY)
            "center" -> ((cropW - boxW) / 2f).coerceAtLeast(0f) to ((cropH - boxH) / 2f).coerceAtLeast(0f)
            "bottom-left" -> min(margin, maxX) to (cropH - boxH - margin).coerceAtLeast(0f)
            "custom" -> customX.coerceAtLeast(0).toFloat().coerceIn(0f, maxX) to customY.coerceAtLeast(0).toFloat().coerceIn(0f, maxY)
            else -> (cropW - boxW - margin).coerceAtLeast(0f) to (cropH - boxH - margin).coerceAtLeast(0f)
        }
    }

    fun planWatermark(
        cropW: Int,
        cropH: Int,
        wmW: Int,
        wmH: Int,
        position: String,
        customX: Int,
        customY: Int,
        margin: Int = 24
    ): WatermarkPlacement {
        val safeW = wmW.coerceAtLeast(1)
        val safeH = wmH.coerceAtLeast(1)
        val scale = min((cropW * 0.30f) / safeW, (cropH * 0.30f) / safeH).coerceAtMost(1f)
        val outW = (safeW * scale).toInt().coerceAtLeast(1)
        val outH = (safeH * scale).toInt().coerceAtLeast(1)
        val safeMargin = margin.coerceAtLeast(0).toFloat()
        val (x, y) = planPositionBox(
            cropW = cropW,
            cropH = cropH,
            boxW = outW,
            boxH = outH,
            position = position,
            customX = customX,
            customY = customY,
            margin = safeMargin
        )
        return WatermarkPlacement(x, y, outW, outH)
    }

    fun formatTimestampText(timestampMs: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("ddMMMyy HH:mm", Locale.US)
        return formatter.format(Date(timestampMs))
    }

    fun resolveTimestampMargin(margin: Int = 24): Int =
        if (margin.coerceAtLeast(0) > 10) 24 else 0

    fun drawTimestamp(
        canvas: Canvas,
        originX: Float,
        originY: Float,
        cropW: Float,
        cropH: Float,
        density: Float,
        position: String = "bottom-center",
        margin: Int = 24,
        scaleFactor: Float = 1f,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val label = formatTimestampText(timestampMs)
        val marginPx = resolveTimestampMargin(margin).toFloat() * scaleFactor
        val safeDensity = density.coerceAtLeast(1f)
        var textSizePx = (10f * safeDensity * scaleFactor).coerceAtLeast(4f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            textSize = textSizePx
        }
        val bounds = Rect()
        paint.getTextBounds(label, 0, label.length, bounds)
        val maxAvailW = max(cropW * 0.85f, cropW - marginPx * 2f).coerceAtLeast(1f)
        if (bounds.width() > maxAvailW && bounds.width() > 0) {
            textSizePx = (textSizePx * (maxAvailW / bounds.width().toFloat())).coerceAtLeast(4f)
            paint.textSize = textSizePx
            paint.getTextBounds(label, 0, label.length, bounds)
        }
        val shadowBlur = (4f * scaleFactor).coerceAtLeast(1f)
        val shadowDy = (1.5f * scaleFactor).coerceAtLeast(0.5f)
        paint.setShadowLayer(shadowBlur, 0f, shadowDy, android.graphics.Color.argb(224, 0, 0, 0))
        val centerX = originX + cropW / 2f
        val drawY = if (position == "top-center") {
            val targetTop = originY + min(marginPx, max(0f, cropH - bounds.height().toFloat()))
            targetTop - bounds.top
        } else {
            val targetBottom = originY + max(bounds.height().toFloat(), cropH - marginPx)
            targetBottom - bounds.bottom
        }
        canvas.drawText(label, centerX, drawY, paint)
    }

    private class PreparedTextPaint(
        val baselineOffset: Float,
        val outlinePaint: Paint?,
        val fillPaint: Paint
    )

    private fun prepareTextPaint(
        textSizePx: Float,
        config: TextWatermarkConfig
    ): PreparedTextPaint {
        val alphaInt = (config.opacity.coerceIn(0.1f, 1.0f) * 255f).roundToInt().coerceIn(20, 255)
        val fillColorInt = parseTextColorInt(config.colorHex)
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = textSizePx
        }
        val fm = basePaint.fontMetrics
        val baselineOffset = -(fm.ascent + fm.descent) / 2f

        if (config.shadow) {
            val shadowBlur = max(1.5f, textSizePx * 0.16f)
            val shadowDy = max(0.8f, textSizePx * 0.06f)
            val shadowAlpha = (224 * config.opacity.coerceIn(0.1f, 1.0f)).roundToInt().coerceIn(15, 224)
            basePaint.setShadowLayer(
                shadowBlur,
                0f,
                shadowDy,
                resolveShadowColorInt(fillColorInt, shadowAlpha)
            )
        }

        val outlinePaint = if (config.outline) {
            Paint(basePaint).apply {
                style = Paint.Style.STROKE
                strokeJoin = Paint.Join.ROUND
                strokeMiter = 2f
                strokeWidth = max(1.5f, textSizePx * 0.14f)
                color = resolveOutlineColorInt(fillColorInt)
                alpha = alphaInt
            }
        } else {
            null
        }

        val fillPaint = Paint(basePaint).apply {
            style = Paint.Style.FILL
            color = fillColorInt
            alpha = alphaInt
        }
        if (config.outline && config.shadow) {
            fillPaint.clearShadowLayer()
        }

        return PreparedTextPaint(
            baselineOffset = baselineOffset,
            outlinePaint = outlinePaint,
            fillPaint = fillPaint
        )
    }

    private fun drawPreparedTextAt(
        canvas: Canvas,
        label: String,
        cx: Float,
        cy: Float,
        prepared: PreparedTextPaint
    ) {
        val baselineY = cy + prepared.baselineOffset
        if (prepared.outlinePaint != null) {
            canvas.drawText(label, cx, baselineY, prepared.outlinePaint)
        }
        canvas.drawText(label, cx, baselineY, prepared.fillPaint)
    }

    fun drawTextWatermark(
        canvas: Canvas,
        originX: Float,
        originY: Float,
        cropW: Float,
        cropH: Float,
        density: Float,
        config: TextWatermarkConfig,
        position: String = "bottom-right",
        customX: Int = 24,
        customY: Int = 24,
        margin: Int = 24,
        addTimestamp: Boolean = false,
        scaleFactor: Float = 1f,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val label = buildTextWatermarkLabel(config.text, addTimestamp, timestampMs)
        if (label.isEmpty() || cropW <= 1f || cropH <= 1f) return
        val safeDensity = density.coerceAtLeast(1f)
        val marginPx = margin.coerceAtLeast(0).toFloat() * scaleFactor
        var textSizePx = max(4f, config.sizeDp.coerceIn(10, 40) * safeDensity * scaleFactor)

        val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = textSizePx
        }
        var measuredW = measurePaint.measureText(label)

        canvas.save()
        canvas.clipRect(originX, originY, originX + cropW, originY + cropH)

        if (config.layout == "repeating") {
            val maxTileW = max(24f, cropW * 0.72f)
            if (measuredW > maxTileW && measuredW > 0f) {
                textSizePx = max(4f, textSizePx * (maxTileW / measuredW))
                measurePaint.textSize = textSizePx
                measuredW = measurePaint.measureText(label)
            }
            val prepared = prepareTextPaint(textSizePx, config)
            val padPx = max(6f, config.spacingDp.coerceIn(32, 160) * safeDensity * scaleFactor)
            val stepX = max(measuredW + padPx, textSizePx * 3f)
            val stepY = max(textSizePx * 1.35f + padPx, textSizePx * 2.5f)
            val diag = hypot(cropW.toDouble(), cropH.toDouble()).toFloat()

            canvas.translate(originX + cropW / 2f, originY + cropH / 2f)
            canvas.rotate(config.rotationDeg.coerceIn(-45, 45).toFloat())

            var rowIdx = 0
            var y = -diag
            while (y <= diag) {
                val offsetX = if (rowIdx % 2 == 1) stepX * 0.5f else 0f
                var x = -diag - stepX
                while (x <= diag + stepX) {
                    drawPreparedTextAt(canvas, label, x + offsetX, y, prepared)
                    x += stepX
                }
                rowIdx += 1
                y += stepY
            }
        } else {
            val maxSingleW = max(24f, cropW - marginPx * 2f)
            if (measuredW > maxSingleW && measuredW > 0f) {
                textSizePx = max(4f, textSizePx * (maxSingleW / measuredW))
                measurePaint.textSize = textSizePx
                measuredW = measurePaint.measureText(label)
            }
            val prepared = prepareTextPaint(textSizePx, config)
            val boxW = ceil((measuredW + textSizePx * 0.3f).toDouble()).toInt().coerceAtLeast(1)
            val boxH = ceil((textSizePx * 1.25f).toDouble()).toInt().coerceAtLeast(1)
            val (posX, posY) = planPositionBox(
                cropW = cropW.roundToInt().coerceAtLeast(1),
                cropH = cropH.roundToInt().coerceAtLeast(1),
                boxW = boxW,
                boxH = boxH,
                position = position,
                customX = (customX * scaleFactor).roundToInt(),
                customY = (customY * scaleFactor).roundToInt(),
                margin = marginPx
            )
            drawPreparedTextAt(
                canvas = canvas,
                label = label,
                cx = originX + posX + boxW / 2f,
                cy = originY + posY + boxH / 2f,
                prepared = prepared
            )
        }
        canvas.restore()
    }

    suspend fun processAndOverwrite(
        context: Context,
        targetFileUri: Uri,
        refScreenWidth: Int,
        refScreenHeight: Int,
        portraitTrim: TrimInsets,
        landscapeTrim: TrimInsets,
        watermarkMode: String = "image",
        watermarkFile: File?,
        watermarkPosition: String = "bottom-right",
        watermarkX: Int = 24,
        watermarkY: Int = 24,
        textWatermark: TextWatermarkConfig = TextWatermarkConfig(),
        watermarkMargin: Int = 24,
        addTimestamp: Boolean = false,
        timestampPosition: String = "bottom-center"
    ): ProcessOutcome = withContext(Dispatchers.IO) {
        var original: Bitmap? = null
        var cropped: Bitmap? = null
        var outputBitmap: Bitmap? = null
        var watermark: Bitmap? = null
        var scaledWatermark: Bitmap? = null

        try {
            for (attempt in 1..5) {
                original = context.contentResolver.openInputStream(targetFileUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
                if (original != null) break
                delay(200)
            }

            val orig = original ?: return@withContext ProcessOutcome(false)
            val effectiveLandscape = if (shouldSwapLandscapeSides(context)) {
                TrimInsets(
                    top = landscapeTrim.top,
                    left = landscapeTrim.right,
                    right = landscapeTrim.left,
                    bottom = landscapeTrim.bottom
                )
            } else {
                landscapeTrim
            }
            val plan = planCrop(
                srcW = orig.width,
                srcH = orig.height,
                refW = refScreenWidth,
                refH = refScreenHeight,
                portrait = portraitTrim,
                landscape = effectiveLandscape
            )
            val hasImageWm = watermarkMode == "image" && watermarkFile != null && watermarkFile.exists()
            val hasTextWm = watermarkMode == "text" && textWatermark.hasText
            val drawStandaloneTs = addTimestamp && watermarkMode != "text"
            val noCrop = plan.bypassCrop || (
                plan.left == 0 && plan.top == 0 && plan.width == orig.width && plan.height == orig.height
            )
            if (noCrop && !hasImageWm && !hasTextWm && !drawStandaloneTs) {
                return@withContext ProcessOutcome(
                    success = true,
                    cropBypassed = true,
                    outputWidth = orig.width,
                    outputHeight = orig.height,
                    outputSize = 0L,
                    skippedWrite = true
                )
            }

            cropped = if (plan.bypassCrop) {
                orig
            } else {
                Bitmap.createBitmap(orig, plan.left, plan.top, plan.width, plan.height)
            }

            outputBitmap = Bitmap.createBitmap(plan.width, plan.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outputBitmap!!)
            canvas.drawBitmap(cropped!!, 0f, 0f, null)

            if (cropped !== original) {
                cropped?.recycle()
            }
            cropped = null
            original?.recycle()
            original = null

            val density = context.resources.displayMetrics.density
            if (hasImageWm) {
                watermark = BitmapFactory.decodeFile(watermarkFile!!.absolutePath)
                val wm = watermark
                if (wm != null) {
                    val placement = planWatermark(
                        cropW = plan.width,
                        cropH = plan.height,
                        wmW = wm.width,
                        wmH = wm.height,
                        position = watermarkPosition,
                        customX = watermarkX,
                        customY = watermarkY,
                        margin = watermarkMargin
                    )
                    val finalWm = if (placement.width != wm.width || placement.height != wm.height) {
                        scaledWatermark = Bitmap.createScaledBitmap(wm, placement.width, placement.height, true)
                        scaledWatermark!!
                    } else {
                        wm
                    }
                    canvas.drawBitmap(finalWm, placement.x, placement.y, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                }
            } else if (hasTextWm) {
                drawTextWatermark(
                    canvas = canvas,
                    originX = 0f,
                    originY = 0f,
                    cropW = plan.width.toFloat(),
                    cropH = plan.height.toFloat(),
                    density = density,
                    config = textWatermark,
                    position = watermarkPosition,
                    customX = watermarkX,
                    customY = watermarkY,
                    margin = watermarkMargin,
                    addTimestamp = textWatermark.appendTimestamp
                )
            }

            if (drawStandaloneTs) {
                drawTimestamp(
                    canvas = canvas,
                    originX = 0f,
                    originY = 0f,
                    cropW = plan.width.toFloat(),
                    cropH = plan.height.toFloat(),
                    density = density,
                    position = timestampPosition,
                    margin = watermarkMargin
                )
            }

            var bytesWritten = 0L
            context.contentResolver.openOutputStream(targetFileUri, "wt")?.use { output ->
                val counting = CountingOutputStream(output)
                outputBitmap!!.compress(Bitmap.CompressFormat.PNG, 100, counting)
                counting.flush()
                bytesWritten = counting.bytesWritten
            } ?: return@withContext ProcessOutcome(false)

            ProcessOutcome(
                success = true,
                cropBypassed = plan.bypassCrop,
                outputWidth = plan.width,
                outputHeight = plan.height,
                outputSize = bytesWritten
            )
        } catch (e: Exception) {
            e.printStackTrace()
            ProcessOutcome(false)
        } finally {
            scaledWatermark?.recycle()
            watermark?.recycle()
            outputBitmap?.recycle()
            if (cropped != null && cropped !== original) {
                cropped?.recycle()
            }
            original?.recycle()
        }
    }
}
