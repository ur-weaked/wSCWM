package com.wscwm

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import java.io.File

class ScreenshotTileService : TileService() {

    override fun onTileAdded() {
        super.onTileAdded()
        getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("qs_tile_added", true)
            .apply()
        refreshTile()
    }

    override fun onTileRemoved() {
        super.onTileRemoved()
        getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("qs_tile_added", false)
            .apply()
    }

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val running = ScreenshotWatcherService.isRunning.value
        if (running) {
            val stopIntent = Intent(this, ScreenshotWatcherService::class.java).apply {
                action = ScreenshotWatcherService.ACTION_STOP_AUTO_EDIT
            }
            val stopped = try {
                startService(stopIntent)
                true
            } catch (_: Exception) {
                false
            }
            if (stopped) {
                updateTileState(running = false)
            } else {
                openAppFromTile()
            }
            return
        }
        val treeUri = prefs.getString("tree_uri", null)
        if (treeUri.isNullOrBlank()) {
            openAppFromTile()
            return
        }
        val startIntent = Intent(this, ScreenshotWatcherService::class.java).apply {
            action = ScreenshotWatcherService.ACTION_START_AUTO_EDIT
        }
        val started = try {
            ContextCompat.startForegroundService(this, startIntent)
            true
        } catch (_: Exception) {
            false
        }
        if (started) {
            updateTileState(running = true)
        } else {
            openAppFromTile()
        }
    }

    private fun openAppFromTile() {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val launch = {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pendingIntent = PendingIntent.getActivity(
                        this,
                        10,
                        openIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    startActivityAndCollapse(pendingIntent)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(openIntent)
                }
            } catch (_: Exception) {
            }
        }
        if (isLocked) {
            unlockAndRun { launch() }
        } else {
            launch()
        }
    }

    private fun refreshTile() {
        updateTileState(running = ScreenshotWatcherService.isRunning.value)
    }

    private fun updateTileState(running: Boolean) {
        val tile = qsTile ?: return
        val prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val hasImage = File(filesDir, "watermark.png").exists()
        val textWm = prefs.readTextWatermark()
        val hasText = textWm.hasText
        val activeMode = prefs.readWatermarkMode(hasImageFile = hasImage)
        val hasAnyTrim = prefs.readTrim("p").hasAny || prefs.readTrim("l").hasAny
        val effectiveTimestamp = if (activeMode == "text" && hasText) {
            textWm.appendTimestamp
        } else {
            prefs.getBoolean("add_timestamp", false)
        }
        val modeLabel = ImageProcessor.resolveActiveWatermarkLabel(activeMode, hasImage, hasText)
        val iconRes = when {
            modeLabel == "Image" && effectiveTimestamp -> R.drawable.ic_qs_image_dot
            modeLabel == "Image" -> R.drawable.ic_qs_image
            modeLabel == "Text" && effectiveTimestamp -> R.drawable.ic_qs_text_dot
            modeLabel == "Text" -> R.drawable.ic_qs_text
            effectiveTimestamp -> R.drawable.ic_qs_timestamp
            else -> R.drawable.ic_stat_cwm
        }
        tile.label = if (running) {
            ImageProcessor.formatQuickTileLabel(
                activeMode = activeMode,
                hasImage = hasImage,
                hasText = hasText,
                addTimestamp = effectiveTimestamp,
                hasAnyTrim = hasAnyTrim
            )
        } else {
            "Paused"
        }
        tile.icon = Icon.createWithResource(this, iconRes)
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = null
        }
        tile.updateTile()
    }
}
