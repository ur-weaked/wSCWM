package com.wscwm

import android.Manifest
import android.app.Activity
import android.app.StatusBarManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

private fun sanitizeTrimInput(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    if (digits.isEmpty()) return ""
    return digits.trimStart('0').ifEmpty { "0" }
}

private data class TrimFieldInputs(
    val top: String,
    val left: String,
    val right: String,
    val bottom: String
) {
    fun toTrimInsets(): TrimInsets? {
        val t = if (top.isBlank()) 0 else top.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val l = if (left.isBlank()) 0 else left.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val r = if (right.isBlank()) 0 else right.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val b = if (bottom.isBlank()) 0 else bottom.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        return TrimInsets(t, l, r, b)
    }

    companion object {
        private fun fmt(value: Int): String = if (value == 0) "" else value.toString()

        fun from(trim: TrimInsets) = TrimFieldInputs(
            top = fmt(trim.top),
            left = fmt(trim.left),
            right = fmt(trim.right),
            bottom = fmt(trim.bottom)
        )
    }
}

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_EXPAND_SECTION = "com.wscwm.EXTRA_EXPAND_SECTION"
    }

    private val pendingExpandSection = mutableStateOf<String?>(null)
    private val pendingExpandToken = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        super.onCreate(savedInstanceState)
        consumeLaunchIntent(intent)
        setContent {
            val colorScheme = if (isSystemInDarkTheme()) AppDarkColorScheme else AppLightColorScheme

            MaterialTheme(
                colorScheme = colorScheme,
                typography = AppTypography,
                shapes = AppShapes
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ScreenshotCropperScreen(
                        requestedSection = pendingExpandSection.value,
                        requestedToken = pendingExpandToken.value,
                        onSectionRequestHandled = { pendingExpandSection.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeLaunchIntent(intent)
    }

    private fun consumeLaunchIntent(intent: Intent?) {
        val section = intent?.getStringExtra(EXTRA_EXPAND_SECTION)
        if (!section.isNullOrBlank()) {
            pendingExpandSection.value = section
            pendingExpandToken.value += 1
            intent.removeExtra(EXTRA_EXPAND_SECTION)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ScreenshotCropperScreen(
    requestedSection: String? = null,
    requestedToken: Int = 0,
    onSectionRequestHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_settings", Context.MODE_PRIVATE) }
    val (detectedScreenW, detectedScreenH) = remember { ImageProcessor.getDeviceScreenSize(context) }
    val appVersionName = remember { getAppVersionName(context) }
    val timestampExample = remember { ImageProcessor.formatTimestampText() }
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()

    fun showFeedback(message: String, longDuration: Boolean = false) {
        snackbarScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = if (longDuration) SnackbarDuration.Long else SnackbarDuration.Short
            )
        }
    }

    var showInfoDialog by remember { mutableStateOf(false) }
    var infoSection by remember { mutableStateOf("info") }
    var showClearWatermarkDialog by remember { mutableStateOf(false) }
    var showTextWatermarkDialog by remember { mutableStateOf(false) }
    var showUnsavedStartDialog by remember { mutableStateOf(false) }
    var showEnlargedPreview by remember { mutableStateOf(false) }

    var folderUriStr by remember { mutableStateOf(prefs.getString("tree_uri", null)) }
    val isInitialSetup = remember { folderUriStr == null }
    var expandFolder by remember { mutableStateOf(requestedSection == null && isInitialSetup) }
    var expandTrim by remember { mutableStateOf(requestedSection == null && isInitialSetup) }
    var expandWatermark by remember { mutableStateOf(requestedSection == "watermark") }
    var expandAdvanced by remember { mutableStateOf(false) }
    var expandCustomMargin by remember { mutableStateOf(false) }
    var expandNotifControls by remember { mutableStateOf(false) }
    var expandCustomScreen by remember { mutableStateOf(false) }
    var wmDropdownExpanded by remember { mutableStateOf(false) }
    val watermarkBringIntoView = remember { BringIntoViewRequester() }

    LaunchedEffect(requestedSection, requestedToken) {
        if (requestedSection == "watermark") {
            expandFolder = false
            expandTrim = false
            expandWatermark = true
            expandAdvanced = false
            kotlinx.coroutines.delay(180)
            watermarkBringIntoView.bringIntoView()
            onSectionRequestHandled()
        }
    }

    val previewFile = remember { File(context.filesDir, "preview_screenshot.png") }
    var previewBitmap by remember { mutableStateOf(loadBitmap(previewFile)) }
    var previewSize by remember { mutableStateOf(previewBitmap?.let { it.width to it.height }) }

    var savedRefW by remember { mutableStateOf(prefs.getInt("ref_screen_w", detectedScreenW)) }
    var savedRefH by remember { mutableStateOf(prefs.getInt("ref_screen_h", detectedScreenH)) }
    var refWInput by remember { mutableStateOf(savedRefW.toString()) }
    var refHInput by remember { mutableStateOf(savedRefH.toString()) }

    var editingOrientation by remember { mutableStateOf("portrait") }

    var savedPortrait by remember { mutableStateOf(prefs.readTrim("p")) }
    var savedLandscape by remember { mutableStateOf(prefs.readTrim("l")) }
    var portraitInputs by remember { mutableStateOf(TrimFieldInputs.from(savedPortrait)) }
    var landscapeInputs by remember { mutableStateOf(TrimFieldInputs.from(savedLandscape)) }

    val watermarkFile = remember { File(context.filesDir, "watermark.png") }
    var hasImageWatermark by remember { mutableStateOf(watermarkFile.exists()) }
    var watermarkName by remember { mutableStateOf(prefs.getString("watermark_name", "watermark.png")) }
    var watermarkPreview by remember { mutableStateOf(loadBitmap(watermarkFile)) }
    var savedWmMode by remember {
        mutableStateOf(prefs.readWatermarkMode(hasImageFile = watermarkFile.exists()))
    }
    var wmMode by remember { mutableStateOf(savedWmMode) }
    var savedTextWm by remember { mutableStateOf(prefs.readTextWatermark()) }
    var savedImagePlacement by remember { mutableStateOf(prefs.readWatermarkPositionConfig("image")) }
    var savedTextPlacement by remember { mutableStateOf(prefs.readWatermarkPositionConfig("text")) }
    var imagePosition by remember { mutableStateOf(savedImagePlacement.position) }
    var imageXInput by remember { mutableStateOf(savedImagePlacement.x.toString()) }
    var imageYInput by remember { mutableStateOf(savedImagePlacement.y.toString()) }
    var textPosition by remember { mutableStateOf(savedTextPlacement.position) }
    var textXInput by remember { mutableStateOf(savedTextPlacement.x.toString()) }
    var textYInput by remember { mutableStateOf(savedTextPlacement.y.toString()) }
    var wmTypeRowWidthPx by remember { mutableStateOf(0) }
    var savedAddTimestamp by remember { mutableStateOf(prefs.getBoolean("add_timestamp", false)) }
    var savedTimestampPosition by remember {
        mutableStateOf(prefs.getString("timestamp_position", "bottom-center") ?: "bottom-center")
    }
    var addTimestamp by remember { mutableStateOf(savedAddTimestamp) }
    var timestampPosition by remember { mutableStateOf(savedTimestampPosition) }

    val isServiceRunning by ScreenshotWatcherService.isRunning.collectAsState()
    var savedWmMargin by remember { mutableStateOf(prefs.readWatermarkMargin()) }
    var wmMarginInput by remember { mutableStateOf(savedWmMargin.toString()) }
    var playDingOnCopy by remember { mutableStateOf(prefs.getBoolean("play_ding_on_copy", true)) }
    var notifTapAction by remember { mutableStateOf(prefs.readNotifTapAction()) }
    var notifActions by remember { mutableStateOf(prefs.readNotifActions()) }
    var qsTileAdded by remember { mutableStateOf(prefs.getBoolean("qs_tile_added", false)) }
    var hasPermissions by remember { mutableStateOf(checkPermissions(context)) }
    val activityLifecycle = (context as? ComponentActivity)?.lifecycle
    DisposableEffect(activityLifecycle) {
        if (activityLifecycle == null) return@DisposableEffect onDispose {}
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermissions = checkPermissions(context)
            }
        }
        activityLifecycle.addObserver(lifecycleObserver)
        onDispose { activityLifecycle.removeObserver(lifecycleObserver) }
    }

    val currentWmMode by rememberUpdatedState(wmMode)
    val currentSavedWmMode by rememberUpdatedState(savedWmMode)
    val currentAddTimestamp by rememberUpdatedState(addTimestamp)
    val currentSavedAddTimestamp by rememberUpdatedState(savedAddTimestamp)
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                "wm_mode" -> {
                    val nextMode = prefs.readWatermarkMode(hasImageFile = watermarkFile.exists())
                    if (currentWmMode == currentSavedWmMode) {
                        wmMode = nextMode
                    }
                    savedWmMode = nextMode
                }
                "add_timestamp" -> {
                    val nextTs = prefs.getBoolean("add_timestamp", false)
                    if (currentAddTimestamp == currentSavedAddTimestamp) {
                        addTimestamp = nextTs
                    }
                    savedAddTimestamp = nextTs
                }
                "text_wm_append_timestamp" -> {
                    savedTextWm = prefs.readTextWatermark()
                }
                "notif_tap_action" -> {
                    notifTapAction = prefs.readNotifTapAction()
                }
                "notif_actions" -> {
                    notifActions = prefs.readNotifActions()
                }
                "qs_tile_added" -> {
                    qsTileAdded = prefs.getBoolean("qs_tile_added", false)
                }
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    DisposableEffect(context) {
        val exitReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                (context as? Activity)?.finishAndRemoveTask()
            }
        }
        ContextCompat.registerReceiver(
            context,
            exitReceiver,
            IntentFilter(ScreenshotWatcherService.BROADCAST_EXIT_APP),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            try {
                context.unregisterReceiver(exitReceiver)
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(it, flags)
                folderUriStr = it.toString()
                prefs.edit().putString("tree_uri", it.toString()).apply()
                showFeedback("Screenshot folder saved")
            } catch (_: SecurityException) {
                showFeedback("Failed to persist folder permissions")
            }
        }
    }

    val previewPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = if (result.resultCode == Activity.RESULT_OK) result.data?.data else null
        uri?.let {
            try {
                val bmp = importPickedImage(context, it, previewFile)
                if (bmp == null) {
                    showFeedback("Selected file is not a valid image")
                    return@let
                }
                previewBitmap = bmp
                previewSize = bmp.width to bmp.height
                editingOrientation = if (bmp.width > bmp.height) "landscape" else "portrait"
                if (folderUriStr == null) {
                    showFeedback("Preview loaded; now tap Use this folder")
                    folderPicker.launch(deriveFolderInitialUri(context, it))
                } else {
                    showFeedback("Preview screenshot updated")
                }
            } catch (_: Exception) {
                showFeedback("Failed to load screenshot preview")
            }
        }
    }

    val watermarkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = if (result.resultCode == Activity.RESULT_OK) result.data?.data else null
        uri?.let {
            try {
                val bmp = importPickedImage(context, it, watermarkFile)
                if (bmp == null) {
                    showFeedback("Selected file is not a valid image")
                    return@let
                }
                val resolvedName = resolveDisplayName(context, it) ?: "watermark.png"
                prefs.edit()
                    .putString("watermark_name", resolvedName)
                    .putString("wm_mode", "image")
                    .apply()
                watermarkName = resolvedName
                hasImageWatermark = true
                wmMode = "image"
                savedWmMode = "image"
                watermarkPreview = bmp
                showFeedback("Watermark saved: ${resolvedName}")
            } catch (_: Exception) {
                showFeedback("Failed to load watermark")
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermissions = results.values.all { it }
        if (!hasPermissions) {
            showFeedback("Permissions are required for auto-detection", longDuration = true)
        }
    }

    val positions = listOf(
        "top-left" to "Top Left",
        "top-right" to "Top Right",
        "center" to "Center",
        "bottom-left" to "Bottom Left",
        "bottom-right" to "Bottom Right",
        "custom" to "Custom X/Y"
    )
    val activeWatermarkPosition = if (wmMode == "text") textPosition else imagePosition
    val activeSavedPlacement = if (wmMode == "text") savedTextPlacement else savedImagePlacement
    val activeWatermarkXInput = if (wmMode == "text") textXInput else imageXInput
    val activeWatermarkYInput = if (wmMode == "text") textYInput else imageYInput
    val selectedPositionLabel = positions.firstOrNull { it.first == activeWatermarkPosition }?.second ?: "Bottom Right"
    val savedImagePositionLabel = positions.firstOrNull { it.first == savedImagePlacement.position }?.second ?: "Bottom Right"
    val savedTextPositionLabel = positions.firstOrNull { it.first == savedTextPlacement.position }?.second ?: "Bottom Right"

    val isEditingLandscape = editingOrientation == "landscape"
    val activeInputs = if (isEditingLandscape) landscapeInputs else portraitInputs
    val updateActiveInputs: (TrimFieldInputs) -> Unit = { updated ->
        if (isEditingLandscape) landscapeInputs = updated else portraitInputs = updated
    }

    val rw = refWInput.toIntOrNull()?.coerceAtLeast(1) ?: detectedScreenW
    val rh = refHInput.toIntOrNull()?.coerceAtLeast(1) ?: detectedScreenH
    val fallbackW = if (isEditingLandscape) max(rw, rh) else min(rw, rh)
    val fallbackH = if (isEditingLandscape) min(rw, rh) else max(rw, rh)
    val previewW = previewSize?.first ?: fallbackW
    val previewH = previewSize?.second ?: fallbackH

    val previewPortraitTrim = portraitInputs.toTrimInsets() ?: savedPortrait
    val previewLandscapeTrim = landscapeInputs.toTrimInsets() ?: savedLandscape
    val previewCropPlan = ImageProcessor.planCrop(
        srcW = previewW,
        srcH = previewH,
        refW = rw,
        refH = rh,
        portrait = previewPortraitTrim,
        landscape = previewLandscapeTrim
    )
    val activePreviewTrim = if (previewW > previewH) previewLandscapeTrim else previewPortraitTrim
    val watermarkX = activeWatermarkXInput.toIntOrNull()?.coerceAtLeast(0) ?: activeSavedPlacement.x
    val watermarkY = activeWatermarkYInput.toIntOrNull()?.coerceAtLeast(0) ?: activeSavedPlacement.y
    val watermarkMargin = wmMarginInput.toIntOrNull()?.coerceAtLeast(0) ?: savedWmMargin

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val unsavedNoteColor = appUnsavedColor()

    val activeUnsavedTrim = if (isEditingLandscape) {
        landscapeInputs.toTrimInsets() != savedLandscape
    } else {
        portraitInputs.toTrimInsets() != savedPortrait
    }
    val otherUnsavedTrim = if (isEditingLandscape) {
        portraitInputs.toTrimInsets() != savedPortrait
    } else {
        landscapeInputs.toTrimInsets() != savedLandscape
    }
    val trimSummary = "P ${savedPortrait.top}/${savedPortrait.left}/${savedPortrait.right}/${savedPortrait.bottom} · L ${savedLandscape.top}/${savedLandscape.left}/${savedLandscape.right}/${savedLandscape.bottom}"
    val hasUnsavedTrim = activeUnsavedTrim || otherUnsavedTrim
    val trimStatusText = when {
        activeUnsavedTrim -> "Unsaved ${editingOrientation} trim"
        otherUnsavedTrim -> "Unsaved ${if (isEditingLandscape) "portrait" else "landscape"} trim"
        else -> ""
    }

    val usesPositionDropdown = wmMode == "image" || (wmMode == "text" && savedTextWm.layout == "single")
    val missingWmAsset =
        (wmMode == "image" && !hasImageWatermark) ||
        (wmMode == "text" && !savedTextWm.hasText)
    val missingWmAssetMessage =
        if (wmMode == "image" && !hasImageWatermark) "Select a PNG image first" else "Create text watermark first"
    val hasUnsavedImageCustom = imagePosition == "custom" && (
        imageXInput.toIntOrNull() != savedImagePlacement.x ||
        imageYInput.toIntOrNull() != savedImagePlacement.y
    )
    val hasUnsavedTextCustom = textPosition == "custom" && (
        textXInput.toIntOrNull() != savedTextPlacement.x ||
        textYInput.toIntOrNull() != savedTextPlacement.y
    )
    val hasUnsavedImagePos = imagePosition != savedImagePlacement.position || hasUnsavedImageCustom
    val hasUnsavedTextPos = textPosition != savedTextPlacement.position || hasUnsavedTextCustom
    val hasUnsavedTsPos = (addTimestamp || savedAddTimestamp) && wmMode != "text" && timestampPosition != savedTimestampPosition
    val hasUnsavedWatermark =
        wmMode != savedWmMode ||
        hasUnsavedImagePos ||
        hasUnsavedTextPos ||
        addTimestamp != savedAddTimestamp ||
        hasUnsavedTsPos
    val watermarkStatusText = when {
        missingWmAsset -> missingWmAssetMessage
        hasUnsavedWatermark -> "Unsaved watermark settings"
        else -> ""
    }

    val hasUnsavedMargin = wmMarginInput.toIntOrNull()?.takeIf { it >= 0 } != savedWmMargin
    val hasUnsavedScreen = refWInput.toIntOrNull() != savedRefW || refHInput.toIntOrNull() != savedRefH
    val hasUnsavedAdvanced = hasUnsavedMargin || hasUnsavedScreen
    val hasAnyUnsaved = hasUnsavedTrim || hasUnsavedWatermark || hasUnsavedMargin || hasUnsavedScreen
    val unsavedSections = buildList {
        if (hasUnsavedTrim) add("Crop Trim")
        if (hasUnsavedWatermark) add("Watermark")
        if (hasUnsavedMargin) add("Custom Watermark Margin")
        if (hasUnsavedScreen) add("Custom Screen Size")
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = statusTop + 60.dp, bottom = navBottom + 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!hasPermissions) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Storage & Notification permissions required.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Button(onClick = {
                            val perms = mutableListOf<String>()
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                perms.add(Manifest.permission.POST_NOTIFICATIONS)
                                perms.add(Manifest.permission.READ_MEDIA_IMAGES)
                            } else {
                                perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
                            }
                            permissionLauncher.launch(perms.toTypedArray())
                        }) {
                            Text("Grant Permissions")
                        }
                    }
                }
            }

            GlassCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Live Preview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (previewCropPlan.bypassCrop) {
                                "Crop bypassed"
                            } else {
                                "Output ${previewCropPlan.width}×${previewCropPlan.height} px"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val aspect = previewW.toFloat() / previewH.toFloat()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PreviewCanvasBox(
                            previewBitmap = previewBitmap,
                            previewW = previewW,
                            previewH = previewH,
                            cropPlan = previewCropPlan,
                            trimRightPx = activePreviewTrim.right,
                            trimBottomPx = activePreviewTrim.bottom,
                            watermarkMode = wmMode,
                            hasWatermark = hasImageWatermark,
                            watermarkPreview = watermarkPreview,
                            watermarkPosition = activeWatermarkPosition,
                            watermarkX = watermarkX,
                            watermarkY = watermarkY,
                            textWatermark = savedTextWm,
                            watermarkMargin = watermarkMargin,
                            addTimestamp = addTimestamp,
                            timestampPosition = timestampPosition,
                            cornerRadius = 12.dp,
                            modifier = Modifier
                                .aspectRatio(aspect.coerceIn(0.3f, 3.0f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showEnlargedPreview = true }
                        )
                    }
                }
            }

            val folderSummary = folderUriStr?.let { "Folder: ${formatFolderLabel(it)}" } ?: "Folder not set"
            CollapsibleGlassCard(
                title = "Screenshot Folder",
                summary = folderSummary,
                expanded = expandFolder,
                onToggle = { expandFolder = !expandFolder }
            ) {
                Text(
                    text = folderUriStr?.let { "Folder: ${formatFolderLabel(it)}" }
                        ?: "Select a fullscreen screenshot to preview & connect your folder.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { previewPicker.launch(createImagePickerIntent("Select Screenshot")) }) {
                        Text(if (folderUriStr == null) "Select Screenshot & Folder" else "Change Preview")
                    }
                    TextButton(onClick = { folderPicker.launch(defaultScreenshotsFolderUri()) }) {
                        Text(if (folderUriStr == null) "Folder Only" else "Change Folder")
                    }
                }
            }

            CollapsibleGlassCard(
                title = "Crop Trim",
                summary = trimSummary,
                expanded = expandTrim,
                unsaved = hasUnsavedTrim,
                onToggle = { expandTrim = !expandTrim }
            ) {
                Text(
                    text = "Pixels to crop from each side of fullscreen and long screenshots.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrientationChip(
                        label = "Portrait",
                        selected = !isEditingLandscape,
                        showCheckmark = false,
                        onClick = { editingOrientation = "portrait" }
                    )
                    OrientationChip(
                        label = "Landscape",
                        selected = isEditingLandscape,
                        showCheckmark = false,
                        onClick = { editingOrientation = "landscape" }
                    )
                }

                AnimatedContent(
                    targetState = isEditingLandscape,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "trimOrientation"
                ) { landscapeMode ->
                    val modeInputs = if (landscapeMode) landscapeInputs else portraitInputs
                    val updateModeInputs: (TrimFieldInputs) -> Unit = { updated ->
                        if (landscapeMode) landscapeInputs = updated else portraitInputs = updated
                    }
                    val modeUnsaved = if (landscapeMode) {
                        landscapeInputs.toTrimInsets() != savedLandscape
                    } else {
                        portraitInputs.toTrimInsets() != savedPortrait
                    }
                    val modeSavedTrim = if (landscapeMode) savedLandscape else savedPortrait
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (modeUnsaved) {
                            Text(
                                text = "Saved: ${modeSavedTrim.top} / ${modeSavedTrim.left} / ${modeSavedTrim.right} / ${modeSavedTrim.bottom}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (landscapeMode) {
                            Text(
                                text = "Left = camera side. Left and Right swap automatically based on landscape orientation.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NumberTextField(
                                value = modeInputs.top,
                                onValueChange = { updateModeInputs(modeInputs.copy(top = sanitizeTrimInput(it))) },
                                label = "Top (px)",
                                placeholder = "0",
                                modifier = Modifier.weight(1f)
                            )
                            NumberTextField(
                                value = modeInputs.bottom,
                                onValueChange = { updateModeInputs(modeInputs.copy(bottom = sanitizeTrimInput(it))) },
                                label = "Bottom (px)",
                                placeholder = "0",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NumberTextField(
                                value = modeInputs.left,
                                onValueChange = { updateModeInputs(modeInputs.copy(left = sanitizeTrimInput(it))) },
                                label = "Left (px)",
                                placeholder = "0",
                                modifier = Modifier.weight(1f)
                            )
                            NumberTextField(
                                value = modeInputs.right,
                                onValueChange = { updateModeInputs(modeInputs.copy(right = sanitizeTrimInput(it))) },
                                label = "Right (px)",
                                placeholder = "0",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = hasUnsavedTrim,
                    enter = appExpandTransition(160),
                    exit = appCollapseTransition(130)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = trimStatusText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = unsavedNoteColor,
                                modifier = Modifier.weight(1f).padding(end = 10.dp)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TextButton(
                                    onClick = {
                                        portraitInputs = TrimFieldInputs.from(savedPortrait)
                                        landscapeInputs = TrimFieldInputs.from(savedLandscape)
                                    }
                                ) {
                                    Text(
                                        text = "Discard",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    colors = saveButtonColors(hasUnsavedTrim),
                                    onClick = {
                                        val nextPortrait = portraitInputs.toTrimInsets()
                                        val nextLandscape = landscapeInputs.toTrimInsets()
                                        if (nextPortrait == null || nextLandscape == null) {
                                            showFeedback("Enter valid trim values (>= 0)")
                                        } else {
                                            savedPortrait = nextPortrait
                                            savedLandscape = nextLandscape
                                            prefs.writeTrim("p", nextPortrait)
                                            prefs.writeTrim("l", nextLandscape)
                                            showFeedback("Trim settings saved")
                                        }
                                    }
                                ) {
                                    Text("Save")
                                }
                            }
                        }
                    }
                }
            }

            val savedTsLabel = if (savedTimestampPosition == "top-center") "Top Center" else "Bottom Center"
            val watermarkSummary = buildList {
                if (savedWmMode == "image" && hasImageWatermark) {
                    add("Image · ${watermarkName ?: "watermark.png"} · ${savedImagePositionLabel}")
                    if (savedAddTimestamp) add("Timestamp · ${savedTsLabel}")
                } else if (savedWmMode == "text" && savedTextWm.hasText) {
                    val layoutSuffix = if (savedTextWm.layout == "repeating") "Repeating" else savedTextPositionLabel
                    add("Text · \"${savedTextWm.text.trim()}\" · ${layoutSuffix}")
                    if (savedTextWm.appendTimestamp) add("Timestamp")
                } else if (savedAddTimestamp) {
                    add("Timestamp · ${savedTsLabel}")
                }
            }.joinToString(" + ").ifEmpty { "None (crops only)" }
            Box(modifier = Modifier.fillMaxWidth().bringIntoViewRequester(watermarkBringIntoView)) {
            CollapsibleGlassCard(
                title = "Watermark",
                summary = watermarkSummary,
                expanded = expandWatermark,
                unsaved = hasUnsavedWatermark,
                onToggle = { expandWatermark = !expandWatermark }
            ) {
                Text(
                    text = "Watermark Type",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.onSizeChanged { wmTypeRowWidthPx = it.width }
                ) {
                    OrientationChip(
                        label = "None",
                        selected = wmMode == "none",
                        onClick = { wmMode = "none" }
                    )
                    OrientationChip(
                        label = "Image",
                        selected = wmMode == "image",
                        onClick = { wmMode = "image" }
                    )
                    OrientationChip(
                        label = "Text",
                        selected = wmMode == "text",
                        onClick = {
                            if (!savedTextWm.hasText) {
                                showTextWatermarkDialog = true
                            } else {
                                wmMode = "text"
                            }
                        }
                    )
                }

                val wmTypeRowWidthDp = with(LocalDensity.current) { wmTypeRowWidthPx.toDp() }
                AnimatedContent(
                    targetState = wmMode,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "wmModeContent"
                ) { activeModeTab ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (activeModeTab) {
                            "none" -> {
                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                    val maxPreviewWidth = (maxWidth - 104.dp).coerceAtLeast(120.dp)
                                    val previewWidth = if (wmTypeRowWidthDp > 0.dp) {
                                        wmTypeRowWidthDp.coerceAtMost(maxPreviewWidth)
                                    } else {
                                        maxPreviewWidth
                                    }
                                    Text(
                                        text = "Choose an Image (.PNG) or Text watermark, add a Timestamp below, or keep None to crop only.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(previewWidth)
                                    )
                                }
                            }
                            "image" -> {
                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                    val maxPreviewWidth = (maxWidth - 104.dp).coerceAtLeast(120.dp)
                                    val previewWidth = if (wmTypeRowWidthDp > 0.dp) {
                                        wmTypeRowWidthDp.coerceAtMost(maxPreviewWidth)
                                    } else {
                                        maxPreviewWidth
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(previewWidth)
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { watermarkPicker.launch(createImagePickerIntent("Select PNG Watermark")) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                    if (hasImageWatermark && watermarkPreview != null) {
                                        val bmp = watermarkPreview!!
                                        val slotHeight = 44.dp
                                        val padH = 6.dp
                                        val padV = 4.dp
                                        val innerHeight = slotHeight - padV * 2
                                        val ratio = if (bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else 1f
                                        val bgWidth = (innerHeight * ratio + padH * 2).coerceIn(slotHeight, previewWidth)
                                        val checkerLight = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                                        val checkerDark = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                        Box(
                                            modifier = Modifier
                                                .width(bgWidth)
                                                .height(slotHeight)
                                                .clip(RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                drawRect(color = checkerLight)
                                                val cell = 6.dp.toPx()
                                                var y = 0f
                                                var row = 0
                                                while (y < size.height) {
                                                    var x = if (row % 2 == 0) 0f else cell
                                                    while (x < size.width) {
                                                        drawRect(
                                                            color = checkerDark,
                                                            topLeft = Offset(x, y),
                                                            size = Size(cell, cell)
                                                        )
                                                        x += cell * 2f
                                                    }
                                                    y += cell
                                                    row += 1
                                                }
                                            }
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = "Saved watermark preview",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = padH, vertical = padV)
                                            )
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (hasImageWatermark) "Image saved." else "No PNG selected yet.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Column(
                                    horizontalAlignment = Alignment.Start,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { watermarkPicker.launch(createImagePickerIntent("Select PNG Watermark")) }
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = if (hasImageWatermark) "Change PNG" else "Select PNG",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (hasImageWatermark) {
                                        Box(
                                            modifier = Modifier
                                                .heightIn(min = 28.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { showClearWatermarkDialog = true }
                                                .padding(horizontal = 4.dp, vertical = 4.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text(
                                                text = "Clear",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (hasImageWatermark) {
                            Text(
                                text = extractBaseFileName(watermarkName),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    else -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val maxPreviewWidth = (maxWidth - 104.dp).coerceAtLeast(120.dp)
                            val previewWidth = if (wmTypeRowWidthDp > 0.dp) {
                                wmTypeRowWidthDp.coerceAtMost(maxPreviewWidth)
                            } else {
                                maxPreviewWidth
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(previewWidth)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showTextWatermarkDialog = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (savedTextWm.hasText) {
                                        val colorInt = remember(savedTextWm.colorHex) {
                                            ImageProcessor.parseTextColorInt(savedTextWm.colorHex)
                                        }
                                        val isDarkText = remember(colorInt) {
                                            ImageProcessor.isDarkColorInt(colorInt)
                                        }
                                        val previewShadow = if (savedTextWm.shadow) {
                                            Shadow(
                                                color = if (isDarkText) Color.White.copy(alpha = 0.75f) else Color.Black.copy(alpha = 0.8f),
                                                offset = Offset(1f, 1.5f),
                                                blurRadius = 3f
                                            )
                                        } else {
                                            null
                                        }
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
                                            text = ImageProcessor.sanitizeWatermarkText(savedTextWm.text).trim(),
                                            style = TextStyle(
                                                color = Color(colorInt).copy(alpha = savedTextWm.opacity.coerceIn(0.35f, 1f)),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                shadow = previewShadow
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "No text watermark set yet.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Column(
                                    horizontalAlignment = Alignment.Start,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showTextWatermarkDialog = true }
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = if (savedTextWm.hasText) "Edit Text" else "Create Text",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (savedTextWm.hasText) {
                                        Box(
                                            modifier = Modifier
                                                .heightIn(min = 28.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { showClearWatermarkDialog = true }
                                                .padding(horizontal = 4.dp, vertical = 4.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text(
                                                text = "Clear",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (savedTextWm.hasText) {
                            Text(
                                text = "${if (savedTextWm.layout == "repeating") "Repeating (${savedTextWm.rotationDeg}°)" else "Single (${savedTextWm.sizeDp} dp)"} · ${(savedTextWm.opacity * 100f).toInt()}%${if (savedTextWm.appendTimestamp) " · TS" else ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                    }
                }

                if (usesPositionDropdown) {
                    ExposedDropdownMenuBox(
                        expanded = wmDropdownExpanded,
                        onExpandedChange = { wmDropdownExpanded = !wmDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedPositionLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = {
                                Text(
                                    if (wmMode == "text") "Text Watermark Position" else "Image Watermark Position"
                                )
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = wmDropdownExpanded)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.50f),
                                focusedBorderColor = AppGreen,
                                unfocusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                focusedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = wmDropdownExpanded,
                            onDismissRequest = { wmDropdownExpanded = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                            tonalElevation = 0.dp,
                            shadowElevation = 8.dp,
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                        ) {
                            positions.forEach { (id, label) ->
                                val isSelected = id == activeWatermarkPosition
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    },
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) AppGreen.copy(alpha = 0.16f) else Color.Transparent
                                        ),
                                    onClick = {
                                        if (wmMode == "text") {
                                            textPosition = id
                                        } else {
                                            imagePosition = id
                                        }
                                        wmDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (activeWatermarkPosition == "custom") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NumberTextField(
                                value = activeWatermarkXInput,
                                onValueChange = {
                                    if (wmMode == "text") textXInput = it else imageXInput = it
                                },
                                label = if (wmMode == "text") "Text X" else "Image X",
                                modifier = Modifier.weight(1f)
                            )
                            NumberTextField(
                                value = activeWatermarkYInput,
                                onValueChange = {
                                    if (wmMode == "text") textYInput = it else imageYInput = it
                                },
                                label = if (wmMode == "text") "Text Y" else "Image Y",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (wmMode != "text") {
                    HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))

                    CircularToggleRow(
                        title = "Add Timestamp",
                        subtitle = "Monospace date & time (e.g. ${timestampExample})",
                        checked = addTimestamp,
                        onCheckedChange = { addTimestamp = it }
                    )

                    if (addTimestamp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OrientationChip(
                                label = "Top Center",
                                selected = timestampPosition == "top-center",
                                onClick = { timestampPosition = "top-center" }
                            )
                            OrientationChip(
                                label = "Bottom Center",
                                selected = timestampPosition == "bottom-center",
                                onClick = { timestampPosition = "bottom-center" }
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = hasUnsavedWatermark || missingWmAsset,
                    enter = appExpandTransition(160),
                    exit = appCollapseTransition(130)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = watermarkStatusText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = unsavedNoteColor,
                                modifier = Modifier.weight(1f).padding(end = 10.dp)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (hasUnsavedWatermark) {
                                    TextButton(
                                        onClick = {
                                            wmMode = savedWmMode
                                            imagePosition = savedImagePlacement.position
                                            imageXInput = savedImagePlacement.x.toString()
                                            imageYInput = savedImagePlacement.y.toString()
                                            textPosition = savedTextPlacement.position
                                            textXInput = savedTextPlacement.x.toString()
                                            textYInput = savedTextPlacement.y.toString()
                                            addTimestamp = savedAddTimestamp
                                            timestampPosition = savedTimestampPosition
                                        }
                                    ) {
                                        Text(
                                            text = "Discard",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Button(
                                    enabled = !missingWmAsset,
                                    colors = saveButtonColors(hasUnsavedWatermark && !missingWmAsset),
                                    onClick = {
                                        if (missingWmAsset) {
                                            showFeedback(missingWmAssetMessage)
                                            return@Button
                                        }
                                        val needImageCustom = imagePosition == "custom" && (wmMode == "image" || hasUnsavedImagePos)
                                        val nextImageX = if (needImageCustom) {
                                            imageXInput.toIntOrNull()?.takeIf { it >= 0 } ?: run {
                                                showFeedback("Enter valid Image X and Y (>= 0)")
                                                return@Button
                                            }
                                        } else {
                                            savedImagePlacement.x
                                        }
                                        val nextImageY = if (needImageCustom) {
                                            imageYInput.toIntOrNull()?.takeIf { it >= 0 } ?: run {
                                                showFeedback("Enter valid Image X and Y (>= 0)")
                                                return@Button
                                            }
                                        } else {
                                            savedImagePlacement.y
                                        }
                                        val needTextCustom = textPosition == "custom" && ((wmMode == "text" && savedTextWm.layout == "single") || hasUnsavedTextPos)
                                        val nextTextX = if (needTextCustom) {
                                            textXInput.toIntOrNull()?.takeIf { it >= 0 } ?: run {
                                                showFeedback("Enter valid Text X and Y (>= 0)")
                                                return@Button
                                            }
                                        } else {
                                            savedTextPlacement.x
                                        }
                                        val nextTextY = if (needTextCustom) {
                                            textYInput.toIntOrNull()?.takeIf { it >= 0 } ?: run {
                                                showFeedback("Enter valid Text X and Y (>= 0)")
                                                return@Button
                                            }
                                        } else {
                                            savedTextPlacement.y
                                        }
                                        val nextImagePlacement = WatermarkPositionConfig(imagePosition, nextImageX, nextImageY)
                                        val nextTextPlacement = WatermarkPositionConfig(textPosition, nextTextX, nextTextY)
                                        savedWmMode = wmMode
                                        savedImagePlacement = nextImagePlacement
                                        savedTextPlacement = nextTextPlacement
                                        imageXInput = nextImageX.toString()
                                        imageYInput = nextImageY.toString()
                                        textXInput = nextTextX.toString()
                                        textYInput = nextTextY.toString()
                                        savedAddTimestamp = addTimestamp
                                        savedTimestampPosition = timestampPosition
                                        prefs.edit()
                                            .putString("wm_mode", wmMode)
                                            .putWatermarkPositionConfig("image", nextImagePlacement)
                                            .putWatermarkPositionConfig("text", nextTextPlacement)
                                            .putBoolean("add_timestamp", addTimestamp)
                                            .putString("timestamp_position", timestampPosition)
                                            .apply()
                                        ImageProcessor.requestQuickTileUpdate(context)
                                        showFeedback("Watermark settings saved")
                                    }
                                ) {
                                    Text("Save")
                                }
                            }
                        }
                    }
                }
            }
            }

            val isAutoScreen = savedRefW == detectedScreenW && savedRefH == detectedScreenH
            val screenSummary = "${savedRefW} × ${savedRefH} px (${if (isAutoScreen) "Auto" else "Custom"})"
            val marginSummary = "${savedWmMargin} px${if (savedWmMargin == 24) " (Default)" else ""}"
            val hasSavedWmOrTimestamp =
                (savedWmMode == "image" && hasImageWatermark) ||
                (savedWmMode == "text" && savedTextWm.hasText) ||
                savedAddTimestamp
            val advancedSummary = buildString {
                if (hasSavedWmOrTimestamp) {
                    append("Margin ${savedWmMargin} px · ")
                }
                append(if (playDingOnCopy) "Sound On" else "Sound Off")
                append(" · Screen ")
                append(if (isAutoScreen) "Auto" else "Custom")
            }

            CollapsibleGlassCard(
                title = "Advanced Options",
                summary = advancedSummary,
                expanded = expandAdvanced,
                unsaved = hasUnsavedAdvanced,
                onToggle = { expandAdvanced = !expandAdvanced }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandCustomMargin = !expandCustomMargin }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Custom Watermark Margin",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        if (!expandCustomMargin) {
                            Text(
                                text = if (hasUnsavedMargin) "Unsaved · ${marginSummary}" else marginSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (hasUnsavedMargin) FontWeight.Medium else FontWeight.Normal,
                                color = if (hasUnsavedMargin) unsavedNoteColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    ExpandChevron(expanded = expandCustomMargin)
                }

                AnimatedVisibility(
                    visible = expandCustomMargin,
                    enter = appExpandTransition(180),
                    exit = appCollapseTransition(140)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Distance from the cropped edge for corner watermarks (0 = flush).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                wmMarginInput = "24"
                                savedWmMargin = 24
                                prefs.edit().putInt("wm_margin", 24).apply()
                                showFeedback("Reset to default margin (24 px)")
                            }) {
                                Text("Default (24 px)")
                            }
                        }

                        NumberTextField(
                            value = wmMarginInput,
                            onValueChange = { wmMarginInput = it },
                            label = "Margin (px)",
                            modifier = Modifier.fillMaxWidth()
                        )

                        AnimatedVisibility(
                            visible = hasUnsavedMargin,
                            enter = appExpandTransition(160),
                            exit = appCollapseTransition(130)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Unsaved watermark margin",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = unsavedNoteColor,
                                        modifier = Modifier.weight(1f).padding(end = 10.dp)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TextButton(onClick = { wmMarginInput = savedWmMargin.toString() }) {
                                            Text(
                                                text = "Discard",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(
                                            colors = saveButtonColors(hasUnsavedMargin),
                                            onClick = {
                                                val marginVal = wmMarginInput.toIntOrNull()?.takeIf { it >= 0 }
                                                if (marginVal == null) {
                                                    showFeedback("Enter valid watermark margin (>= 0)")
                                                } else {
                                                    savedWmMargin = marginVal
                                                    wmMarginInput = marginVal.toString()
                                                    prefs.edit().putInt("wm_margin", marginVal).apply()
                                                    showFeedback("Watermark margin saved")
                                                }
                                            }
                                        ) {
                                            Text("Save")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))

                CircularToggleRow(
                    title = "Play a sound after image is copied",
                    checked = playDingOnCopy,
                    onCheckedChange = { next ->
                        playDingOnCopy = next
                        prefs.edit().putBoolean("play_ding_on_copy", next).apply()
                    }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))

                val effectiveNotifActions = if (notifTapAction == "popup") {
                    notifActions - ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP
                } else {
                    notifActions
                }
                val notifSummary = "${effectiveNotifActions.size} / 3 buttons · Tap: ${if (notifTapAction == "popup") "Popup" else "App"}"

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandNotifControls = !expandNotifControls }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Notification & Quick Tile",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        if (!expandNotifControls) {
                            Text(
                                text = notifSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    ExpandChevron(expanded = expandNotifControls)
                }

                AnimatedVisibility(
                    visible = expandNotifControls,
                    enter = appExpandTransition(180),
                    exit = appCollapseTransition(140)
                ) {
                    val atMax = effectiveNotifActions.size >= ImageProcessor.NOTIF_MAX_ACTIONS
                    fun toggleNotifPill(key: String) {
                        val next = notifActions.toMutableSet()
                        val isSelected = next.contains(key)
                        if (isSelected) {
                            next.remove(key)
                        } else {
                            val isSwapWm =
                                (key == ImageProcessor.NOTIF_ACTION_WATERMARK && next.contains(ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP)) ||
                                (key == ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP && next.contains(ImageProcessor.NOTIF_ACTION_WATERMARK))
                            if (isSwapWm) {
                                next.remove(ImageProcessor.NOTIF_ACTION_WATERMARK)
                                next.remove(ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP)
                                next.add(key)
                            } else {
                                val activeCount = if (notifTapAction == "popup") {
                                    (next - ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP).size
                                } else {
                                    next.size
                                }
                                if (activeCount < ImageProcessor.NOTIF_MAX_ACTIONS) {
                                    next.add(key)
                                }
                            }
                        }
                        notifActions = next
                        prefs.edit()
                            .putStringSet("notif_actions", next.toSet())
                            .remove("notif_wm_action_mode")
                            .apply()
                    }

                    val wmToggleSelected = effectiveNotifActions.contains(ImageProcessor.NOTIF_ACTION_WATERMARK)
                    val wmPopupSelected = effectiveNotifActions.contains(ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP)

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Notification tap",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OrientationChip(
                                    label = "Open app",
                                    selected = notifTapAction == "app",
                                    onClick = {
                                        notifTapAction = "app"
                                        prefs.edit().putString("notif_tap_action", "app").apply()
                                    }
                                )
                                OrientationChip(
                                    label = "Open popup",
                                    selected = notifTapAction == "popup",
                                    onClick = {
                                        notifTapAction = "popup"
                                        val cleaned = notifActions - ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP
                                        notifActions = cleaned
                                        prefs.edit()
                                            .putString("notif_tap_action", "popup")
                                            .putStringSet("notif_actions", cleaned)
                                            .remove("notif_wm_action_mode")
                                            .apply()
                                    }
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Notification buttons",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${effectiveNotifActions.size} / 3",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val powerSelected = effectiveNotifActions.contains(ImageProcessor.NOTIF_ACTION_POWER)
                                OrientationChip(
                                    label = "Pause / Start",
                                    selected = powerSelected,
                                    enabled = powerSelected || !atMax,
                                    onClick = { toggleNotifPill(ImageProcessor.NOTIF_ACTION_POWER) }
                                )
                                OrientationChip(
                                    label = "WM Toggle",
                                    selected = wmToggleSelected,
                                    enabled = wmToggleSelected || wmPopupSelected || !atMax,
                                    onClick = { toggleNotifPill(ImageProcessor.NOTIF_ACTION_WATERMARK) }
                                )
                                if (notifTapAction == "app") {
                                    OrientationChip(
                                        label = "WM Popup",
                                        selected = wmPopupSelected,
                                        enabled = wmPopupSelected || wmToggleSelected || !atMax,
                                        onClick = { toggleNotifPill(ImageProcessor.NOTIF_ACTION_WATERMARK_POPUP) }
                                    )
                                }
                                val tsSelected = effectiveNotifActions.contains(ImageProcessor.NOTIF_ACTION_TIMESTAMP)
                                OrientationChip(
                                    label = "Timestamp",
                                    selected = tsSelected,
                                    enabled = tsSelected || !atMax,
                                    onClick = { toggleNotifPill(ImageProcessor.NOTIF_ACTION_TIMESTAMP) }
                                )
                                val exitSelected = effectiveNotifActions.contains(ImageProcessor.NOTIF_ACTION_EXIT)
                                OrientationChip(
                                    label = "Exit",
                                    selected = exitSelected,
                                    enabled = exitSelected || !atMax,
                                    onClick = { toggleNotifPill(ImageProcessor.NOTIF_ACTION_EXIT) }
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            OutlinedButton(
                                onClick = {
                                    val sbm = context.getSystemService(StatusBarManager::class.java)
                                    sbm?.requestAddTileService(
                                        ComponentName(context, ScreenshotTileService::class.java),
                                        "Screenshot CWM",
                                        Icon.createWithResource(context, R.drawable.ic_stat_cwm),
                                        ContextCompat.getMainExecutor(context)
                                    ) { result ->
                                        val msg = when (result) {
                                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> {
                                                prefs.edit().putBoolean("qs_tile_added", true).apply()
                                                qsTileAdded = true
                                                "Quick Settings tile added"
                                            }
                                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> {
                                                prefs.edit().putBoolean("qs_tile_added", true).apply()
                                                qsTileAdded = true
                                                "Quick Settings tile is already added"
                                            }
                                            else -> null
                                        }
                                        if (msg != null) {
                                            showFeedback(msg)
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (qsTileAdded) "Quick Settings Tile Added" else "Add Quick Settings Tile"
                                )
                            }
                        } else {
                            Text(
                                text = "Add the Screenshot CWM tile from your Quick Settings edit menu.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandCustomScreen = !expandCustomScreen }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Set Custom Screen Size",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        if (!expandCustomScreen) {
                            Text(
                                text = if (hasUnsavedScreen) "Unsaved · ${screenSummary}" else screenSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (hasUnsavedScreen) FontWeight.Medium else FontWeight.Normal,
                                color = if (hasUnsavedScreen) unsavedNoteColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    ExpandChevron(expanded = expandCustomScreen)
                }

                AnimatedVisibility(
                    visible = expandCustomScreen,
                    enter = appExpandTransition(180),
                    exit = appCollapseTransition(140)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Captures smaller than this skip cropping; fullscreen & long captures crop.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                refWInput = detectedScreenW.toString()
                                refHInput = detectedScreenH.toString()
                                savedRefW = detectedScreenW
                                savedRefH = detectedScreenH
                                prefs.edit()
                                    .putInt("ref_screen_w", detectedScreenW)
                                    .putInt("ref_screen_h", detectedScreenH)
                                    .apply()
                                showFeedback("Reset to detected size")
                            }) {
                                Text("Auto (${detectedScreenW}×${detectedScreenH})")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NumberTextField(
                                value = refWInput,
                                onValueChange = { refWInput = it },
                                label = "Width (px)",
                                modifier = Modifier.weight(1f)
                            )
                            NumberTextField(
                                value = refHInput,
                                onValueChange = { refHInput = it },
                                label = "Height (px)",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        AnimatedVisibility(
                            visible = hasUnsavedScreen,
                            enter = appExpandTransition(160),
                            exit = appCollapseTransition(130)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Unsaved screen size",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = unsavedNoteColor,
                                        modifier = Modifier.weight(1f).padding(end = 10.dp)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TextButton(
                                            onClick = {
                                                refWInput = savedRefW.toString()
                                                refHInput = savedRefH.toString()
                                            }
                                        ) {
                                            Text(
                                                text = "Discard",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(
                                            colors = saveButtonColors(hasUnsavedScreen),
                                            onClick = {
                                                val rwVal = refWInput.toIntOrNull()?.takeIf { it > 0 }
                                                val rhVal = refHInput.toIntOrNull()?.takeIf { it > 0 }
                                                if (rwVal == null || rhVal == null) {
                                                    showFeedback("Enter valid screen width and height (>= 1)")
                                                } else {
                                                    savedRefW = rwVal
                                                    savedRefH = rhVal
                                                    prefs.edit()
                                                        .putInt("ref_screen_w", rwVal)
                                                        .putInt("ref_screen_h", rhVal)
                                                        .apply()
                                                    showFeedback("Screen size saved")
                                                }
                                            }
                                        ) {
                                            Text("Save")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.84f))
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Screenshot CWM",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = {
                        infoSection = "info"
                        showInfoDialog = true
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .border(
                                width = 1.5.dp,
                                color = LocalContentColor.current,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "i",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f))
        }

        val monitorReady = folderUriStr != null && hasPermissions
        val hasSavedWatermark =
            (savedWmMode == "image" && hasImageWatermark) ||
            (savedWmMode == "text" && savedTextWm.hasText)
        val hasProcessingSetup =
            savedPortrait.hasAny || savedLandscape.hasAny || hasSavedWatermark || savedAddTimestamp

        fun startWatcherIfReady(setupReady: Boolean) {
            if (!monitorReady) {
                showFeedback("Grant permissions and select your Screenshots folder first")
            } else if (!setupReady) {
                showFeedback("Set at least one trim value, watermark, or timestamp first")
            } else {
                val intent = Intent(context, ScreenshotWatcherService::class.java).apply {
                    action = ScreenshotWatcherService.ACTION_START_AUTO_EDIT
                }
                try {
                    ContextCompat.startForegroundService(context, intent)
                } catch (_: Exception) {
                    showFeedback("Could not start Auto-Edit. Try again or check Battery settings.", longDuration = true)
                }
            }
        }

        fun saveAllAndStart() {
            val nextPortrait = portraitInputs.toTrimInsets()
            val nextLandscape = landscapeInputs.toTrimInsets()
            if (nextPortrait == null || nextLandscape == null) {
                showFeedback("Enter valid trim values (>= 0)")
                return
            }
            if (missingWmAsset) {
                showFeedback(missingWmAssetMessage)
                return
            }
            val needImageCustom = imagePosition == "custom" && (wmMode == "image" || hasUnsavedImagePos)
            val nextImageX = if (needImageCustom) {
                imageXInput.toIntOrNull()?.takeIf { it >= 0 } ?: run {
                    showFeedback("Enter valid Image X and Y (>= 0)")
                    return
                }
            } else {
                savedImagePlacement.x
            }
            val nextImageY = if (needImageCustom) {
                imageYInput.toIntOrNull()?.takeIf { it >= 0 } ?: run {
                    showFeedback("Enter valid Image X and Y (>= 0)")
                    return
                }
            } else {
                savedImagePlacement.y
            }
            val needTextCustom = textPosition == "custom" && ((wmMode == "text" && savedTextWm.layout == "single") || hasUnsavedTextPos)
            val nextTextX = if (needTextCustom) {
                textXInput.toIntOrNull()?.takeIf { it >= 0 } ?: run {
                    showFeedback("Enter valid Text X and Y (>= 0)")
                    return
                }
            } else {
                savedTextPlacement.x
            }
            val nextTextY = if (needTextCustom) {
                textYInput.toIntOrNull()?.takeIf { it >= 0 } ?: run {
                    showFeedback("Enter valid Text X and Y (>= 0)")
                    return
                }
            } else {
                savedTextPlacement.y
            }
            val rwVal = refWInput.toIntOrNull()?.takeIf { it > 0 } ?: run {
                showFeedback("Enter valid screen width and height (>= 1)")
                return
            }
            val rhVal = refHInput.toIntOrNull()?.takeIf { it > 0 } ?: run {
                showFeedback("Enter valid screen width and height (>= 1)")
                return
            }
            val marginVal = wmMarginInput.toIntOrNull()?.takeIf { it >= 0 } ?: run {
                showFeedback("Enter valid watermark margin (>= 0)")
                return
            }

            savedPortrait = nextPortrait
            savedLandscape = nextLandscape
            prefs.writeTrim("p", nextPortrait)
            prefs.writeTrim("l", nextLandscape)

            val nextImagePlacement = WatermarkPositionConfig(imagePosition, nextImageX, nextImageY)
            val nextTextPlacement = WatermarkPositionConfig(textPosition, nextTextX, nextTextY)
            savedWmMode = wmMode
            savedImagePlacement = nextImagePlacement
            savedTextPlacement = nextTextPlacement
            imageXInput = nextImageX.toString()
            imageYInput = nextImageY.toString()
            textXInput = nextTextX.toString()
            textYInput = nextTextY.toString()
            savedAddTimestamp = addTimestamp
            savedTimestampPosition = timestampPosition
            prefs.edit()
                .putString("wm_mode", wmMode)
                .putWatermarkPositionConfig("image", nextImagePlacement)
                .putWatermarkPositionConfig("text", nextTextPlacement)
                .putBoolean("add_timestamp", addTimestamp)
                .putString("timestamp_position", timestampPosition)
                .apply()

            savedWmMargin = marginVal
            wmMarginInput = marginVal.toString()
            savedRefW = rwVal
            savedRefH = rhVal
            prefs.edit()
                .putInt("wm_margin", marginVal)
                .putInt("ref_screen_w", rwVal)
                .putInt("ref_screen_h", rhVal)
                .apply()

            val nextHasWm =
                (wmMode == "image" && hasImageWatermark) ||
                (wmMode == "text" && savedTextWm.hasText)
            val nextSetupReady =
                nextPortrait.hasAny || nextLandscape.hasAny || nextHasWm || addTimestamp
            startWatcherIfReady(nextSetupReady)
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 74.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = MaterialTheme.shapes.medium,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                actionColor = MaterialTheme.colorScheme.primary
            )
        }

        val pillBgColor by animateColorAsState(
            targetValue = if (isServiceRunning) {
                AppGreen.copy(alpha = 0.80f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
            },
            animationSpec = tween(durationMillis = 220),
            label = "pillBg"
        )
        val pillBorderColor by animateColorAsState(
            targetValue = if (isServiceRunning) {
                Color(0xFF64C78F).copy(alpha = 0.85f)
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            },
            animationSpec = tween(durationMillis = 220),
            label = "pillBorder"
        )
        val pillTextColor by animateColorAsState(
            targetValue = if (isServiceRunning) {
                Color.White
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            animationSpec = tween(durationMillis = 200),
            label = "pillText"
        )

        Surface(
            onClick = {
                if (isServiceRunning) {
                    context.stopService(Intent(context, ScreenshotWatcherService::class.java))
                } else if (hasAnyUnsaved) {
                    showUnsavedStartDialog = true
                } else {
                    startWatcherIfReady(hasProcessingSetup)
                }
            },
            shape = RoundedCornerShape(25.dp),
            color = pillBgColor,
            border = BorderStroke(1.2.dp, pillBorderColor),
            shadowElevation = 0.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
                .fillMaxWidth(0.76f)
                .height(50.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = if (isServiceRunning) "Auto-Edit Active" else "Start Auto-Edit",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = pillTextColor
                )
            }
        }

        if (showUnsavedStartDialog) {
            UnsavedChangesDialog(
                unsavedSections = unsavedSections,
                onSaveAndStart = {
                    showUnsavedStartDialog = false
                    saveAllAndStart()
                },
                onDiscardAndStart = {
                    showUnsavedStartDialog = false
                    portraitInputs = TrimFieldInputs.from(savedPortrait)
                    landscapeInputs = TrimFieldInputs.from(savedLandscape)
                    wmMode = savedWmMode
                    imagePosition = savedImagePlacement.position
                    imageXInput = savedImagePlacement.x.toString()
                    imageYInput = savedImagePlacement.y.toString()
                    textPosition = savedTextPlacement.position
                    textXInput = savedTextPlacement.x.toString()
                    textYInput = savedTextPlacement.y.toString()
                    addTimestamp = savedAddTimestamp
                    timestampPosition = savedTimestampPosition
                    wmMarginInput = savedWmMargin.toString()
                    refWInput = savedRefW.toString()
                    refHInput = savedRefH.toString()
                    startWatcherIfReady(hasProcessingSetup)
                },
                onDismiss = { showUnsavedStartDialog = false }
            )
        }
    }

    if (showInfoDialog) {
        InfoDialog(
            appVersionName = appVersionName,
            section = infoSection,
            onToggleSection = { infoSection = if (infoSection == "info") "instructions" else "info" },
            onDismiss = { showInfoDialog = false }
        )
    }

    if (showClearWatermarkDialog) {
        val clearTargetName = if (wmMode == "text") {
            "\"${savedTextWm.text.trim()}\""
        } else {
            watermarkName ?: "watermark.png"
        }
        ClearWatermarkDialog(
            watermarkName = clearTargetName,
            onConfirm = {
                if (wmMode == "text") {
                    savedTextWm = TextWatermarkConfig()
                    prefs.writeTextWatermark(savedTextWm)
                } else {
                    if (watermarkFile.exists()) watermarkFile.delete()
                    prefs.edit().remove("watermark_name").apply()
                    hasImageWatermark = false
                    watermarkPreview = null
                    watermarkName = null
                }
                wmMode = "none"
                savedWmMode = "none"
                prefs.edit().putString("wm_mode", "none").apply()
                showClearWatermarkDialog = false
                ImageProcessor.requestQuickTileUpdate(context)
                showFeedback("Watermark cleared")
            },
            onDismiss = { showClearWatermarkDialog = false }
        )
    }

    if (showTextWatermarkDialog) {
        TextWatermarkDialog(
            initialConfig = savedTextWm,
            hasSavedText = savedTextWm.hasText,
            onSave = { nextConfig ->
                savedTextWm = nextConfig
                prefs.writeTextWatermark(nextConfig)
                wmMode = "text"
                savedWmMode = "text"
                prefs.edit().putString("wm_mode", "text").apply()
                showTextWatermarkDialog = false
                showFeedback("Text watermark saved")
            },
            onClear = {
                showTextWatermarkDialog = false
                wmMode = "text"
                showClearWatermarkDialog = true
            },
            onDismiss = { showTextWatermarkDialog = false }
        )
    }

    if (showEnlargedPreview) {
        EnlargedPreviewDialog(
            previewBitmap = previewBitmap,
            previewW = previewW,
            previewH = previewH,
            cropPlan = previewCropPlan,
            trimRightPx = activePreviewTrim.right,
            trimBottomPx = activePreviewTrim.bottom,
            watermarkMode = wmMode,
            hasWatermark = hasImageWatermark,
            watermarkPreview = watermarkPreview,
            watermarkPosition = activeWatermarkPosition,
            watermarkX = watermarkX,
            watermarkY = watermarkY,
            textWatermark = savedTextWm,
            watermarkMargin = watermarkMargin,
            addTimestamp = addTimestamp,
            timestampPosition = timestampPosition,
            onDismiss = { showEnlargedPreview = false }
        )
    }
}

@Composable
private fun saveButtonColors(unsaved: Boolean) = if (unsaved) {
    ButtonDefaults.buttonColors(
        containerColor = AppGreen,
        contentColor = Color.White
    )
} else {
    ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    )
}

@Composable
private fun NumberTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

@Composable
private fun OrientationChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    showCheckmark: Boolean = true,
    onClick: () -> Unit
) {
    val colors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        labelColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = AppGreen.copy(alpha = 0.72f),
        selectedLabelColor = Color.White,
        selectedLeadingIconColor = Color.White,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        disabledLabelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    )
    val chipBorderColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            selected -> Color(0xFF64C78F).copy(alpha = 0.85f)
            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
        },
        animationSpec = tween(durationMillis = 180),
        label = "chipBorder"
    )
    FilterChip(
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected && showCheckmark) {
            {
                Canvas(modifier = Modifier.size(18.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.18f, size.height * 0.52f)
                        lineTo(size.width * 0.42f, size.height * 0.76f)
                        lineTo(size.width * 0.84f, size.height * 0.28f)
                    }
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(
                            width = 1.9.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        } else {
            null
        },
        modifier = Modifier.height(32.dp),
        shape = RoundedCornerShape(14.dp),
        colors = colors,
        border = BorderStroke(1.2.dp, chipBorderColor)
    )
}

private fun extractBaseFileName(raw: String?): String =
    (raw ?: "watermark.png")
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .substringAfterLast(':')
        .ifBlank { "watermark.png" }

private fun formatFolderLabel(uriStr: String): String {
    return Uri.decode(uriStr).substringAfterLast(':').ifBlank { uriStr.takeLast(28) }
}

private fun deriveFolderInitialUri(context: Context, fileUri: Uri): Uri? {
    return try {
        if (
            fileUri.authority == "com.android.externalstorage.documents" &&
            DocumentsContract.isDocumentUri(context, fileUri)
        ) {
            val docId = DocumentsContract.getDocumentId(fileUri)
            if (docId.contains("/")) {
                val parentDocId = docId.substringBeforeLast("/")
                return DocumentsContract.buildDocumentUri(fileUri.authority, parentDocId)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && fileUri.authority == MediaStore.AUTHORITY) {
            context.contentResolver.query(
                fileUri,
                arrayOf(MediaStore.MediaColumns.RELATIVE_PATH),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                    val relPath = if (idx >= 0) cursor.getString(idx)?.trim('/') else null
                    if (!relPath.isNullOrBlank()) {
                        return DocumentsContract.buildDocumentUri(
                            "com.android.externalstorage.documents",
                            "primary:${relPath}"
                        )
                    }
                }
            }
        }

        defaultScreenshotsFolderUri()
    } catch (_: Exception) {
        defaultScreenshotsFolderUri()
    }
}

private fun defaultScreenshotsFolderUri(): Uri? {
    return try {
        @Suppress("DEPRECATION")
        val dcimScreenshots = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
            "Screenshots"
        )
        val fallbackPath = if (dcimScreenshots.isDirectory) "DCIM/Screenshots" else "Pictures/Screenshots"
        DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents",
            "primary:${fallbackPath}"
        )
    } catch (_: Exception) {
        null
    }
}

private fun createImagePickerIntent(title: String): Intent {
    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
        type = "image/*"
        addCategory(Intent.CATEGORY_OPENABLE)
    }
    return Intent.createChooser(intent, title)
}

private fun importPickedImage(context: Context, uri: Uri, destFile: File): ImageBitmap? {
    val tempFile = File(context.cacheDir, "pick_${destFile.name}")
    context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(tempFile).use { output -> input.copyTo(output) }
    } ?: return null
    val bmp = loadBitmap(tempFile)
    if (bmp == null) {
        tempFile.delete()
        return null
    }
    if (destFile.exists()) destFile.delete()
    if (!tempFile.renameTo(destFile)) {
        tempFile.copyTo(destFile, overwrite = true)
        tempFile.delete()
    }
    return bmp
}

private fun loadBitmap(file: File): ImageBitmap? {
    if (!file.exists()) return null
    return try {
        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

private fun resolveDisplayName(context: Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx)
        }
    }
    return null
}

private fun checkPermissions(context: Context): Boolean {
    val readPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    val notificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    return readPermission && notificationPermission
}

private fun getAppVersionName(context: Context): String {
    return try {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        packageInfo.versionName ?: "1.0"
    } catch (_: Exception) {
        "1.0"
    }
}
