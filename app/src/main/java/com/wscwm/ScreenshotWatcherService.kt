package com.wscwm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.hardware.display.DisplayManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.Display
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections

class ScreenshotWatcherService : Service() {

    companion object {
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val scanSignals = Channel<Unit>(Channel.CONFLATED)
    private var observerWorkerStarted = false
    private var handlerThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private var observer: ContentObserver? = null

    private val processedIds = Collections.synchronizedSet(mutableSetOf<Long>())
    private val inFlightIds = Collections.synchronizedSet(mutableSetOf<Long>())

    override fun onCreate() {
        super.onCreate()
        val prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val saved = prefs.getStringSet("processed_ids", emptySet()) ?: emptySet()
        processedIds.addAll(saved.mapNotNull { it.toLongOrNull() })

        handlerThread = HandlerThread("ScreenshotWatcherThread").apply { start() }
        backgroundHandler = Handler(handlerThread!!.looper)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()
        startForeground(1001, createNotification())
        _isRunning.value = true
        registerObserver()
        return START_STICKY
    }

    private fun registerObserver() {
        if (!observerWorkerStarted) {
            observerWorkerStarted = true
            serviceScope.launch {
                for (signal in scanSignals) {
                    handleMediaStoreChange()
                }
            }
        }
        if (observer != null) return

        observer = object : ContentObserver(backgroundHandler) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                scanSignals.trySend(Unit)
            }
        }

        contentResolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            true,
            observer!!
        )
    }

    private fun detectDisplayDimensions(): Pair<Int, Int> {
        val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        if (display != null) {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            display.getRealMetrics(metrics)
            if (metrics.widthPixels > 0 && metrics.heightPixels > 0) {
                return metrics.widthPixels to metrics.heightPixels
            }
        }
        val res = resources.displayMetrics
        return res.widthPixels.coerceAtLeast(1) to res.heightPixels.coerceAtLeast(1)
    }

    private suspend fun handleMediaStoreChange() {
        val prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val treeUriStr = prefs.getString("tree_uri", null) ?: return
        val (detectedW, detectedH) = detectDisplayDimensions()

        val refW = prefs.getInt("ref_screen_w", detectedW).coerceAtLeast(1)
        val refH = prefs.getInt("ref_screen_h", detectedH).coerceAtLeast(1)

        val portraitTrim = TrimInsets(
            top = prefs.getInt("p_trim_top", 0).coerceAtLeast(0),
            left = prefs.getInt("p_trim_left", 0).coerceAtLeast(0),
            right = prefs.getInt("p_trim_right", 0).coerceAtLeast(0),
            bottom = prefs.getInt("p_trim_bottom", 0).coerceAtLeast(0)
        )
        val landscapeTrim = TrimInsets(
            top = prefs.getInt("l_trim_top", 0).coerceAtLeast(0),
            left = prefs.getInt("l_trim_left", 0).coerceAtLeast(0),
            right = prefs.getInt("l_trim_right", 0).coerceAtLeast(0),
            bottom = prefs.getInt("l_trim_bottom", 0).coerceAtLeast(0)
        )

        val wmPosition = prefs.getString("wm_position", "bottom-right") ?: "bottom-right"
        val wmX = prefs.getInt("wm_x", 24).coerceAtLeast(0)
        val wmY = prefs.getInt("wm_y", 24).coerceAtLeast(0)
        val playDingOnCopy = prefs.getBoolean("play_ding_on_copy", false)
        val watermarkFile = File(filesDir, "watermark.png").takeIf { it.exists() }

        val rootTreeUri = Uri.parse(treeUriStr)
        val thirtySecondsAgo = (System.currentTimeMillis() / 1000) - 30

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED
        )

        val selectionClause = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Images.Media.DATE_ADDED} >= ? AND ${MediaStore.Images.Media.MIME_TYPE} LIKE 'image/%' AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
        } else {
            "${MediaStore.Images.Media.DATE_ADDED} >= ? AND ${MediaStore.Images.Media.MIME_TYPE} LIKE 'image/%'"
        }

        val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val queryArgs = Bundle().apply {
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, selectionClause)
                putStringArray(
                    android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                    arrayOf(thirtySecondsAgo.toString())
                )
                putString(
                    android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS,
                    MediaStore.Images.Media.DATE_ADDED
                )
                putInt(
                    android.content.ContentResolver.QUERY_ARG_SORT_DIRECTION,
                    android.content.ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                )
            }
            contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, queryArgs, null)
        } else {
            contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selectionClause,
                arrayOf(thirtySecondsAgo.toString()),
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )
        }

        var imageId = -1L
        var displayName: String? = null

        cursor?.use {
            if (it.moveToFirst()) {
                val id = it.getLong(it.getColumnIndexOrThrow(MediaStore.Images.Media._ID))
                if (!processedIds.contains(id) && !inFlightIds.contains(id)) {
                    imageId = id
                    displayName = it.getString(it.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME))
                }
            }
        }

        if (imageId == -1L || displayName == null) return
        if (!inFlightIds.add(imageId)) return

        try {
            var targetDocUri: Uri? = null
            for (attempt in 1..4) {
                targetDocUri = findFileUriInTree(rootTreeUri, displayName!!)
                if (targetDocUri != null) break
                delay(250)
            }

            if (targetDocUri != null) {
                val outcome = ImageProcessor.processAndOverwrite(
                    context = this@ScreenshotWatcherService,
                    targetFileUri = targetDocUri,
                    refScreenWidth = refW,
                    refScreenHeight = refH,
                    portraitTrim = portraitTrim,
                    landscapeTrim = landscapeTrim,
                    watermarkFile = watermarkFile,
                    watermarkPosition = wmPosition,
                    watermarkX = wmX,
                    watermarkY = wmY
                )

                if (outcome.success) {
                    processedIds.add(imageId)
                    persistProcessedId(imageId)

                    val mediaUri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        imageId
                    )
                    withContext(Dispatchers.Main) {
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(
                            ClipData.newUri(contentResolver, "Screenshot", mediaUri)
                        )
                        if (playDingOnCopy) {
                            playCopyDing()
                        }
                        Toast.makeText(
                            applicationContext,
                            "Screenshot Copied!",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        } finally {
            inFlightIds.remove(imageId)
        }
    }

    private fun playCopyDing() {
        var player: MediaPlayer? = null
        try {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audioManager != null && audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                return
            }
            val afd = resources.openRawResourceFd(R.raw.beep) ?: return
            player = MediaPlayer()
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            try {
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            } finally {
                afd.close()
            }
            player.setOnCompletionListener { mp ->
                try {
                    mp.release()
                } catch (_: Exception) {
                }
            }
            player.setOnErrorListener { mp, _, _ ->
                try {
                    mp.release()
                } catch (_: Exception) {
                }
                true
            }
            player.prepare()
            player.start()
        } catch (_: Exception) {
            try {
                player?.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun findFileUriInTree(treeUri: Uri, targetName: String): Uri? {
        val documentId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )

        contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)

            while (cursor.moveToNext()) {
                if (cursor.getString(nameCol) == targetName) {
                    val childDocId = cursor.getString(idCol)
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
                }
            }
        }
        return null
    }

    private fun persistProcessedId(id: Long) {
        val prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val currentSet = prefs.getStringSet("processed_ids", emptySet())?.toMutableSet() ?: mutableSetOf()
        if (currentSet.size > 150) currentSet.clear()
        currentSet.add(id.toString())
        prefs.edit().putStringSet("processed_ids", currentSet).apply()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "watcher_channel",
                "Screenshot Monitor",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, "watcher_channel")
            .setContentTitle("Screenshot CWM")
            .setContentText("Ready for a new screenshot.")
            .setSmallIcon(R.drawable.ic_stat_cwm)
            .setColor(0xFF348658.toInt())
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        scanSignals.close()
        observer?.let { contentResolver.unregisterContentObserver(it) }
        handlerThread?.quitSafely()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
