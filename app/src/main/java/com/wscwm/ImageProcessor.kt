package com.wscwm

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

data class TrimInsets(
    val top: Int = 0,
    val left: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0
)

data class ProcessOutcome(
    val success: Boolean,
    val cropBypassed: Boolean = false
)

object ImageProcessor {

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
        watermarkY: Int = 24
    ): ProcessOutcome = withContext(Dispatchers.IO) {
        var original: Bitmap? = null
        var cropped: Bitmap? = null
        var outputBitmap: Bitmap? = null
        var watermark: Bitmap? = null
        var scaledWatermark: Bitmap? = null

        try {
            // Retry decode: System might still be flushing image data
            for (attempt in 1..5) {
                original = context.contentResolver.openInputStream(targetFileUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
                if (original != null) break
                delay(200)
            }

            val orig = original ?: return@withContext ProcessOutcome(false)

            val refMin = min(refScreenWidth.coerceAtLeast(1), refScreenHeight.coerceAtLeast(1))
            val refMax = max(refScreenWidth.coerceAtLeast(1), refScreenHeight.coerceAtLeast(1))
            val isLandscape = orig.width > orig.height
            val expectedW = if (isLandscape) refMax else refMin
            val expectedH = if (isLandscape) refMin else refMax

            // Only screenshots smaller than reference screen size bypass cropping.
            // Fullscreen and long scrolling screenshots still get cropped.
            val isSmallerThanScreen = orig.width < expectedW || orig.height < expectedH

            val cropW: Int
            val cropH: Int
            if (isSmallerThanScreen) {
                cropped = orig
                cropW = orig.width
                cropH = orig.height
            } else {
                val trim = if (isLandscape) landscapeTrim else portraitTrim
                val safeLeft = trim.left.coerceIn(0, (orig.width - 1).coerceAtLeast(0))
                val safeTop = trim.top.coerceIn(0, (orig.height - 1).coerceAtLeast(0))
                val safeRight = trim.right.coerceAtLeast(0)
                val safeBottom = trim.bottom.coerceAtLeast(0)
                val maxW = (orig.width - safeLeft).coerceAtLeast(1)
                val maxH = (orig.height - safeTop).coerceAtLeast(1)
                cropW = (orig.width - safeLeft - safeRight).coerceIn(1, maxW)
                cropH = (orig.height - safeTop - safeBottom).coerceIn(1, maxH)
                cropped = Bitmap.createBitmap(orig, safeLeft, safeTop, cropW, cropH)
            }

            // Canvas initialization
            outputBitmap = Bitmap.createBitmap(cropW, cropH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outputBitmap!!)
            canvas.drawBitmap(cropped!!, 0f, 0f, null)

            // Release source & cropped bitmaps immediately before watermark/compression
            if (cropped !== original) {
                cropped?.recycle()
            }
            cropped = null
            original?.recycle()
            original = null

            // Watermark application (skipped cleanly if no watermark file exists)
            if (watermarkFile != null && watermarkFile.exists()) {
                watermark = BitmapFactory.decodeFile(watermarkFile.absolutePath)
                if (watermark != null) {
                    val maxW = cropW * 0.30f
                    val maxH = cropH * 0.30f
                    val scale = min(maxW / watermark!!.width, maxH / watermark!!.height)

                    val finalWm = if (scale < 1.0f) {
                        val scaledW = (watermark!!.width * scale).toInt().coerceAtLeast(1)
                        val scaledH = (watermark!!.height * scale).toInt().coerceAtLeast(1)
                        scaledWatermark = Bitmap.createScaledBitmap(watermark!!, scaledW, scaledH, true)
                        scaledWatermark!!
                    } else {
                        watermark!!
                    }

                    val margin = 24f
                    val maxPosX = (cropW - finalWm.width).toFloat().coerceAtLeast(0f)
                    val maxPosY = (cropH - finalWm.height).toFloat().coerceAtLeast(0f)

                    val (posX, posY) = when (watermarkPosition) {
                        "top-left" -> min(margin, maxPosX) to min(margin, maxPosY)
                        "top-right" -> (cropW - finalWm.width - margin).coerceAtLeast(0f) to min(margin, maxPosY)
                        "center" -> ((cropW - finalWm.width) / 2f).coerceAtLeast(0f) to ((cropH - finalWm.height) / 2f).coerceAtLeast(0f)
                        "bottom-left" -> min(margin, maxPosX) to (cropH - finalWm.height - margin).coerceAtLeast(0f)
                        "custom" -> watermarkX.toFloat().coerceIn(0f, maxPosX) to watermarkY.toFloat().coerceIn(0f, maxPosY)
                        else -> (cropW - finalWm.width - margin).coerceAtLeast(0f) to (cropH - finalWm.height - margin).coerceAtLeast(0f)
                    }

                    canvas.drawBitmap(finalWm, posX, posY, Paint(Paint.ANTI_ALIAS_FLAG))
                }
            }

            // Truncate and rewrite file
            context.contentResolver.openOutputStream(targetFileUri, "wt")?.use { output ->
                outputBitmap!!.compress(Bitmap.CompressFormat.PNG, 100, output)
            } ?: return@withContext ProcessOutcome(false)

            ProcessOutcome(success = true, cropBypassed = isSmallerThanScreen)
        } catch (e: Exception) {
            e.printStackTrace()
            ProcessOutcome(false)
        } finally {
            // Clean up all bitmaps in reverse order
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
