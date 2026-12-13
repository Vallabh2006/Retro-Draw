package com.retrodraw.app.ui

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import com.retrodraw.core.model.BrushSettings
import com.retrodraw.core.model.BrushType
import com.retrodraw.core.model.DrawingTool
import com.retrodraw.core.model.ExportFormat
import com.retrodraw.core.model.ExportSettings
import com.retrodraw.core.model.LayerModel
import com.retrodraw.core.model.OnionSkinSettings
import com.retrodraw.core.model.ResolutionPreset
import java.io.File
import kotlin.math.roundToInt

@Composable
fun LayersPanel(
    layers: List<LayerModel>,
    activeLayerId: String,
    onSelectLayer: (String) -> Unit,
    onAddLayer: () -> Unit,
    onDuplicateLayer: () -> Unit,
    onDeleteLayer: () -> Unit,
    onMoveLayer: (Int) -> Unit,
    onMergeDown: () -> Unit,
    onStartResizeLayer: () -> Unit,
    onUpdateLayer: (String, (LayerModel) -> LayerModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeLayer = layers.find { it.id == activeLayerId }
    Column(modifier = modifier.padding(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Layers (${layers.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row {
                IconButton(onClick = onAddLayer, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Add, "Add Layer", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDuplicateLayer, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.ContentCopy, "Duplicate Layer", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { onMoveLayer(1) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.ArrowUpward, "Move Up", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { onMoveLayer(-1) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.ArrowDownward, "Move Down", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onMergeDown, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.MergeType, "Merge Down", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onDeleteLayer, enabled = layers.size > 1, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Delete, "Delete Layer", modifier = Modifier.size(16.dp))
                }
            }
        }

        if (activeLayer != null) {
            Text("Opacity: ${(activeLayer.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            Slider(
                value = activeLayer.opacity,
                onValueChange = { v -> onUpdateLayer(activeLayer.id) { it.copy(opacity = v) } }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = activeLayer.alphaLocked,
                        onCheckedChange = { c -> onUpdateLayer(activeLayer.id) { it.copy(alphaLocked = c) } }
                    )
                    Text("Alpha Lock", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onStartResizeLayer,
                    shape = SharpCorner,
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("Resize Layer", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(layers.reversed(), key = { it.id }) { layer ->
                val selected = layer.id == activeLayerId
                Surface(
                    shape = CrispCorner,
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alwaysVisibleFocusRing()
                        .clickable { onSelectLayer(layer.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = layer.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        Row {
                            IconButton(
                                onClick = { onUpdateLayer(layer.id) { it.copy(isVisible = !it.isVisible) } },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    if (layer.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    "Toggle Visibility",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { onUpdateLayer(layer.id) { it.copy(isLocked = !it.isLocked) } },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    if (layer.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                    "Toggle Lock",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrushSettingsPanel(
    tool: DrawingTool,
    settings: BrushSettings,
    onionSkin: OnionSkinSettings,
    snappingEnabled: Boolean,
    onUpdate: ((BrushSettings) -> BrushSettings) -> Unit,
    onUpdateOnionSkin: ((OnionSkinSettings) -> OnionSkinSettings) -> Unit,
    onToggleSnapping: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(8.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            "${tool.label} Settings",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.extendedHighlight(MaterialTheme.colorScheme.primary, active = true)
        )

        if (tool == DrawingTool.BRUSH) {
            Text("Brush Type", style = MaterialTheme.typography.labelSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BrushType.entries.forEach { bt ->
                    SegmentButton(
                        label = bt.label,
                        selected = settings.brushType == bt,
                        onClick = { onUpdate { it.copy(brushType = bt) } }
                    )
                }
            }
        }

        Text("Size: ${settings.size.roundToInt()} px", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = settings.size,
            onValueChange = { v -> onUpdate { it.copy(size = v) } },
            valueRange = 1f..120f
        )

        Text("Opacity: ${(settings.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = settings.opacity,
            onValueChange = { v -> onUpdate { it.copy(opacity = v) } }
        )

        Text("Hardness: ${(settings.hardness * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = settings.hardness,
            onValueChange = { v -> onUpdate { it.copy(hardness = v) } }
        )

        Text("Stabilizer: ${(settings.smoothing * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = settings.smoothing,
            onValueChange = { v -> onUpdate { it.copy(smoothing = v) } }
        )

        if (tool == DrawingTool.FILL_BUCKET || tool == DrawingTool.REVERSE_BUCKET) {
            Text("Fill Tolerance: ${settings.fillTolerance}", style = MaterialTheme.typography.labelSmall)
            Slider(
                value = settings.fillTolerance.toFloat(),
                onValueChange = { v -> onUpdate { it.copy(fillTolerance = v.roundToInt()) } },
                valueRange = 0f..150f
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = settings.fillAllLayers,
                    onCheckedChange = { c -> onUpdate { it.copy(fillAllLayers = c) } }
                )
                Text("Fill All Layers", style = MaterialTheme.typography.labelSmall)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = settings.pressureSensitivity,
                onCheckedChange = { c -> onUpdate { it.copy(pressureSensitivity = c) } }
            )
            Text("Stylus Pressure", style = MaterialTheme.typography.labelSmall)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = settings.stylusOnly,
                onCheckedChange = { c -> onUpdate { it.copy(stylusOnly = c) } }
            )
            Text("Stylus Only (Palm Reject)", style = MaterialTheme.typography.labelSmall)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = snappingEnabled,
                onCheckedChange = { onToggleSnapping() }
            )
            Text("Snap to Middle, Edges & Layers", style = MaterialTheme.typography.labelSmall)
        }

        Text("Onion Skin (Color-Coded Past Frames)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text("Past Frames: ${onionSkin.previousCount}", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = onionSkin.previousCount.toFloat(),
            onValueChange = { v -> onUpdateOnionSkin { it.copy(previousCount = v.roundToInt().coerceIn(1, 5)) } },
            valueRange = 1f..5f,
            steps = 3
        )
        Text("Onion Opacity: ${(onionSkin.baseOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = onionSkin.baseOpacity,
            onValueChange = { v -> onUpdateOnionSkin { it.copy(baseOpacity = v) } },
            valueRange = 0.1f..0.8f
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPanel(
    primaryColor: Int,
    secondaryColor: Int,
    recentColors: List<Int>,
    onSelectColor: (Int) -> Unit,
    onSwapColors: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var hue by remember { mutableFloatStateOf(0f) }
    var sat by remember { mutableFloatStateOf(0f) }
    var value by remember { mutableFloatStateOf(0f) }
    var hexInput by remember { mutableStateOf("000000") }

    LaunchedEffect(primaryColor) {
        val currentComputed = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
        if (currentComputed != primaryColor) {
            val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(primaryColor, it) }
            if (hsv[1] > 0.001f) hue = hsv[0]
            if (hsv[2] > 0.001f) sat = hsv[1]
            value = hsv[2]
        }
        hexInput = String.format("%06X", 0xFFFFFF and primaryColor)
    }

    fun applyHsv(h: Float, s: Float, v: Float) {
        hue = h
        sat = s
        value = v
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))
        hexInput = String.format("%06X", 0xFFFFFF and argb)
        onSelectColor(argb)
    }

    val swatches = listOf(
        0xFF000000.toInt(), 0xFF1F1F1F.toInt(), 0xFF404040.toInt(), 0xFF666666.toInt(),
        0xFF8C8C8C.toInt(), 0xFFB3B3B3.toInt(), 0xFFD9D9D9.toInt(), 0xFFFFFFFF.toInt(),
        0xFF2B2B2B.toInt(), 0xFF525252.toInt(), 0xFF7A7A7A.toInt(), 0xFFA3A3A3.toInt()
    )

    Column(
        modifier = modifier
            .padding(8.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Colour",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.extendedHighlight(MaterialTheme.colorScheme.primary, active = true)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CrispCorner)
                        .background(Color(primaryColor))
                        .border(2.dp, MaterialTheme.colorScheme.onSurface, CrispCorner)
                )
                IconButton(onClick = onSwapColors, modifier = Modifier.size(30.dp).alwaysVisibleFocusRing()) {
                    Icon(Icons.Default.SwapHoriz, "Swap Colours", modifier = Modifier.size(18.dp))
                }
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CrispCorner)
                        .background(Color(secondaryColor))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CrispCorner)
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val hueColors = remember {
                listOf(
                    Color.Red, Color.Yellow, Color.Green, Color.Cyan,
                    Color.Blue, Color.Magenta, Color.Red
                )
            }
            fun updateFromWheelOffset(pos: Offset, sizePx: Float) {
                val r = sizePx * 0.5f
                val dx = pos.x - r
                val dy = pos.y - r
                val dist = kotlin.math.hypot(dx, dy).coerceAtMost(r)
                var angleDeg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
                if (angleDeg < 0f) angleDeg += 360f
                val newSat = (dist / r).coerceIn(0f, 1f)
                val newVal = if (value < 0.05f) 1f else value
                applyHsv(angleDeg, newSat, newVal)
            }
            Canvas(
                modifier = Modifier
                    .size(148.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            updateFromWheelOffset(offset, size.width.toFloat())
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            updateFromWheelOffset(change.position, size.width.toFloat())
                        }
                    }
            ) {
                val radius = size.minDimension * 0.5f
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                drawCircle(
                    brush = Brush.sweepGradient(hueColors, center = center),
                    radius = radius,
                    center = center
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color.White.copy(alpha = 0f)),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
                if (value < 0.99f) {
                    drawCircle(
                        color = Color.Black.copy(alpha = (1f - value).coerceIn(0f, 0.92f)),
                        radius = radius,
                        center = center
                    )
                }
                drawCircle(
                    color = Color(0xFF737373),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                val rad = Math.toRadians(hue.toDouble())
                val mx = center.x + (kotlin.math.cos(rad) * sat * radius).toFloat()
                val my = center.y + (kotlin.math.sin(rad) * sat * radius).toFloat()
                drawCircle(Color.White, radius = 7.dp.toPx(), center = Offset(mx, my), style = Stroke(width = 2.dp.toPx()))
                drawCircle(Color.Black, radius = 5.dp.toPx(), center = Offset(mx, my), style = Stroke(width = 1.dp.toPx()))
            }
        }

        Text("Hue (${hue.roundToInt()}°)", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = hue,
            onValueChange = { h -> applyHsv(h, sat, value) },
            valueRange = 0f..360f
        )
        Text("Saturation (${(sat * 100).roundToInt()}%)", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = sat,
            onValueChange = { s -> applyHsv(hue, s, value) }
        )
        Text("Brightness (${(value * 100).roundToInt()}%)", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = value,
            onValueChange = { v -> applyHsv(hue, sat, v) }
        )

        OutlinedTextField(
            value = hexInput,
            onValueChange = { text ->
                val clean = text.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6)
                hexInput = clean
                if (clean.length == 6) {
                    val parsed = (0xFF000000.toInt()) or clean.toInt(16)
                    onSelectColor(parsed)
                }
            },
            label = { Text("HEX #") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Palette History (${recentColors.size})", style = MaterialTheme.typography.labelSmall)
            Text(
                text = "Clear",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .alwaysVisibleFocusRing()
                    .clickable { onClearHistory() }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            recentColors.forEach { c ->
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CrispCorner)
                        .background(Color(c))
                        .border(
                            width = if (c == primaryColor) 2.dp else 1.dp,
                            color = if (c == primaryColor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CrispCorner
                        )
                        .alwaysVisibleFocusRing()
                        .clickable { onSelectColor(c) }
                )
            }
        }

        Text("Studio Swatches", style = MaterialTheme.typography.labelSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            swatches.forEach { c ->
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CrispCorner)
                        .background(Color(c))
                        .border(
                            width = if (c == primaryColor) 2.dp else 1.dp,
                            color = if (c == primaryColor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CrispCorner
                        )
                        .alwaysVisibleFocusRing()
                        .clickable { onSelectColor(c) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportDialog(
    state: StudioUiState,
    renderPreviewFrame: (Int, Boolean) -> Bitmap,
    onDismiss: () -> Unit,
    onExport: (ExportSettings) -> Unit
) {
    val context = LocalContext.current
    var format by remember { mutableStateOf(ExportFormat.GIF) }
    var fps by remember { mutableIntStateOf(state.config.fps) }
    var transparent by remember { mutableStateOf(state.config.transparentBackground) }
    var quality by remember { mutableIntStateOf(90) }
    var showPreview by remember { mutableStateOf(true) }
    var previewFrameIdx by remember { mutableIntStateOf(state.currentFrameIndex) }
    var isPreviewPlaying by remember { mutableStateOf(false) }

    val isVideoOrAnim = format == ExportFormat.GIF || format == ExportFormat.MP4

    LaunchedEffect(isPreviewPlaying, isVideoOrAnim, fps, state.frames.size) {
        if (!isPreviewPlaying || !isVideoOrAnim || state.frames.isEmpty()) return@LaunchedEffect
        while (isPreviewPlaying) {
            val hold = state.frames.getOrNull(previewFrameIdx)?.durationFrames ?: 1
            delay(((1000L * hold) / fps.coerceAtLeast(1)).coerceAtLeast(16L))
            previewFrameIdx = (previewFrameIdx + 1) % state.frames.size
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = SharpCorner,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Export",
                    modifier = Modifier.extendedHighlight(MaterialTheme.colorScheme.primary, active = true)
                )
                SegmentButton(
                    label = if (showPreview) "Hide Preview" else "View Preview",
                    selected = showPreview,
                    onClick = { showPreview = !showPreview }
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showPreview && format != ExportFormat.RDRAW) {
                    val includeBg = !(transparent && format != ExportFormat.JPG && format != ExportFormat.MP4)
                    val safeIdx = if (isVideoOrAnim) previewFrameIdx.coerceIn(0, state.frames.lastIndex) else state.currentFrameIndex
                    val bmp = remember(safeIdx, includeBg, state.canvasVersion) {
                        renderPreviewFrame(safeIdx, includeBg)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Export Preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (isVideoOrAnim && state.frames.size > 1) {
                        Slider(
                            value = previewFrameIdx.toFloat(),
                            onValueChange = {
                                isPreviewPlaying = false
                                previewFrameIdx = it.roundToInt().coerceIn(0, state.frames.lastIndex)
                            },
                            valueRange = 0f..state.frames.lastIndex.toFloat()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        isPreviewPlaying = false
                                        previewFrameIdx = (previewFrameIdx - 1).coerceAtLeast(0)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.SkipPrevious, "Previous Frame", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { isPreviewPlaying = !isPreviewPlaying },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        if (isPreviewPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        if (isPreviewPlaying) "Pause Preview" else "Play Preview"
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        isPreviewPlaying = false
                                        previewFrameIdx = (previewFrameIdx + 1).coerceAtMost(state.frames.lastIndex)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.SkipNext, "Next Frame", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        previewFrameIdx = 0
                                        isPreviewPlaying = true
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Replay, "Restart Preview", modifier = Modifier.size(18.dp))
                                }
                            }
                            Text(
                                text = "Frame ${safeIdx + 1}/${state.frames.size}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExportFormat.entries.forEach { f ->
                        SegmentButton(
                            label = f.extension.uppercase(),
                            selected = format == f,
                            onClick = { format = f }
                        )
                    }
                }
                Text("Resolution: ${state.config.width} × ${state.config.height}", style = MaterialTheme.typography.bodySmall)

                if (format == ExportFormat.GIF || format == ExportFormat.MP4) {
                    Text("Export FPS: $fps", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = fps.toFloat(),
                        onValueChange = { fps = it.roundToInt().coerceIn(1, 60) },
                        valueRange = 1f..60f
                    )
                }
                if (format != ExportFormat.MP4 && format != ExportFormat.JPG && format != ExportFormat.RDRAW) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = transparent, onCheckedChange = { transparent = it })
                        Text("Transparent Background", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (format == ExportFormat.JPG || format == ExportFormat.WEBP) {
                    Text("Quality: $quality%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = quality.toFloat(),
                        onValueChange = { quality = it.roundToInt() },
                        valueRange = 20f..100f
                    )
                }

                state.exportProgress?.let { p ->
                    LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                }

                state.lastExportedFile?.let { file ->
                    OutlinedButton(
                        onClick = {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "*/*"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "Share ${file.name}"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, "Share", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share ${file.name}")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onExport(
                        ExportSettings(
                            format = format,
                            width = state.config.width,
                            height = state.config.height,
                            fps = fps,
                            quality = quality,
                            transparentBackground = transparent,
                            frameStart = 0,
                            frameEnd = state.frames.lastIndex
                        )
                    )
                },
                enabled = state.exportProgress == null || state.exportProgress >= 1f
            ) {
                Text("Export")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectsDialog(
    savedProjects: List<File>,
    onDismiss: () -> Unit,
    onCreateNew: (String, Int, Int, Int, Int, Boolean) -> Unit,
    onOpenProject: (File) -> Unit
) {
    var name by remember { mutableStateOf("My Retro Anim") }
    var preset by remember { mutableStateOf(ResolutionPreset.HD_720P) }
    var fps by remember { mutableIntStateOf(12) }
    var transparentBg by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = SharpCorner,
        title = {
            Text(
                "Projects and New Canvas",
                modifier = Modifier.extendedHighlight(MaterialTheme.colorScheme.primary, active = true)
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ResolutionPreset.entries.filter { it != ResolutionPreset.CUSTOM }.forEach { p ->
                        SegmentButton(
                            label = p.label,
                            selected = preset == p,
                            onClick = { preset = p }
                        )
                    }
                }
                Text("FPS: $fps", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = fps.toFloat(),
                    onValueChange = { fps = it.roundToInt().coerceIn(1, 60) },
                    valueRange = 1f..60f
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = transparentBg, onCheckedChange = { transparentBg = it })
                    Text("Transparent Background", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = {
                        onCreateNew(name, preset.width, preset.height, fps, Color.White.toArgb(), transparentBg)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Create New Project")
                }

                if (savedProjects.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Saved Projects (.rdraw)", style = MaterialTheme.typography.titleSmall)
                    savedProjects.forEach { file ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenProject(file) }
                        ) {
                            Text(
                                text = file.name,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
