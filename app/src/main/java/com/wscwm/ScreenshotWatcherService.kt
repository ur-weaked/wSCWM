package com.wscwm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.database.ContentObserver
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
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CancellationException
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
import java.util.concurrent.ConcurrentHashMap

class ScreenshotWatcherService : Service() {

    companion object {
        const val ACTION_START_AUTO_EDIT = "com.wscwm.ACTION_START_AUTO_EDIT"
        const val ACTION_STOP_AUTO_EDIT = "com.wscwm.ACTION_STOP_AUTO_EDIT"
        const val ACTION_CYCLE_WATERMARK = "com.wscwm.ACTION_CYCLE_WATERMARK"
        const val ACTION_TOGGLE_TIMESTAMP = "com.wscwm.ACTION_TOGGLE_TIMESTAMP"
        const val ACTION_EXIT_APP = "com.wscwm.ACTION_EXIT_APP"
        const val BROADCAST_EXIT_APP = "com.wscwm.BROADCAST_EXIT_APP"
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val scanSignals = Channel<Unit>(Channel.CONFLATED)
    private var observerWorkerStarted = false
    private var handlerThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private var observer: ContentObserver? = null
    private lateinit var prefs: SharedPreferences
    private var isNotificationVisible = false
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (
            key != null &&
            (
                key == "wm_mode" ||
                key == "text_wm_text" ||
                key == "watermark_name" ||
                key == "add_timestamp" ||
                key == "text_wm_append_timestamp" ||
                key == "notif_actions" ||
                key == "notif_tap_action" ||
                key.startsWith("p_trim_") ||
                key.startsWith("l_trim_")
            )
        ) {
            if (isNotificationVisible) {
                getSystemService(NotificationManager::class.java)
                    ?.notify(1001, createNotification(watching = _isRunning.value))
            }
            ImageProcessor.requestQuickTileUpdate(this)
        }
    }

    private data class MediaCandidate(
        val id: Long,
        val displayName: String,
        val width: Int,
        val height: Int,
        val size: Long
    )

    private data class ProcessedEntry(
        val sourceWidth: Int = 0,
        val sourceHeight: Int = 0,
        val sourceSize: Long = 0L,
        val outputWidth: Int = 0,
        val outputHeight: Int = 0,
        val outputSize: Long = 0L,
        val editCount: Int = 0,
        val legacy: Boolean = false
    ) {
        fun encode(id: Long): String = if (legacy) {
            "${id}:legacy"
        } else {
            "${id}:${sourceWidth}:${sourceHeight}:${sourceSize}:${outputWidth}:${outputHeight}:${outputSize}:${editCount}"
        }
    }

    private var watcherStartedAtSec: Long = 0L
    private val processedEntries = ConcurrentHashMap<Long, ProcessedEntry>()
    private val inFlightIds = Collections.synchronizedSet(mutableSetOf<Long>())

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        loadProcessedEntries()

