package com.wscwm

import android.app.Activity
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
import android.util.DisplayMetrics
import android.view.Display
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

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

data class ProcessOutcome(
    val success: Boolean,
    val cropBypassed: Boolean = false
)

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

object ImageProcessor {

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

    fun planWatermark(
        cropW: Int,
        cropH: Int,
        wmW: Int,
        wmH: Int,
        position: String,
        customX: Int,
        customY: Int,
        removeMargin: Boolean = false
    ): WatermarkPlacement {
        val safeW = wmW.coerceAtLeast(1)
        val safeH = wmH.coerceAtLeast(1)
        val scale = min((cropW * 0.30f) / safeW, (cropH * 0.30f) / safeH).coerceAtMost(1f)
        val outW = (safeW * scale).toInt().coerceAtLeast(1)
        val outH = (safeH * scale).toInt().coerceAtLeast(1)
        val margin = if (removeMargin) 0f else 24f
        val maxX = (cropW - outW).toFloat().coerceAtLeast(0f)
        val maxY = (cropH - outH).toFloat().coerceAtLeast(0f)

        val (x, y) = when (position) {
            "top-left" -> min(margin, maxX) to min(margin, maxY)
            "top-right" -> (cropW - outW - margin).coerceAtLeast(0f) to min(margin, maxY)
            "center" -> ((cropW - outW) / 2f).coerceAtLeast(0f) to ((cropH - outH) / 2f).coerceAtLeast(0f)
            "bottom-left" -> min(margin, maxX) to (cropH - outH - margin).coerceAtLeast(0f)
            "custom" -> customX.coerceAtLeast(0).toFloat().coerceIn(0f, maxX) to customY.coerceAtLeast(0).toFloat().coerceIn(0f, maxY)
            else -> (cropW - outW - margin).coerceAtLeast(0f) to (cropH - outH - margin).coerceAtLeast(0f)
        }
        return WatermarkPlacement(x, y, outW, outH)
    }

    fun formatTimestampText(timestampMs: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("ddMMMyy HH:mm", Locale.US)
        return formatter.format(Date(timestampMs))
    }

    fun drawTimestamp(
        canvas: Canvas,
        originX: Float,
        originY: Float,
        cropW: Float,
        cropH: Float,
        density: Float,
        position: String = "bottom-center",
        removeMargin: Boolean = false,
        scaleFactor: Float = 1f,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val label = formatTimestampText(timestampMs)
        val margin = (if (removeMargin) 0f else 24f) * scaleFactor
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
        val maxAvailW = max(cropW * 0.85f, cropW - margin * 2f).coerceAtLeast(1f)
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
            val targetTop = originY + min(margin, max(0f, cropH - bounds.height().toFloat()))
            targetTop - bounds.top
        } else {
            val targetBottom = originY + max(bounds.height().toFloat(), cropH - margin)
            targetBottom - bounds.bottom
        }
        canvas.drawText(label, centerX, drawY, paint)
    }

    suspend fun processAndOverwrite(
        context: Context,
        targetFileUri: Uri,
        refScreenWidth: Int,
        refScreenHeight: Int,
        portraitTrim: TrimInsets,
        landscapeTrim: TrimInsets,
        watermarkFile: File?,
        watermarkPosition: String = "bottom-right",
        watermarkX: Int = 24,
        watermarkY: Int = 24,
        removeWatermarkMargin: Boolean = false,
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
            val plan = planCrop(
                srcW = orig.width,
                srcH = orig.height,
                refW = refScreenWidth,
                refH = refScreenHeight,
                portrait = portraitTrim,
                landscape = landscapeTrim
            )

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

            if (watermarkFile != null && watermarkFile.exists()) {
                watermark = BitmapFactory.decodeFile(watermarkFile.absolutePath)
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
                        removeMargin = removeWatermarkMargin
                    )
                    val finalWm = if (placement.width != wm.width || placement.height != wm.height) {
                        scaledWatermark = Bitmap.createScaledBitmap(wm, placement.width, placement.height, true)
                        scaledWatermark!!
                    } else {
                        wm
                    }
                    canvas.drawBitmap(finalWm, placement.x, placement.y, Paint(Paint.ANTI_ALIAS_FLAG))
                }
            }

            if (addTimestamp) {
                drawTimestamp(
                    canvas = canvas,
                    originX = 0f,
                    originY = 0f,
                    cropW = plan.width.toFloat(),
                    cropH = plan.height.toFloat(),
                    density = context.resources.displayMetrics.density,
                    position = timestampPosition,
                    removeMargin = removeWatermarkMargin
                )
            }

            context.contentResolver.openOutputStream(targetFileUri, "wt")?.use { output ->
                outputBitmap!!.compress(Bitmap.CompressFormat.PNG, 100, output)
            } ?: return@withContext ProcessOutcome(false)

            ProcessOutcome(success = true, cropBypassed = plan.bypassCrop)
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
