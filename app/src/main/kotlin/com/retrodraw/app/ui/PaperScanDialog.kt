package com.retrodraw.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.retrodraw.core.model.ScanDestination
import com.retrodraw.core.model.ScanOutputMode
import com.retrodraw.core.model.ScanSettings
import java.nio.ByteBuffer
import kotlin.math.roundToInt

@Composable
fun PaperScanDialog(
    state: StudioUiState,
    previousFrameBitmap: Bitmap?,
    onDismiss: () -> Unit,
    onUpdateSettings: ((ScanSettings) -> ScanSettings) -> Unit,
    onToggleFrameByFrame: () -> Unit,
    onGeneratePreview: suspend (Bitmap) -> Bitmap,
    onPlaceScan: (Bitmap, ScanDestination, Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var flashEnabled by remember { mutableStateOf(false) }
    var selectedDest by remember(state.scanTargetFrame) {
        val targetEmpty = state.cels[state.activeLayerId to state.scanTargetFrame]?.isEmpty ?: true
        mutableStateOf(
            if (targetEmpty) ScanDestination.CURRENT_EMPTY_FRAME else ScanDestination.NEW_LAYER_CURRENT_FRAME
        )
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    BitmapFactory.decodeStream(context.contentResolver.openInputStream(uri))
                }
                if (bmp != null) {
                    if (state.scanSettings.quickAccept) {
                        onPlaceScan(bmp, selectedDest, state.scanFrameByFrameMode)
                    } else {
                        capturedBitmap = bmp
                    }
                }
            }
        }
    }

    LaunchedEffect(capturedBitmap, state.scanSettings) {
        val src = capturedBitmap ?: return@LaunchedEffect
        previewBitmap = onGeneratePreview(src)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Paper Scan → Frame ${state.scanTargetFrame + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.scanFrameByFrameMode) "Frame-by-Frame Capture Mode ON" else "Single Scan Mode",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Seq", style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.width(4.dp))
                        Switch(
                            checked = state.scanFrameByFrameMode,
                            onCheckedChange = { onToggleFrameByFrame() }
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, "Close Paper Scan")
                        }
                    }
                }

                if (capturedBitmap == null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color.Black)
                    ) {
                        if (hasCameraPermission) {
                            AndroidView(
                                factory = { ctx ->
                                    PreviewView(ctx).apply {
                                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                        cameraProviderFuture.addListener({
                                            val provider = cameraProviderFuture.get()
                                            val preview = Preview.Builder().build().also {
                                                it.surfaceProvider = surfaceProvider
                                            }
                                            runCatching {
                                                provider.unbindAll()
                                                provider.bindToLifecycle(
                                                    lifecycleOwner,
                                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                                    preview,
                                                    imageCapture
                                                )
                                            }
                                        }, ContextCompat.getMainExecutor(ctx))
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Camera permission needed for live Paper Scan", color = Color.White)
                                Spacer(Modifier.height(10.dp))
                                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                                    Text("Grant Camera Permission")
                                }
                            }
                        }

                        if (state.scanSettings.previousFrameGhost && previousFrameBitmap != null) {
                            Image(
                                bitmap = previousFrameBitmap.asImageBitmap(),
                                contentDescription = "Previous Frame Ghost",
                                alpha = state.scanSettings.ghostOpacity,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val padX = size.width * 0.06f
                            val padY = size.height * 0.08f
                            drawRect(
                                color = Color(0xFFB8B8B8).copy(alpha = 0.75f),
                                topLeft = Offset(padX, padY),
                                size = androidx.compose.ui.geometry.Size(size.width - padX * 2, size.height - padY * 2),
                                style = Stroke(width = 3f)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { galleryLauncher.launch("image/*") }, modifier = Modifier.alwaysVisibleFocusRing()) {
                                Icon(Icons.Default.PhotoLibrary, "Import Image", tint = Color.White)
                            }

                            IconButton(
                                onClick = {
                                    imageCapture.flashMode = if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                                    imageCapture.takePicture(
                                        ContextCompat.getMainExecutor(context),
                                        object : ImageCapture.OnImageCapturedCallback() {
                                            override fun onCaptureSuccess(image: ImageProxy) {
                                                val bmp = imageProxyToBitmap(image)
                                                image.close()
                                                if (bmp != null) {
                                                    if (state.scanSettings.quickAccept) {
                                                        onPlaceScan(bmp, selectedDest, state.scanFrameByFrameMode)
                                                    } else {
                                                        capturedBitmap = bmp
                                                    }
                                                }
                                            }
                                            override fun onError(exception: ImageCaptureException) {
                                            }
                                        }
                                    )
                                },
                                modifier = Modifier
                                    .size(60.dp)
                                    .border(2.dp, Color.White, SharpCorner)
                                    .background(MaterialTheme.colorScheme.primary, SharpCorner)
                                    .alwaysVisibleFocusRing()
                            ) {
                                Icon(Icons.Default.CameraAlt, "Capture Paper Drawing", tint = Color.White, modifier = Modifier.size(28.dp))
                            }

                            IconButton(onClick = { flashEnabled = !flashEnabled }, modifier = Modifier.alwaysVisibleFocusRing()) {
                                Icon(
                                    Icons.Default.FlashOn,
                                    "Toggle Flash",
                                    tint = if (flashEnabled) Color(0xFFD6D6D6) else Color(0xFF7A7A7A)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = state.scanSettings.previousFrameGhost,
                                onCheckedChange = { c -> onUpdateSettings { it.copy(previousFrameGhost = c) } }
                            )
                            Text("Prev Ghost", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = state.scanSettings.quickAccept,
                                onCheckedChange = { c -> onUpdateSettings { it.copy(quickAccept = c) } }
                            )
                            Text("Quick Accept", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = { galleryLauncher.launch("image/*") }) {
                            Text("Gallery")
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color(0xFFD5D5D5))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val shown = previewBitmap ?: capturedBitmap
                        if (shown != null) {
                            Image(
                                bitmap = shown.asImageBitmap(),
                                contentDescription = "Scan Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp)
                            .background(MaterialTheme.colorScheme.surface)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ScanOutputMode.entries.forEach { mode ->
                                SegmentButton(
                                    label = mode.label,
                                    selected = state.scanSettings.outputMode == mode,
                                    onClick = { onUpdateSettings { it.copy(outputMode = mode) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Text("Threshold: ${(state.scanSettings.threshold * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = state.scanSettings.threshold,
                            onValueChange = { v -> onUpdateSettings { it.copy(threshold = v) } },
                            valueRange = 0.1f..0.9f
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Denoise: ${(state.scanSettings.denoise * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = state.scanSettings.denoise,
                                    onValueChange = { v -> onUpdateSettings { it.copy(denoise = v) } }
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Thickness: ${state.scanSettings.lineThickness}", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = state.scanSettings.lineThickness.toFloat(),
                                    onValueChange = { v -> onUpdateSettings { it.copy(lineThickness = v.roundToInt()) } },
                                    valueRange = -2f..2f,
                                    steps = 3
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SegmentButton(
                                label = "Remove Shadows",
                                selected = state.scanSettings.removeShadows,
                                onClick = { onUpdateSettings { it.copy(removeShadows = !it.removeShadows) } },
                                modifier = Modifier.weight(1f)
                            )
                            SegmentButton(
                                label = "Invert",
                                selected = state.scanSettings.invert,
                                onClick = { onUpdateSettings { it.copy(invert = !it.invert) } }
                            )
                            SegmentButton(
                                label = "Keep Ref",
                                selected = state.scanSettings.retainReferenceLayer,
                                onClick = { onUpdateSettings { it.copy(retainReferenceLayer = !it.retainReferenceLayer) } }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { capturedBitmap = null; previewBitmap = null },
                                shape = SharpCorner,
                                modifier = Modifier.weight(1f).height(40.dp).alwaysVisibleFocusRing()
                            ) {
                                Icon(Icons.Default.Refresh, "Retake Scan", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retake Scan", maxLines = 1, softWrap = false)
                            }
                            Button(
                                onClick = {
                                    val src = capturedBitmap ?: return@Button
                                    onPlaceScan(src, selectedDest, state.scanFrameByFrameMode)
                                    capturedBitmap = null
                                    previewBitmap = null
                                },
                                shape = SharpCorner,
                                modifier = Modifier.weight(1f).height(40.dp).alwaysVisibleFocusRing()
                            ) {
                                Icon(Icons.Default.Check, "Place Scan", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.scanFrameByFrameMode) "Place and Next" else "Place on Frame", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    val buffer: ByteBuffer = image.planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}
