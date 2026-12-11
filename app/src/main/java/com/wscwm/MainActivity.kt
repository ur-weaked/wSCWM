package com.wscwm

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

private data class TrimFieldInputs(
    val top: String,
    val left: String,
    val right: String,
    val bottom: String
) {
    fun toTrimInsets(): TrimInsets? {
        val t = top.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val l = left.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val r = right.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val b = bottom.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        return TrimInsets(t, l, r, b)
    }

    companion object {
        fun from(trim: TrimInsets) = TrimFieldInputs(
            top = trim.top.toString(),
            left = trim.left.toString(),
            right = trim.right.toString(),
            bottom = trim.bottom.toString()
        )
    }
}

class MainActivity : ComponentActivity() {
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
        setContent {
            val colorScheme = if (isSystemInDarkTheme()) AppDarkColorScheme else AppLightColorScheme

            MaterialTheme(colorScheme = colorScheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ScreenshotCropperScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenshotCropperScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_settings", Context.MODE_PRIVATE) }
    val (detectedScreenW, detectedScreenH) = remember { ImageProcessor.getDeviceScreenSize(context) }
    val appVersionName = remember { getAppVersionName(context) }

    var showInfoDialog by remember { mutableStateOf(false) }
    var infoSection by remember { mutableStateOf("info") }
    var showClearWatermarkDialog by remember { mutableStateOf(false) }
    var showEnlargedPreview by remember { mutableStateOf(false) }

    var expandFolder by remember { mutableStateOf(false) }
    var expandTrim by remember { mutableStateOf(true) }
    var expandWatermark by remember { mutableStateOf(false) }
    var expandAdvanced by remember { mutableStateOf(false) }
    var expandCustomScreen by remember { mutableStateOf(false) }
    var wmDropdownExpanded by remember { mutableStateOf(false) }

    var folderUriStr by remember { mutableStateOf(prefs.getString("tree_uri", null)) }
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
    var hasWatermark by remember { mutableStateOf(watermarkFile.exists()) }
    var watermarkName by remember { mutableStateOf(prefs.getString("watermark_name", "watermark.png")) }
    var watermarkPreview by remember { mutableStateOf(loadBitmap(watermarkFile)) }
    var savedWmPosition by remember {
        mutableStateOf(prefs.getString("wm_position", "bottom-right") ?: "bottom-right")
    }
    var savedWmX by remember { mutableStateOf(prefs.getInt("wm_x", 24).coerceAtLeast(0)) }
    var savedWmY by remember { mutableStateOf(prefs.getInt("wm_y", 24).coerceAtLeast(0)) }
    var watermarkPosition by remember { mutableStateOf(savedWmPosition) }
    var watermarkXInput by remember { mutableStateOf(savedWmX.toString()) }
    var watermarkYInput by remember { mutableStateOf(savedWmY.toString()) }
    var savedAddTimestamp by remember { mutableStateOf(prefs.getBoolean("add_timestamp", false)) }
    var savedTimestampPosition by remember {
        mutableStateOf(prefs.getString("timestamp_position", "bottom-center") ?: "bottom-center")
    }
    var addTimestamp by remember { mutableStateOf(savedAddTimestamp) }
    var timestampPosition by remember { mutableStateOf(savedTimestampPosition) }

    val isServiceRunning by ScreenshotWatcherService.isRunning.collectAsState()
    var removeWatermarkMargin by remember { mutableStateOf(prefs.getBoolean("remove_wm_margin", false)) }
    var playDingOnCopy by remember { mutableStateOf(prefs.getBoolean("play_ding_on_copy", true)) }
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
                Toast.makeText(context, "Screenshot folder saved", Toast.LENGTH_SHORT).show()
            } catch (_: SecurityException) {
                Toast.makeText(context, "Failed to persist folder permissions", Toast.LENGTH_SHORT).show()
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
                    Toast.makeText(context, "Selected file is not a valid image", Toast.LENGTH_SHORT).show()
                    return@let
                }
                previewBitmap = bmp
                previewSize = bmp.width to bmp.height
                editingOrientation = if (bmp.width > bmp.height) "landscape" else "portrait"
                if (folderUriStr == null) {
                    Toast.makeText(context, "Preview loaded; now tap Use this folder", Toast.LENGTH_SHORT).show()
                    folderPicker.launch(deriveFolderInitialUri(context, it))
                } else {
                    Toast.makeText(context, "Preview screenshot updated", Toast.LENGTH_SHORT).show()
                }
            } catch (_: Exception) {
                Toast.makeText(context, "Failed to load screenshot preview", Toast.LENGTH_SHORT).show()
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
                    Toast.makeText(context, "Selected file is not a valid image", Toast.LENGTH_SHORT).show()
                    return@let
                }
                val resolvedName = resolveDisplayName(context, it) ?: "watermark.png"
                prefs.edit().putString("watermark_name", resolvedName).apply()
                watermarkName = resolvedName
                hasWatermark = true
                watermarkPreview = bmp
                Toast.makeText(context, "Watermark saved: ${resolvedName}", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Failed to load watermark", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermissions = results.values.all { it }
        if (!hasPermissions) {
            Toast.makeText(context, "Permissions are required for auto-detection", Toast.LENGTH_LONG).show()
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
    val selectedPositionLabel = positions.firstOrNull { it.first == watermarkPosition }?.second ?: "Bottom Right"
    val savedPositionLabel = positions.firstOrNull { it.first == savedWmPosition }?.second ?: "Bottom Right"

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
    val watermarkX = watermarkXInput.toIntOrNull()?.coerceAtLeast(0) ?: savedWmX
    val watermarkY = watermarkYInput.toIntOrNull()?.coerceAtLeast(0) ?: savedWmY

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val unsavedNoteColor = if (isSystemInDarkTheme()) Color(0xFFFBBF24) else Color(0xFFB45309)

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
    val hasUnsavedTrim = activeUnsavedTrim || otherUnsavedTrim
    val trimStatusText = when {
        activeUnsavedTrim -> "Unsaved ${editingOrientation} trim"
        otherUnsavedTrim -> "Unsaved ${if (isEditingLandscape) "portrait" else "landscape"} trim"
        else -> "Saved (${editingOrientation})"
    }

    val hasUnsavedWmCustom = watermarkPosition == "custom" && (
        watermarkXInput.toIntOrNull() != savedWmX ||
        watermarkYInput.toIntOrNull() != savedWmY
    )
    val hasUnsavedTsPos = (addTimestamp || savedAddTimestamp) && timestampPosition != savedTimestampPosition
    val hasUnsavedWatermark =
        watermarkPosition != savedWmPosition ||
        hasUnsavedWmCustom ||
        addTimestamp != savedAddTimestamp ||
        hasUnsavedTsPos
    val watermarkStatusText = if (hasUnsavedWatermark) {
        "Unsaved watermark settings"
    } else {
        buildString {
            append("Saved: ")
            append(savedPositionLabel)
            if (savedAddTimestamp) {
                append(" · Timestamp")
            }
        }
    }

    val hasUnsavedScreen = refWInput.toIntOrNull() != savedRefW || refHInput.toIntOrNull() != savedRefH
    val screenStatusText = if (hasUnsavedScreen) {
        "Unsaved screen size"
    } else {
        "Saved: ${savedRefW} × ${savedRefH} px"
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
                            style = MaterialTheme.typography.bodyMedium,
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
                            style = MaterialTheme.typography.bodySmall,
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
                            hasWatermark = hasWatermark,
                            watermarkPreview = watermarkPreview,
                            watermarkPosition = watermarkPosition,
                            watermarkX = watermarkX,
                            watermarkY = watermarkY,
                            removeWatermarkMargin = removeWatermarkMargin,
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
                    style = MaterialTheme.typography.bodySmall,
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

            val trimSummary = "P ${savedPortrait.top}/${savedPortrait.left}/${savedPortrait.right}/${savedPortrait.bottom} · L ${savedLandscape.top}/${savedLandscape.left}/${savedLandscape.right}/${savedLandscape.bottom}"
            CollapsibleGlassCard(
                title = "Crop Trim (4 Edges)",
                summary = trimSummary,
                expanded = expandTrim,
                onToggle = { expandTrim = !expandTrim }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrientationChip(
                        label = "Portrait",
                        selected = !isEditingLandscape,
                        onClick = { editingOrientation = "portrait" }
                    )
                    OrientationChip(
                        label = "Landscape",
                        selected = isEditingLandscape,
                        onClick = { editingOrientation = "landscape" }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberTextField(
                        value = activeInputs.top,
                        onValueChange = { updateActiveInputs(activeInputs.copy(top = it)) },
                        label = "Top (px)",
                        modifier = Modifier.weight(1f)
                    )
                    NumberTextField(
                        value = activeInputs.bottom,
                        onValueChange = { updateActiveInputs(activeInputs.copy(bottom = it)) },
                        label = "Bottom (px)",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberTextField(
                        value = activeInputs.left,
                        onValueChange = { updateActiveInputs(activeInputs.copy(left = it)) },
                        label = "Left (px)",
                        modifier = Modifier.weight(1f)
                    )
                    NumberTextField(
                        value = activeInputs.right,
                        onValueChange = { updateActiveInputs(activeInputs.copy(right = it)) },
                        label = "Right (px)",
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = trimStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (hasUnsavedTrim) FontWeight.Medium else FontWeight.Normal,
                        color = if (hasUnsavedTrim) unsavedNoteColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(end = 10.dp)
                    )
                    Button(
                        onClick = {
                            val nextPortrait = portraitInputs.toTrimInsets()
                            val nextLandscape = landscapeInputs.toTrimInsets()
                            if (nextPortrait == null || nextLandscape == null) {
                                Toast.makeText(context, "Enter valid trim values (>= 0)", Toast.LENGTH_SHORT).show()
                            } else {
                                savedPortrait = nextPortrait
                                savedLandscape = nextLandscape
                                prefs.writeTrim("p", nextPortrait)
                                prefs.writeTrim("l", nextLandscape)
                                Toast.makeText(context, "Trim settings saved", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("Save")
                    }
                }
            }

            val savedTsLabel = if (savedTimestampPosition == "top-center") "Top Center" else "Bottom Center"
            val watermarkSummary = buildList {
                if (hasWatermark) {
                    add("${watermarkName ?: "watermark.png"} · ${savedPositionLabel}")
                }
                if (savedAddTimestamp) {
                    add("Timestamp · ${savedTsLabel}")
                }
            }.joinToString(" + ").ifEmpty { "None (crops only)" }
            CollapsibleGlassCard(
                title = "Watermark (.PNG)",
                summary = watermarkSummary,
                expanded = expandWatermark,
                onToggle = { expandWatermark = !expandWatermark }
            ) {
                if (hasWatermark) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (watermarkPreview != null) {
                            Image(
                                bitmap = watermarkPreview!!,
                                contentDescription = "Saved watermark preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(4.dp)
                            )
                        }
                        Text(
                            text = "Saved: ${watermarkName ?: "watermark.png"}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    Text(
                        text = "No watermark selected — screenshots still crop and save without an overlay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { watermarkPicker.launch(createImagePickerIntent("Select PNG Watermark")) }) {
                        Text("Select PNG Image")
                    }
                    if (hasWatermark) {
                        OutlinedButton(onClick = { showClearWatermarkDialog = true }) {
                            Text("Clear")
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = wmDropdownExpanded,
                    onExpandedChange = { wmDropdownExpanded = !wmDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedPositionLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Watermark Position") },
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
                            val isSelected = id == watermarkPosition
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
                                    watermarkPosition = id
                                    wmDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                if (watermarkPosition == "custom") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberTextField(
                            value = watermarkXInput,
                            onValueChange = { watermarkXInput = it },
                            label = "Watermark X",
                            modifier = Modifier.weight(1f)
                        )
                        NumberTextField(
                            value = watermarkYInput,
                            onValueChange = { watermarkYInput = it },
                            label = "Watermark Y",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))

                CircularToggleRow(
                    title = "Add Timestamp",
                    subtitle = "Monospace date & time (e.g. 11Dec26 09:26)",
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

                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = watermarkStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (hasUnsavedWatermark) FontWeight.Medium else FontWeight.Normal,
                        color = if (hasUnsavedWatermark) unsavedNoteColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(end = 10.dp)
                    )
                    Button(
                        onClick = {
                            if (watermarkPosition == "custom") {
                                val xVal = watermarkXInput.toIntOrNull()?.takeIf { it >= 0 }
                                val yVal = watermarkYInput.toIntOrNull()?.takeIf { it >= 0 }
                                if (xVal == null || yVal == null) {
                                    Toast.makeText(context, "Enter valid Watermark X and Y (>= 0)", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                savedWmX = xVal
                                savedWmY = yVal
                                savedWmPosition = watermarkPosition
                                savedAddTimestamp = addTimestamp
                                savedTimestampPosition = timestampPosition
                                prefs.edit()
                                    .putString("wm_position", watermarkPosition)
                                    .putInt("wm_x", xVal)
                                    .putInt("wm_y", yVal)
                                    .putBoolean("add_timestamp", addTimestamp)
                                    .putString("timestamp_position", timestampPosition)
                                    .apply()
                            } else {
                                savedWmPosition = watermarkPosition
                                savedAddTimestamp = addTimestamp
                                savedTimestampPosition = timestampPosition
                                prefs.edit()
                                    .putString("wm_position", watermarkPosition)
                                    .putBoolean("add_timestamp", addTimestamp)
                                    .putString("timestamp_position", timestampPosition)
                                    .apply()
                            }
                            Toast.makeText(context, "Watermark settings saved", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Save")
                    }
                }
            }

            val isAutoScreen = savedRefW == detectedScreenW && savedRefH == detectedScreenH
            val screenSummary = "${savedRefW} × ${savedRefH} px (${if (isAutoScreen) "Auto" else "Custom"})"
            val advancedSummary = buildString {
                if (removeWatermarkMargin) append("No corner margin · ")
                append(if (playDingOnCopy) "Sound On" else "Sound Off")
                append(" · Screen ")
                append(if (isAutoScreen) "Auto" else "Custom")
            }

            CollapsibleGlassCard(
                title = "Advanced Options",
                summary = advancedSummary,
                expanded = expandAdvanced,
                onToggle = { expandAdvanced = !expandAdvanced }
            ) {
                CircularToggleRow(
                    title = "Remove Watermark Margin",
                    subtitle = "Places corner watermarks flush against the edge",
                    checked = removeWatermarkMargin,
                    onCheckedChange = { next ->
                        removeWatermarkMargin = next
                        prefs.edit().putBoolean("remove_wm_margin", next).apply()
                    }
                )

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
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        if (!expandCustomScreen) {
                            Text(
                                text = screenSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    ExpandChevron(expanded = expandCustomScreen)
                }

                AnimatedVisibility(visible = expandCustomScreen) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Captures smaller than this skip cropping; fullscreen & long captures crop.",
                                style = MaterialTheme.typography.bodySmall,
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
                                Toast.makeText(context, "Reset to detected size", Toast.LENGTH_SHORT).show()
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = screenStatusText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (hasUnsavedScreen) FontWeight.Medium else FontWeight.Normal,
                                color = if (hasUnsavedScreen) unsavedNoteColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).padding(end = 10.dp)
                            )
                            Button(
                                onClick = {
                                    val rwVal = refWInput.toIntOrNull()?.takeIf { it > 0 }
                                    val rhVal = refHInput.toIntOrNull()?.takeIf { it > 0 }
                                    if (rwVal == null || rhVal == null) {
                                        Toast.makeText(context, "Enter valid screen width and height (>= 1)", Toast.LENGTH_SHORT).show()
                                    } else {
                                        savedRefW = rwVal
                                        savedRefH = rhVal
                                        prefs.edit()
                                            .putInt("ref_screen_w", rwVal)
                                            .putInt("ref_screen_h", rhVal)
                                            .apply()
                                        Toast.makeText(context, "Screen size saved", Toast.LENGTH_SHORT).show()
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
        val hasProcessingSetup = savedPortrait.hasAny || savedLandscape.hasAny || hasWatermark || savedAddTimestamp

        Surface(
            onClick = {
                val intent = Intent(context, ScreenshotWatcherService::class.java)
                if (isServiceRunning) {
                    context.stopService(intent)
                } else if (!monitorReady) {
                    Toast.makeText(
                        context,
                        "Grant permissions and select your Screenshots folder first",
                        Toast.LENGTH_SHORT
                    ).show()
                } else if (!hasProcessingSetup) {
                    Toast.makeText(
                        context,
                        "Set at least one trim value, watermark, or timestamp first",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    intent.action = ScreenshotWatcherService.ACTION_START_AUTO_EDIT
                    ContextCompat.startForegroundService(context, intent)
                }
            },
            shape = RoundedCornerShape(25.dp),
            color = if (isServiceRunning) {
                AppGreen.copy(alpha = 0.72f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
            },
            border = BorderStroke(
                1.2.dp,
                if (isServiceRunning) {
                    Color(0xFF64C78F).copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
                }
            ),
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
                    color = if (isServiceRunning) {
                        Color.White
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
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
        ClearWatermarkDialog(
            watermarkName = watermarkName ?: "watermark.png",
            onConfirm = {
                if (watermarkFile.exists()) watermarkFile.delete()
                prefs.edit().remove("watermark_name").apply()
                hasWatermark = false
                watermarkPreview = null
                watermarkName = null
                showClearWatermarkDialog = false
                Toast.makeText(context, "Watermark cleared", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showClearWatermarkDialog = false }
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
            hasWatermark = hasWatermark,
            watermarkPreview = watermarkPreview,
            watermarkPosition = watermarkPosition,
            watermarkX = watermarkX,
            watermarkY = watermarkY,
            removeWatermarkMargin = removeWatermarkMargin,
            addTimestamp = addTimestamp,
            timestampPosition = timestampPosition,
            onDismiss = { showEnlargedPreview = false }
        )
    }
}

@Composable
private fun NumberTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

@Composable
private fun OrientationChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        labelColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = AppGreen.copy(alpha = 0.72f),
        selectedLabelColor = Color.White
    )
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = RoundedCornerShape(14.dp),
        colors = colors,
        border = BorderStroke(
            1.2.dp,
            if (selected) Color(0xFF64C78F).copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
        )
    )
}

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
