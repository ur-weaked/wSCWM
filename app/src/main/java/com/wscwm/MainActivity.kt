package com.wscwm

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.DisplayMetrics
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

private val AppGreen = Color(0xFF348658)

private val AppDarkColorScheme = darkColorScheme(
    primary = AppGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF205437),
    onPrimaryContainer = Color(0xFFD5F5E3),
    secondary = Color(0xFF4BA372),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF255F3E),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF53B07B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF1D4D32),
    onTertiaryContainer = Color(0xFFD5F5E3),
    background = Color(0xFF0B110E),
    onBackground = Color(0xFFE9F2EC),
    surface = Color(0xFF101914),
    onSurface = Color(0xFFE9F2EC),
    surfaceVariant = Color(0xFF17261E),
    onSurfaceVariant = Color(0xFFB3C7BA),
    outline = Color(0xFF3B6E52),
    outlineVariant = Color(0xFF2D5940)
)

private val AppLightColorScheme = lightColorScheme(
    primary = AppGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EFE0),
    onPrimaryContainer = Color(0xFF0E3822),
    secondary = Color(0xFF276B45),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE9D8),
    onSecondaryContainer = Color(0xFF0E3822),
    tertiary = Color(0xFF348658),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD5EFE0),
    onTertiaryContainer = Color(0xFF0E3822),
    background = Color(0xFFF3F8F5),
    onBackground = Color(0xFF102017),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF102017),
    surfaceVariant = Color(0xFFE4EFE8),
    onSurfaceVariant = Color(0xFF3E5949),
    outline = Color(0xFF5D8E72),
    outlineVariant = Color(0xFF92BCA3)
)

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