        handlerThread = HandlerThread("ScreenshotWatcherThread").apply { start() }
        backgroundHandler = Handler(handlerThread!!.looper)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_EXIT_APP) {
            isNotificationVisible = false
            _isRunning.value = false
            prefs.edit().putBoolean("auto_edit_watching", false).apply()
            unregisterObserver()
            ImageProcessor.requestQuickTileUpdate(this)
            sendBroadcast(Intent(BROADCAST_EXIT_APP).setPackage(packageName))
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        createNotificationChannel()
        if (intent?.action == ACTION_CYCLE_WATERMARK) {
            val hasImage = File(filesDir, "watermark.png").exists()
            val hasText = prefs.readTextWatermark().hasText
            val currentMode = prefs.readWatermarkMode(hasImageFile = hasImage)
            val nextMode = ImageProcessor.nextWatermarkMode(currentMode, hasImage, hasText)
            prefs.edit().putString("wm_mode", nextMode).apply()
            isNotificationVisible = true
            startForeground(1001, createNotification(watching = _isRunning.value))
            ImageProcessor.requestQuickTileUpdate(this)
            return if (_isRunning.value) START_STICKY else START_NOT_STICKY
        }
        if (intent?.action == ACTION_TOGGLE_TIMESTAMP) {
            val hasImage = File(filesDir, "watermark.png").exists()
            val textWm = prefs.readTextWatermark()
            val activeWmMode = prefs.readWatermarkMode(hasImageFile = hasImage)
            if (activeWmMode == "text" && textWm.hasText) {
                prefs.writeTextWatermark(textWm.copy(appendTimestamp = !textWm.appendTimestamp))
            } else {
                val nextTimestamp = !prefs.getBoolean("add_timestamp", false)
                prefs.edit().putBoolean("add_timestamp", nextTimestamp).apply()
            }
            isNotificationVisible = true
            startForeground(1001, createNotification(watching = _isRunning.value))
            ImageProcessor.requestQuickTileUpdate(this)
            return if (_isRunning.value) START_STICKY else START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP_AUTO_EDIT) {
            _isRunning.value = false
            prefs.edit().putBoolean("auto_edit_watching", false).apply()
            unregisterObserver()
            isNotificationVisible = true
            startForeground(1001, createNotification(watching = false))
            ImageProcessor.requestQuickTileUpdate(this)
            return START_NOT_STICKY
        }
        if (intent == null && !prefs.getBoolean("auto_edit_watching", false)) {
            _isRunning.value = false
            unregisterObserver()
            ImageProcessor.requestQuickTileUpdate(this)
            stopSelf()
            return START_NOT_STICKY
        }
        isNotificationVisible = true
        prefs.edit().putBoolean("auto_edit_watching", true).apply()
        startForeground(1001, createNotification(watching = true))
        if (!_isRunning.value) {
            watcherStartedAtSec = System.currentTimeMillis() / 1000L
        }
        _isRunning.value = true
        registerObserver()
        ImageProcessor.requestQuickTileUpdate(this)
        return START_STICKY
    }

    private fun registerObserver() {
        if (!observerWorkerStarted) {
            observerWorkerStarted = true
            serviceScope.launch {
                for (signal in scanSignals) {
                    try {
                        handleMediaStoreChange()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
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

    private fun unregisterObserver() {
        observer?.let {
            contentResolver.unregisterContentObserver(it)
            observer = null
        }
    }

    private suspend fun handleMediaStoreChange() {
        if (!_isRunning.value) return
        val prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val treeUriStr = prefs.getString("tree_uri", null) ?: return
        val (detectedW, detectedH) = ImageProcessor.getDeviceScreenSize(this)

        val refW = prefs.getInt("ref_screen_w", detectedW).coerceAtLeast(1)
        val refH = prefs.getInt("ref_screen_h", detectedH).coerceAtLeast(1)
        val portraitTrim = prefs.readTrim("p")
        val landscapeTrim = prefs.readTrim("l")

        val watermarkFile = File(filesDir, "watermark.png").takeIf { it.exists() }
        val wmMode = prefs.readWatermarkMode(hasImageFile = watermarkFile != null)
        val wmPlacement = prefs.readWatermarkPositionConfig(wmMode)
        val wmPosition = wmPlacement.position
        val wmX = wmPlacement.x
        val wmY = wmPlacement.y
        val wmMargin = prefs.readWatermarkMargin()
        val addTimestamp = prefs.getBoolean("add_timestamp", false)
        val timestampPosition = prefs.getString("timestamp_position", "bottom-center") ?: "bottom-center"
        val playDingOnCopy = prefs.getBoolean("play_ding_on_copy", true)
        val textWm = prefs.readTextWatermark()

        val rootTreeUri = Uri.parse(treeUriStr)
        val nowSec = System.currentTimeMillis() / 1000L
        val thirtySecondsAgo = nowSec - 30L
        val minModifiedSec = if (watcherStartedAtSec > 0L) {
            maxOf(thirtySecondsAgo, watcherStartedAtSec - 1L)
        } else {
            thirtySecondsAgo
        }

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.MediaColumns.SIZE
        )

        val relativeFolderPath = extractRelativeFolderPath(rootTreeUri)
        val filterByRelativePath = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && relativeFolderPath != null

        val selectionClause = buildString {
            append("${MediaStore.Images.Media.DATE_MODIFIED} >= ? AND ${MediaStore.Images.Media.MIME_TYPE} LIKE 'image/%'")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                append(" AND ${MediaStore.MediaColumns.IS_PENDING} = 0")
            }
            if (filterByRelativePath) {
                append(" AND ${MediaStore.Images.Media.RELATIVE_PATH} = ?")
            }
        }
        val selectionArgs = if (filterByRelativePath) {
            arrayOf(minModifiedSec.toString(), relativeFolderPath!!)
        } else {
            arrayOf(minModifiedSec.toString())
        }

        val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val queryArgs = Bundle().apply {
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, selectionClause)
                putStringArray(
                    android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                    selectionArgs
                )
                putStringArray(
                    android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS,
                    arrayOf(
                        MediaStore.Images.Media.DATE_MODIFIED,
                        MediaStore.Images.Media._ID
                    )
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
                selectionArgs,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC, ${MediaStore.Images.Media._ID} DESC"
            )
        }

        val candidates = mutableListOf<MediaCandidate>()

        cursor?.use {
            val idCol = it.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = it.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val widthCol = it.getColumnIndex(MediaStore.Images.Media.WIDTH)
            val heightCol = it.getColumnIndex(MediaStore.Images.Media.HEIGHT)
            val sizeCol = it.getColumnIndex(MediaStore.MediaColumns.SIZE)
            while (it.moveToNext()) {
                val id = it.getLong(idCol)
                if (inFlightIds.contains(id)) continue
                val width = if (widthCol >= 0) it.getInt(widthCol) else 0
                val height = if (heightCol >= 0) it.getInt(heightCol) else 0
                val size = if (sizeCol >= 0) it.getLong(sizeCol) else 0L
                val existing = processedEntries[id]
                if (!shouldSkipProcessed(existing, width, height, size)) {
                    val name = it.getString(nameCol)
                    if (!name.isNullOrBlank()) {
                        candidates.add(MediaCandidate(id, name, width, height, size))
                    }
                }
            }
        }

        if (candidates.isEmpty()) return

        var chosenCandidate: MediaCandidate? = null
        var targetDocUri: Uri? = null
        val staleBurstIds = mutableListOf<Long>()

        for (attempt in 1..2) {
            for (candidate in candidates) {
                val matchedUri = resolveDirectDocumentUri(rootTreeUri, candidate.displayName)
                if (matchedUri != null) {
                    if (chosenCandidate == null) {
                        chosenCandidate = candidate
                        targetDocUri = matchedUri
                    } else {
                        staleBurstIds.add(candidate.id)
                    }
                }
            }
            if (chosenCandidate == null) {
                val treeFiles = listTreeDocumentsByName(rootTreeUri)
                for (candidate in candidates) {
                    val matchedUri = treeFiles[candidate.displayName]
                    if (matchedUri != null) {
                        if (chosenCandidate == null) {
                            chosenCandidate = candidate
                            targetDocUri = matchedUri
                        } else {
                            staleBurstIds.add(candidate.id)
                        }
                    }
                }
            }
            if (chosenCandidate != null) break
            if (attempt < 2) delay(200)
        }

        val chosen = chosenCandidate ?: return
        val chosenDocUri = targetDocUri ?: return
        if (!inFlightIds.add(chosen.id)) return

        try {
            val outcome = ImageProcessor.processAndOverwrite(
                context = this@ScreenshotWatcherService,
                targetFileUri = chosenDocUri,
                refScreenWidth = refW,
                refScreenHeight = refH,
                portraitTrim = portraitTrim,
                landscapeTrim = landscapeTrim,
                watermarkMode = wmMode,
                watermarkFile = watermarkFile,
                watermarkPosition = wmPosition,
                watermarkX = wmX,
                watermarkY = wmY,
                textWatermark = textWm,
                watermarkMargin = wmMargin,
                addTimestamp = addTimestamp,
                timestampPosition = timestampPosition
            )

            if (outcome.success) {
                val previous = processedEntries[chosen.id]
                val nextCount = ((previous?.editCount ?: 0) + 1).coerceAtMost(3)
                processedEntries[chosen.id] = ProcessedEntry(
                    sourceWidth = chosen.width,
                    sourceHeight = chosen.height,
                    sourceSize = chosen.size,
                    outputWidth = outcome.outputWidth,
                    outputHeight = outcome.outputHeight,
                    outputSize = if (outcome.skippedWrite) chosen.size else outcome.outputSize,
                    editCount = nextCount,
                    legacy = false
                )
                for (burstId in staleBurstIds) {
                    if (!processedEntries.containsKey(burstId)) {
                        processedEntries[burstId] = ProcessedEntry(legacy = true)
                    }
                }
                persistProcessedEntries()

                val mediaUri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    chosen.id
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
        } finally {
            inFlightIds.remove(chosen.id)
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
            player.setOnCompletionListener { it.releaseSafely() }
            player.setOnErrorListener { mp, _, _ ->
                mp.releaseSafely()
                true
            }
            player.prepare()
            player.start()
        } catch (_: Exception) {
            player?.releaseSafely()
        }
    }

    private fun MediaPlayer.releaseSafely() {
        try {
            release()
        } catch (_: Exception) {
        }
    }

    private fun extractRelativeFolderPath(treeUri: Uri): String? {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            if (!docId.startsWith("primary:")) return null
            val rel = docId.removePrefix("primary:").trim('/')
            if (rel.isEmpty()) null else "${rel}/"
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveDirectDocumentUri(treeUri: Uri, displayName: String): Uri? {
        return try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childDocId = if (treeDocId.endsWith(":")) "${treeDocId}${displayName}" else "${treeDocId}/${displayName}"
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
            val exists = contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null,
                null,
                null
            )?.use { cursor -> cursor.moveToFirst() } == true
            if (exists) docUri else null
        } catch (_: Exception) {
            null
        }
    }

    private fun listTreeDocumentsByName(treeUri: Uri): Map<String, Uri> {
        val result = HashMap<String, Uri>()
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
                val childDocId = cursor.getString(idCol) ?: continue
                val childName = cursor.getString(nameCol) ?: continue
                result[childName] = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
            }
        }
        return result
    }

    private fun shouldSkipProcessed(
        existing: ProcessedEntry?,
        width: Int,
        height: Int,
        size: Long
    ): Boolean {
        if (existing == null) return false
        if (existing.legacy) return true
        if (existing.editCount >= 3) return true
        if (size <= 0L && width <= 0 && height <= 0) return true
        val matchesSource =
            width == existing.sourceWidth && height == existing.sourceHeight && size == existing.sourceSize
        val matchesOutput =
            width == existing.outputWidth && height == existing.outputHeight && size == existing.outputSize
        if (matchesSource || matchesOutput) return true
        if (size > 0L && (size == existing.outputSize || size == existing.sourceSize)) return true
        return false
    }

    private fun loadProcessedEntries() {
        val legacyIds = prefs.getStringSet("processed_ids", emptySet()) ?: emptySet()
        for (raw in legacyIds) {
            val id = raw.toLongOrNull() ?: continue
            processedEntries[id] = ProcessedEntry(legacy = true)
        }
        val saved = prefs.getStringSet("processed_fingerprints", emptySet()) ?: emptySet()
        for (raw in saved) {
            val parts = raw.split(":")
            val id = parts.getOrNull(0)?.toLongOrNull() ?: continue
            if (parts.getOrNull(1) == "legacy") {
                processedEntries[id] = ProcessedEntry(legacy = true)
            } else if (parts.size >= 8) {
                processedEntries[id] = ProcessedEntry(
                    sourceWidth = parts[1].toIntOrNull() ?: 0,
                    sourceHeight = parts[2].toIntOrNull() ?: 0,
                    sourceSize = parts[3].toLongOrNull() ?: 0L,
                    outputWidth = parts[4].toIntOrNull() ?: 0,
                    outputHeight = parts[5].toIntOrNull() ?: 0,
                    outputSize = parts[6].toLongOrNull() ?: 0L,
                    editCount = parts[7].toIntOrNull() ?: 1,
                    legacy = false
                )
            }
        }
    }

    private fun persistProcessedEntries() {
        if (processedEntries.size > 150) {
            val keysToRemove = processedEntries.keys.sorted().take(processedEntries.size - 100)
            keysToRemove.forEach { processedEntries.remove(it) }
        }
        val encoded = processedEntries.entries.mapTo(mutableSetOf()) { (id, entry) ->
            entry.encode(id)
        }
        val prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        prefs.edit()
            .putStringSet("processed_fingerprints", encoded)
            .remove("processed_ids")
            .apply()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            try {
                manager.deleteNotificationChannel("watcher_channel")
            } catch (_: Exception) {
            }
            val channel = NotificationChannel(
                "watcher_channel_v2",
                "Screenshot Auto-Edit",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(watching: Boolean): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggleIntent = Intent(this, ScreenshotWatcherService::class.java).apply {
            action = if (watching) ACTION_STOP_AUTO_EDIT else ACTION_START_AUTO_EDIT
        }
        val togglePendingIntent = if (watching) {
            PendingIntent.getService(
                this,
                1,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            PendingIntent.getForegroundService(
                this,
                3,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val exitIntent = Intent(this, ScreenshotWatcherService::class.java).apply {
            action = ACTION_EXIT_APP
        }
        val exitPendingIntent = PendingIntent.getService(
            this,
            2,
            exitIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hasImage = File(filesDir, "watermark.png").exists()
        val textWm = prefs.readTextWatermark()
        val hasText = textWm.hasText
        val hasAnyWm = hasImage || hasText
        val hasAnyTrim = prefs.readTrim("p").hasAny || prefs.readTrim("l").hasAny
        val activeWmMode = prefs.readWatermarkMode(hasImageFile = hasImage)
        val effectiveTimestamp = if (activeWmMode == "text" && hasText) {
            textWm.appendTimestamp
        } else {
            prefs.getBoolean("add_timestamp", false)
        }
        val wmLabel = ImageProcessor.resolveActiveWatermarkLabel(activeWmMode, hasImage, hasText)
        val wmDetailLabel = ImageProcessor.formatWatermarkStateLabel(
            activeMode = activeWmMode,
            hasImage = hasImage,
            hasText = hasText,
            addTimestamp = effectiveTimestamp,
            hasAnyTrim = hasAnyTrim
        )
        val tapAction = prefs.readNotifTapAction()
        val enabledActions = prefs.readEffectiveNotifActions()
        val contentPendingIntent = if (tapAction == "popup") {
            val tapPopupIntent = Intent(this, QuickWatermarkActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            PendingIntent.getActivity(
                this,
                7,
                tapPopupIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            openPendingIntent
        }
        val statusText = if (watching) "Ready for the next screenshot." else "Auto-Edit paused."
        val showWmDetailLine = !enabledActions.contains(ImageProcessor.NOTIF_ACTION_WATERMARK) || !hasAnyWm
        val expandedText = if (showWmDetailLine) {
            "${statusText}\nWatermark: ${wmDetailLabel}"
        } else {
            statusText
        }
        val builder = NotificationCompat.Builder(this, "watcher_channel_v2")
            .setContentTitle("Screenshot CWM")
            .setContentText(statusText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setSmallIcon(R.drawable.ic_stat_cwm)
            .setColor(0xFF348658.toInt())
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPendingIntent)
        if (enabledActions.contains(ImageProcessor.NOTIF_ACTION_POWER)) {
            builder.addAction(0, if (watching) "Pause" else "Start", togglePendingIntent)
        }
        if (enabledActions.contains(ImageProcessor.NOTIF_ACTION_WATERMARK) && hasAnyWm) {
            val cycleWmIntent = Intent(this, ScreenshotWatcherService::class.java).apply {
                action = ACTION_CYCLE_WATERMARK
            }
            val cycleWmPendingIntent = PendingIntent.getService(
                this,
                4,
                cycleWmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, wmLabel, cycleWmPendingIntent)
        } else if (enabledActions.contains(ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP)) {
            val popupIntent = Intent(this, QuickWatermarkActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val popupPendingIntent = PendingIntent.getActivity(
                this,
                6,
                popupIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Watermark", popupPendingIntent)
        }
        if (enabledActions.contains(ImageProcessor.NOTIF_ACTION_TIMESTAMP)) {
            val tsIntent = Intent(this, ScreenshotWatcherService::class.java).apply {
                action = ACTION_TOGGLE_TIMESTAMP
            }
            val tsPendingIntent = PendingIntent.getService(
                this,
                5,
                tsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, if (effectiveTimestamp) "TS: On" else "TS: Off", tsPendingIntent)
        }
        if (enabledActions.contains(ImageProcessor.NOTIF_ACTION_EXIT)) {
            builder.addAction(0, "Exit", exitPendingIntent)
        }
        return builder
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(true)
            .build()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            super.onTimeout(startId, fgsType)
        }
        isNotificationVisible = false
        _isRunning.value = false
        if (::prefs.isInitialized) {
            prefs.edit().putBoolean("auto_edit_watching", false).apply()
        }
        unregisterObserver()
        ImageProcessor.requestQuickTileUpdate(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    override fun onDestroy() {
        super.onDestroy()
        isNotificationVisible = false
        if (::prefs.isInitialized) {
            prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        }
        _isRunning.value = false
        ImageProcessor.requestQuickTileUpdate(this)
        scanSignals.close()
        unregisterObserver()
        handlerThread?.quitSafely()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