@Composable
private fun CollapsibleGlassCard(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!expanded) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val chevronColor = MaterialTheme.colorScheme.onSurfaceVariant
                Canvas(modifier = Modifier.size(20.dp)) {
                    val strokePx = 2.2.dp.toPx()
                    val leftX = size.width * 0.22f
                    val midX = size.width * 0.5f
                    val rightX = size.width * 0.78f
                    val topY = size.height * 0.34f
                    val bottomY = size.height * 0.66f
                    val path = Path().apply {
                        if (expanded) {
                            // Crisp ^ chevron when expanded
                            moveTo(leftX, bottomY)
                            lineTo(midX, topY)
                            lineTo(rightX, bottomY)
                        } else {
                            // Crisp v chevron when collapsed
                            moveTo(leftX, topY)
                            lineTo(midX, bottomY)
                            lineTo(rightX, topY)
                        }
                    }
                    drawPath(
                        path = path,
                        color = chevronColor,
                        style = Stroke(
                            width = strokePx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        content = content
                    )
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
    val (detectedScreenW, detectedScreenH) = remember { getDeviceScreenDimensions(context) }
    val appVersionName = remember { getAppVersionName(context) }

    var showInfoDialog by remember { mutableStateOf(false) }
    var infoSection by remember { mutableStateOf("info") }
    var showClearWatermarkDialog by remember { mutableStateOf(false) }
    var showEnlargedPreview by remember { mutableStateOf(false) }

    var expandFolder by remember { mutableStateOf(false) }
    var expandScreen by remember { mutableStateOf(false) }
    var expandTrim by remember { mutableStateOf(true) }
    var expandWatermark by remember { mutableStateOf(false) }
    var wmDropdownExpanded by remember { mutableStateOf(false) }

    var folderUriStr by remember { mutableStateOf(prefs.getString("tree_uri", null)) }
    val previewFile = remember { File(context.filesDir, "preview_screenshot.png") }
    var previewBitmap by remember { mutableStateOf(loadBitmap(previewFile)) }
    var previewSize by remember {
        mutableStateOf(
            previewBitmap?.let { it.width to it.height }
        )
    }

    var savedRefW by remember { mutableStateOf(prefs.getInt("ref_screen_w", detectedScreenW)) }
    var savedRefH by remember { mutableStateOf(prefs.getInt("ref_screen_h", detectedScreenH)) }
    var refWInput by remember { mutableStateOf(savedRefW.toString()) }
    var refHInput by remember { mutableStateOf(savedRefH.toString()) }

    var editingOrientation by remember { mutableStateOf("portrait") }

    var savedPTop by remember { mutableStateOf(prefs.getInt("p_trim_top", 0)) }
    var savedPLeft by remember { mutableStateOf(prefs.getInt("p_trim_left", 0)) }
    var savedPRight by remember { mutableStateOf(prefs.getInt("p_trim_right", 0)) }
    var savedPBottom by remember { mutableStateOf(prefs.getInt("p_trim_bottom", 0)) }

    var savedLTop by remember { mutableStateOf(prefs.getInt("l_trim_top", 0)) }
    var savedLLeft by remember { mutableStateOf(prefs.getInt("l_trim_left", 0)) }
    var savedLRight by remember { mutableStateOf(prefs.getInt("l_trim_right", 0)) }
    var savedLBottom by remember { mutableStateOf(prefs.getInt("l_trim_bottom", 0)) }

    var pTop by remember { mutableStateOf(savedPTop.toString()) }
    var pLeft by remember { mutableStateOf(savedPLeft.toString()) }
    var pRight by remember { mutableStateOf(savedPRight.toString()) }
    var pBottom by remember { mutableStateOf(savedPBottom.toString()) }

    var lTop by remember { mutableStateOf(savedLTop.toString()) }
    var lLeft by remember { mutableStateOf(savedLLeft.toString()) }
    var lRight by remember { mutableStateOf(savedLRight.toString()) }
    var lBottom by remember { mutableStateOf(savedLBottom.toString()) }

    val watermarkFile = remember { File(context.filesDir, "watermark.png") }
    var hasWatermark by remember { mutableStateOf(watermarkFile.exists()) }
    var watermarkName by remember { mutableStateOf(prefs.getString("watermark_name", "watermark.png")) }
    var watermarkPreview by remember { mutableStateOf(loadBitmap(watermarkFile)) }
    var watermarkPosition by remember {
        mutableStateOf(prefs.getString("wm_position", "bottom-right") ?: "bottom-right")
    }
    var watermarkXInput by remember { mutableStateOf(prefs.getInt("wm_x", 24).toString()) }
    var watermarkYInput by remember { mutableStateOf(prefs.getInt("wm_y", 24).toString()) }

    val isServiceRunning by ScreenshotWatcherService.isRunning.collectAsState()
    var playDingOnCopy by remember { mutableStateOf(prefs.getBoolean("play_ding_on_copy", false)) }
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
            } catch (e: SecurityException) {
                Toast.makeText(context, "Failed to persist folder permissions", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val previewPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { input ->
                    FileOutputStream(previewFile).use { output -> input.copyTo(output) }
                }
                val bmp = loadBitmap(previewFile)
                previewBitmap = bmp
                previewSize = bmp?.let { img -> img.width to img.height }
                if (bmp != null) {
                    editingOrientation = if (bmp.width > bmp.height) "landscape" else "portrait"
                }
                Toast.makeText(context, "Preview loaded; now tap Use this folder", Toast.LENGTH_SHORT).show()
                folderPicker.launch(deriveFolderInitialUri(context, it))
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to load screenshot preview", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val watermarkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { input ->
                    FileOutputStream(watermarkFile).use { output -> input.copyTo(output) }
                }
                val resolvedName = resolveDisplayName(context, it) ?: "watermark.png"
                prefs.edit().putString("watermark_name", resolvedName).apply()
                watermarkName = resolvedName
                hasWatermark = true
                watermarkPreview = loadBitmap(watermarkFile)
                Toast.makeText(context, "Watermark saved: ${resolvedName}", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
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

    val activeTop = if (editingOrientation == "landscape") lTop else pTop
    val activeBottom = if (editingOrientation == "landscape") lBottom else pBottom
    val activeLeft = if (editingOrientation == "landscape") lLeft else pLeft
    val activeRight = if (editingOrientation == "landscape") lRight else pRight

    val rw = refWInput.toIntOrNull()?.coerceAtLeast(1) ?: detectedScreenW
    val rh = refHInput.toIntOrNull()?.coerceAtLeast(1) ?: detectedScreenH
    val minSide = min(rw, rh)
    val maxSide = max(rw, rh)
    val fallbackW = if (editingOrientation == "landscape") maxSide else minSide
    val fallbackH = if (editingOrientation == "landscape") minSide else maxSide
    val previewW = previewSize?.first ?: fallbackW
    val previewH = previewSize?.second ?: fallbackH
    val previewIsLandscape = previewW > previewH
    val expectedPreviewW = if (previewIsLandscape) maxSide else minSide
    val expectedPreviewH = if (previewIsLandscape) minSide else maxSide
    val isPreviewBypassed = previewW < expectedPreviewW || previewH < expectedPreviewH

    val trimT = (activeTop.toIntOrNull() ?: 0).coerceAtLeast(0)
    val trimL = (activeLeft.toIntOrNull() ?: 0).coerceAtLeast(0)
    val trimR = (activeRight.toIntOrNull() ?: 0).coerceAtLeast(0)
    val trimB = (activeBottom.toIntOrNull() ?: 0).coerceAtLeast(0)

    val safeLeftPx = if (isPreviewBypassed) 0 else trimL.coerceIn(0, (previewW - 1).coerceAtLeast(0))
    val safeTopPx = if (isPreviewBypassed) 0 else trimT.coerceIn(0, (previewH - 1).coerceAtLeast(0))
    val maxTrimW = (previewW - safeLeftPx).coerceAtLeast(1)
    val maxTrimH = (previewH - safeTopPx).coerceAtLeast(1)
    val actualKeptW = if (isPreviewBypassed) previewW else (previewW - safeLeftPx - trimR).coerceIn(1, maxTrimW)
    val actualKeptH = if (isPreviewBypassed) previewH else (previewH - safeTopPx - trimB).coerceIn(1, maxTrimH)

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = Modifier.fillMaxSize()) {
        // Scrollable workspace content passing smoothly behind edge-to-edge top glass bar & floating bottom pill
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

            // Preview card pinned at top
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
            ) {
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
                            text = if (isPreviewBypassed) {
                                "Crop bypassed"
                            } else {
                                "Output ${actualKeptW}×${actualKeptH} px"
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
                            safeTopPx = safeTopPx,
                            safeLeftPx = safeLeftPx,
                            trimR = trimR,
                            trimB = trimB,
                            actualKeptW = actualKeptW,
                            actualKeptH = actualKeptH,
                            isPreviewBypassed = isPreviewBypassed,
                            hasWatermark = hasWatermark,
                            watermarkPreview = watermarkPreview,
                            watermarkPosition = watermarkPosition,
                            watermarkXInput = watermarkXInput,
                            watermarkYInput = watermarkYInput,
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

            // 1. Screenshot Folder (Collapsible, clean decoded name without dimensions)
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
                    Button(onClick = { previewPicker.launch(arrayOf("image/*")) }) {
                        Text("Select Screenshot & Folder")
                    }
                    TextButton(onClick = { folderPicker.launch(null) }) {
                        Text("Folder Only")
                    }
                }
            }

            // 2. Device Screen Size (Collapsible)
            val isAutoScreen = savedRefW == detectedScreenW && savedRefH == detectedScreenH
            val screenSummary = "${savedRefW} × ${savedRefH} px (${if (isAutoScreen) "Auto" else "Custom"})"
            CollapsibleGlassCard(
                title = "Device Screen Size",
                summary = screenSummary,
                expanded = expandScreen,
                onToggle = { expandScreen = !expandScreen }
            ) {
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
                    OutlinedTextField(
                        value = refWInput,
                        onValueChange = { refWInput = it },
                        label = { Text("Width (px)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = refHInput,
                        onValueChange = { refHInput = it },
                        label = { Text("Height (px)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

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
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Save Size")
                }
            }

            // 3. Crop Trim (4 Edges) (Collapsible)
            val trimSummary = "P ${savedPTop}/${savedPLeft}/${savedPRight}/${savedPBottom} · L ${savedLTop}/${savedLLeft}/${savedLRight}/${savedLBottom}"
            CollapsibleGlassCard(
                title = "Crop Trim (4 Edges)",
                summary = trimSummary,
                expanded = expandTrim,
                onToggle = { expandTrim = !expandTrim }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isPortrait = editingOrientation == "portrait"
                    val isLandscape = editingOrientation == "landscape"
                    val orientationChipColors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = AppGreen.copy(alpha = 0.72f),
                        selectedLabelColor = Color.White
                    )
                    FilterChip(
                        selected = isPortrait,
                        onClick = { editingOrientation = "portrait" },
                        label = { Text("Portrait") },
                        shape = RoundedCornerShape(14.dp),
                        colors = orientationChipColors,
                        border = BorderStroke(
                            1.2.dp,
                            if (isPortrait) {
                                Color(0xFF64C78F).copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
                            }
                        )
                    )
                    FilterChip(
                        selected = isLandscape,
                        onClick = { editingOrientation = "landscape" },
                        label = { Text("Landscape") },
                        shape = RoundedCornerShape(14.dp),
                        colors = orientationChipColors,
                        border = BorderStroke(
                            1.2.dp,
                            if (isLandscape) {
                                Color(0xFF64C78F).copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
                            }
                        )
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = activeTop,
                        onValueChange = { v -> if (editingOrientation == "landscape") lTop = v else pTop = v },
                        label = { Text("Top (px)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = activeBottom,
                        onValueChange = { v -> if (editingOrientation == "landscape") lBottom = v else pBottom = v },
                        label = { Text("Bottom (px)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = activeLeft,
                        onValueChange = { v -> if (editingOrientation == "landscape") lLeft = v else pLeft = v },
                        label = { Text("Left (px)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = activeRight,
                        onValueChange = { v -> if (editingOrientation == "landscape") lRight = v else pRight = v },
                        label = { Text("Right (px)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        val pt = pTop.toIntOrNull()?.takeIf { it >= 0 }
                        val pl = pLeft.toIntOrNull()?.takeIf { it >= 0 }
                        val pr = pRight.toIntOrNull()?.takeIf { it >= 0 }
                        val pb = pBottom.toIntOrNull()?.takeIf { it >= 0 }
                        val lt = lTop.toIntOrNull()?.takeIf { it >= 0 }
                        val ll = lLeft.toIntOrNull()?.takeIf { it >= 0 }
                        val lr = lRight.toIntOrNull()?.takeIf { it >= 0 }
                        val lb = lBottom.toIntOrNull()?.takeIf { it >= 0 }
                        if (pt == null || pl == null || pr == null || pb == null ||
                            lt == null || ll == null || lr == null || lb == null
                        ) {
                            Toast.makeText(context, "Enter valid trim values (>= 0)", Toast.LENGTH_SHORT).show()
                        } else {
                            savedPTop = pt
                            savedPLeft = pl
                            savedPRight = pr
                            savedPBottom = pb
                            savedLTop = lt
                            savedLLeft = ll
                            savedLRight = lr
                            savedLBottom = lb
                            prefs.edit()
                                .putInt("p_trim_top", pt)
                                .putInt("p_trim_left", pl)
                                .putInt("p_trim_right", pr)
                                .putInt("p_trim_bottom", pb)
                                .putInt("l_trim_top", lt)
                                .putInt("l_trim_left", ll)
                                .putInt("l_trim_right", lr)
                                .putInt("l_trim_bottom", lb)
                                .apply()
                            Toast.makeText(context, "Trim settings saved", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Save Trim")
                }
            }

            // 4. Watermark (.PNG) & Position Dropdown (Collapsible)
            val watermarkSummary = if (hasWatermark) {
                "${watermarkName ?: "watermark.png"} · ${selectedPositionLabel}"
            } else {
                "None (crops only)"
            }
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
                    Button(onClick = { watermarkPicker.launch(arrayOf("image/png")) }) {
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
                                    prefs.edit().putString("wm_position", id).apply()
                                    wmDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                if (watermarkPosition == "custom") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = watermarkXInput,
                            onValueChange = {
                                watermarkXInput = it
                                it.toIntOrNull()?.let { x ->
                                    if (x >= 0) prefs.edit().putInt("wm_x", x).apply()
                                }
                            },
                            label = { Text("Watermark X") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = watermarkYInput,
                            onValueChange = {
                                watermarkYInput = it
                                it.toIntOrNull()?.let { y ->
                                    if (y >= 0) prefs.edit().putInt("wm_y", y).apply()
                                }
                            },
                            label = { Text("Watermark Y") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 5. Copy Sound Checkbox
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val next = !playDingOnCopy
                            playDingOnCopy = next
                            prefs.edit().putBoolean("play_ding_on_copy", next).apply()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Play a sound after image is copied",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Checkbox(
                        checked = playDingOnCopy,
                        onCheckedChange = { next ->
                            playDingOnCopy = next
                            prefs.edit().putBoolean("play_ding_on_copy", next).apply()
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = AppGreen,
                            checkmarkColor = Color.White,
                            uncheckedColor = MaterialTheme.colorScheme.outline
                        )
                    )
                }
            }
        }

        // Compact 48.dp Glass Top Bar extending smoothly under the status bar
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

        // Persistent Floating Patch-Style Bottom Monitor Pill (shorter width & translucent in both states)
        val monitorReady = folderUriStr != null && hasPermissions
        val hasAnySavedTrim =
            savedPTop > 0 || savedPLeft > 0 || savedPRight > 0 || savedPBottom > 0 ||
                savedLTop > 0 || savedLLeft > 0 || savedLRight > 0 || savedLBottom > 0
        val hasProcessingSetup = hasAnySavedTrim || hasWatermark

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
                        "Set at least one trim value (and Save Trim) or add a watermark first",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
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
                    text = if (isServiceRunning) "Background Monitor Active" else "Start Background Monitor",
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
        Dialog(onDismissRequest = { showInfoDialog = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (infoSection == "info") "Screenshot CWM" else "Instructions for Use",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (infoSection == "info") {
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
                                text = "Open-source, 100% offline and no unnecessary permissions. Automatically detects and trims fullscreen & long screenshots, applies an optional PNG watermark, and copies the image to your clipboard.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 300.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("1. Grant Storage & Notification permissions. Notifications keep the app active, and storage allows saving the screenshot.", style = MaterialTheme.typography.bodySmall)
                            Text("2. Select a fullscreen screenshot for the top preview, and allow access to your Screenshots folder.", style = MaterialTheme.typography.bodySmall)
                            Text("3. Confirm Device Screen Size (Auto or manual). Captures smaller than this skip cropping; fullscreen & long screenshots get cropped.", style = MaterialTheme.typography.bodySmall)
                            Text("4. Set how many pixels to trim from each side for portrait and landscape screenshots, then tap Save Trim.", style = MaterialTheme.typography.bodySmall)
                            Text("5. Optional: Select a .PNG watermark and choose its position from the dropdown.", style = MaterialTheme.typography.bodySmall)
                            Text("6. Tap Start Background Monitor at the bottom. Set App Battery Usage to Unrestricted in Android Settings so the monitor stays active.", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showInfoDialog = false },
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Close")
                        }
                        Button(
                            onClick = {
                                infoSection = if (infoSection == "info") "instructions" else "info"
                            },
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (infoSection == "info") "Instructions" else "Back")
                        }
                    }
                }
            }
        }
    }

    if (showClearWatermarkDialog) {
        Dialog(onDismissRequest = { showClearWatermarkDialog = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Clear Watermark?",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Remove ${watermarkName ?: "watermark.png"}? Screenshots will still crop and save without an overlay until you pick a new PNG.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showClearWatermarkDialog = false },
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                if (watermarkFile.exists()) watermarkFile.delete()
                                prefs.edit().remove("watermark_name").apply()
                                hasWatermark = false
                                watermarkPreview = null
                                watermarkName = null
                                showClearWatermarkDialog = false
                                Toast.makeText(context, "Watermark cleared", Toast.LENGTH_SHORT).show()
                            },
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
        }
    }

    if (showEnlargedPreview) {
        Dialog(
            onDismissRequest = { showEnlargedPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val onSurfaceColor = MaterialTheme.colorScheme.onSurface
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showEnlargedPreview = false },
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
                            safeTopPx = safeTopPx,
                            safeLeftPx = safeLeftPx,
                            trimR = trimR,
                            trimB = trimB,
                            actualKeptW = actualKeptW,
                            actualKeptH = actualKeptH,
                            isPreviewBypassed = isPreviewBypassed,
                            hasWatermark = hasWatermark,
                            watermarkPreview = watermarkPreview,
                            watermarkPosition = watermarkPosition,
                            watermarkXInput = watermarkXInput,
                            watermarkYInput = watermarkYInput,
                            cornerRadius = 16.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Surface(
                        onClick = { showEnlargedPreview = false },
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
}

@Composable
private fun PreviewCanvasBox(
    previewBitmap: ImageBitmap?,
    previewW: Int,
    previewH: Int,
    safeTopPx: Int,
    safeLeftPx: Int,
    trimR: Int,
    trimB: Int,
    actualKeptW: Int,
    actualKeptH: Int,
    isPreviewBypassed: Boolean,
    hasWatermark: Boolean,
    watermarkPreview: ImageBitmap?,
    watermarkPosition: String,
    watermarkXInput: String,
    watermarkYInput: String,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val accentColor = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
            val topPx = (safeTopPx.toFloat() / previewH) * size.height
            val leftPx = (safeLeftPx.toFloat() / previewW) * size.width
            val keptW = (actualKeptW.toFloat() / previewW) * size.width
            val keptH = (actualKeptH.toFloat() / previewH) * size.height
            val shade = Color(0x88000000)

            if (!isPreviewBypassed) {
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
            val tl = if (isPreviewBypassed || (safeTopPx == 0 && safeLeftPx == 0)) CornerRadius(rOuter) else CornerRadius.Zero
            val tr = if (isPreviewBypassed || (safeTopPx == 0 && trimR == 0)) CornerRadius(rOuter) else CornerRadius.Zero
            val br = if (isPreviewBypassed || (trimB == 0 && trimR == 0)) CornerRadius(rOuter) else CornerRadius.Zero
            val bl = if (isPreviewBypassed || (trimB == 0 && safeLeftPx == 0)) CornerRadius(rOuter) else CornerRadius.Zero
            val borderPath = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = borderLeft,
                        top = borderTop,
                        right = borderRight,
                        bottom = borderBottom,
                        topLeftCornerRadius = tl,
                        topRightCornerRadius = tr,
                        bottomRightCornerRadius = br,
                        bottomLeftCornerRadius = bl
                    )
                )
            }
            drawPath(
                path = borderPath,
                color = accentColor,
                style = Stroke(width = borderStrokePx)
            )

            val wm = watermarkPreview
            if (hasWatermark && wm != null) {
                val wmScale = min(
                    (actualKeptW * 0.30f) / wm.width.toFloat().coerceAtLeast(1f),
                    (actualKeptH * 0.30f) / wm.height.toFloat().coerceAtLeast(1f)
                ).coerceAtMost(1f)
                val scaledWmW = (wm.width * wmScale).coerceAtLeast(1f)
                val scaledWmH = (wm.height * wmScale).coerceAtLeast(1f)
                val margin = 24f
                val maxPosX = (actualKeptW - scaledWmW).coerceAtLeast(0f)
                val maxPosY = (actualKeptH - scaledWmH).coerceAtLeast(0f)
                val customX = (watermarkXInput.toIntOrNull() ?: 24).coerceAtLeast(0).toFloat()
                val customY = (watermarkYInput.toIntOrNull() ?: 24).coerceAtLeast(0).toFloat()

                val (relX, relY) = when (watermarkPosition) {
                    "top-left" -> min(margin, maxPosX) to min(margin, maxPosY)
                    "top-right" -> (actualKeptW - scaledWmW - margin).coerceAtLeast(0f) to min(margin, maxPosY)
                    "center" -> ((actualKeptW - scaledWmW) / 2f).coerceAtLeast(0f) to ((actualKeptH - scaledWmH) / 2f).coerceAtLeast(0f)
                    "bottom-left" -> min(margin, maxPosX) to (actualKeptH - scaledWmH - margin).coerceAtLeast(0f)
                    "custom" -> customX.coerceIn(0f, maxPosX) to customY.coerceIn(0f, maxPosY)
                    else -> (actualKeptW - scaledWmW - margin).coerceAtLeast(0f) to (actualKeptH - scaledWmH - margin).coerceAtLeast(0f)
                }

                val canvasScaleX = keptW / actualKeptW.toFloat()
                val canvasScaleY = keptH / actualKeptH.toFloat()
                drawImage(
                    image = wm,
                    dstOffset = IntOffset(
                        (leftPx + relX * canvasScaleX).toInt(),
                        (topPx + relY * canvasScaleY).toInt()
                    ),
                    dstSize = IntSize(
                        (scaledWmW * canvasScaleX).toInt().coerceAtLeast(1),
                        (scaledWmH * canvasScaleY).toInt().coerceAtLeast(1)
                    )
                )
            }
        }
    }
}

private fun formatFolderLabel(uriStr: String): String {
    return try {
        Uri.decode(uriStr).substringAfterLast(':').ifBlank { uriStr.takeLast(28) }
    } catch (_: Exception) {
        uriStr.takeLast(28)
    }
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
                DocumentsContract.buildDocumentUri(fileUri.authority, parentDocId)
            } else {
                null
            }
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }
}

private fun getDeviceScreenDimensions(context: Context): Pair<Int, Int> {
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
        val bounds = wm.currentWindowMetrics.bounds
        bounds.width().coerceAtLeast(1) to bounds.height().coerceAtLeast(1)
    } else {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm?.defaultDisplay?.getRealMetrics(metrics)
        val w = if (metrics.widthPixels > 0) metrics.widthPixels else context.resources.displayMetrics.widthPixels
        val h = if (metrics.heightPixels > 0) metrics.heightPixels else context.resources.displayMetrics.heightPixels
        w.coerceAtLeast(1) to h.coerceAtLeast(1)
    }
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
