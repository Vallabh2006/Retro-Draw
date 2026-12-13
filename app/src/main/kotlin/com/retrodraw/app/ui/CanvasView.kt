package com.retrodraw.app.ui

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.retrodraw.core.animation.AnimationEngine
import com.retrodraw.core.drawing.CowBitmapStore
import com.retrodraw.core.layers.LayerCompositor
import com.retrodraw.core.model.CelTransform
import com.retrodraw.core.model.DrawingTool
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DrawingCanvasArea(
    state: StudioUiState,
    bitmapStore: CowBitmapStore,
    shapePreviewProvider: () -> Pair<com.retrodraw.core.drawing.StrokePoint, com.retrodraw.core.drawing.StrokePoint>?,
    onDrawStart: (Float, Float, Float) -> Unit,
    onDrawMove: (Float, Float, Float) -> Unit,
    onDrawEnd: () -> Unit,
    onCancelActiveStroke: () -> Unit,
    onSampleColorLive: (Int, Int) -> Unit,
    onCommitLivePickedColor: () -> Unit,
    onEyedropper: (Int, Int) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPrevFrame: () -> Unit,
    onNextFrame: () -> Unit,
    onUpdateTransform: ((CelTransform) -> CelTransform) -> Unit,
    onNudgeTransform: (Float, Float) -> Unit,
    onResizeTransform: (Float) -> Unit,
    onRemoveActiveCel: () -> Unit,
    onToggleSnapping: () -> Unit,
    onToggleSnap15: () -> Unit,
    onCommitTransform: () -> Unit,
    onCancelTransform: () -> Unit,
    onMoveRuler: (Float, Float) -> Unit,
    onRotateRuler: (Float) -> Unit,
    onSetRulerAngle: (Float) -> Unit,
    onCloseRuler: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var viewSize by remember { mutableStateOf(IntSize(1, 1)) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var viewRotation by remember { mutableFloatStateOf(0f) }
    var initializedFit by remember { mutableStateOf(false) }

    var isDrawingPointer by remember { mutableStateOf(false) }
    var strokeStarted by remember { mutableStateOf(false) }
    var pendingDownCanvas by remember { mutableStateOf<Triple<Float, Float, Float>?>(null) }
    var isHoldPicking by remember { mutableStateOf(false) }
    var holdPickerJob by remember { mutableStateOf<Job?>(null) }
    var downScreenPos by remember { mutableStateOf(Offset.Zero) }
    var prevTouchCenter by remember { mutableStateOf<Offset?>(null) }
    var prevTouchDist by remember { mutableFloatStateOf(0f) }
    var prevTouchAngle by remember { mutableFloatStateOf(0f) }
    var maxPointersInGesture by remember { mutableStateOf(0) }
    var gestureStartTime by remember { mutableStateOf(0L) }
    var gestureMoved by remember { mutableStateOf(false) }
    var multiTouchStartCenter by remember { mutableStateOf<Offset?>(null) }

    fun fitToView() {
        if (viewSize.width <= 1 || viewSize.height <= 1) return
        val sx = (viewSize.width * 0.88f) / state.config.width.toFloat()
        val sy = (viewSize.height * 0.88f) / state.config.height.toFloat()
        zoom = minOf(sx, sy).coerceIn(0.15f, 8f)
        panX = 0f
        panY = 0f
        viewRotation = 0f
    }

    fun screenToCanvas(sx: Float, sy: Float): Pair<Float, Float> {
        val cx = viewSize.width * 0.5f + panX
        val cy = viewSize.height * 0.5f + panY
        var dx = (sx - cx) / zoom
        var dy = (sy - cy) / zoom
        val rad = Math.toRadians(-viewRotation.toDouble())
        val rx = (dx * cos(rad) - dy * sin(rad)).toFloat()
        val ry = (dx * sin(rad) + dy * cos(rad)).toFloat()
        dx = if (state.mirrorHorizontal) -rx else rx
        dy = if (state.mirrorVertical) -ry else ry
        return (dx + state.config.width * 0.5f) to (dy + state.config.height * 0.5f)
    }

    val isCurrentEmpty = remember(state.cels, state.activeLayerId, state.currentFrameIndex, state.canvasVersion) {
        val cel = state.cels[state.activeLayerId to state.currentFrameIndex]
        cel == null || cel.isEmpty
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clipToBounds()
            .onSizeChanged { size ->
                viewSize = size
                if (!initializedFit && size.width > 10 && size.height > 10) {
                    fitToView()
                    initializedFit = true
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInteropFilter { event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            maxPointersInGesture = 1
                            gestureStartTime = System.currentTimeMillis()
                            gestureMoved = false
                            isHoldPicking = false
                            strokeStarted = false
                            holdPickerJob?.cancel()
                            downScreenPos = Offset(event.x, event.y)

                            val isStylus = event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS
                            if (state.brushSettings.stylusOnly && !isStylus) {
                                isDrawingPointer = false
                                pendingDownCanvas = null
                                return@pointerInteropFilter true
                            }
                            isDrawingPointer = true
                            val (cx, cy) = screenToCanvas(event.x, event.y)
                            val pressure = event.pressure.coerceIn(0.1f, 1.5f)
                            pendingDownCanvas = Triple(cx, cy, pressure)

                            if (state.activeTool in listOf(
                                    DrawingTool.FILL_BUCKET,
                                    DrawingTool.REVERSE_BUCKET,
                                    DrawingTool.EYEDROPPER,
                                    DrawingTool.QUICK_MOVE,
                                    DrawingTool.TRANSFORM
                                )
                            ) {
                                strokeStarted = true
                                pendingDownCanvas = null
                                onDrawStart(cx, cy, pressure)
                            } else {
                                holdPickerJob = scope.launch {
                                    delay(400L)
                                    if (!gestureMoved && isDrawingPointer && maxPointersInGesture == 1) {
                                        isHoldPicking = true
                                        pendingDownCanvas = null
                                        if (strokeStarted) {
                                            onCancelActiveStroke()
                                            strokeStarted = false
                                        }
                                        onSampleColorLive(cx.roundToInt(), cy.roundToInt())
                                    }
                                }
                            }
                        }
                        MotionEvent.ACTION_POINTER_DOWN -> {
                            holdPickerJob?.cancel()
                            isHoldPicking = false
                            pendingDownCanvas = null
                            maxPointersInGesture = maxOf(maxPointersInGesture, event.pointerCount)
                            if (isDrawingPointer) {
                                if (strokeStarted) {
                                    onDrawEnd()
                                    strokeStarted = false
                                }
                                isDrawingPointer = false
                            }
                            if (event.pointerCount >= 2) {
                                val p0 = Offset(event.getX(0), event.getY(0))
                                val p1 = Offset(event.getX(1), event.getY(1))
                                val center = Offset((p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f)
                                prevTouchCenter = center
                                if (multiTouchStartCenter == null) multiTouchStartCenter = center
                                prevTouchDist = hypot(p1.x - p0.x, p1.y - p0.y).coerceAtLeast(1f)
                                prevTouchAngle = Math.toDegrees(atan2((p1.y - p0.y).toDouble(), (p1.x - p0.x).toDouble())).toFloat()
                            }
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (event.pointerCount == 1 && isDrawingPointer) {
                                val (cx, cy) = screenToCanvas(event.x, event.y)
                                val pressure = event.pressure.coerceIn(0.1f, 1.5f)
                                if (isHoldPicking) {
                                    onSampleColorLive(cx.roundToInt(), cy.roundToInt())
                                } else {
                                    if (!gestureMoved && hypot(event.x - downScreenPos.x, event.y - downScreenPos.y) > 6f) {
                                        gestureMoved = true
                                        holdPickerJob?.cancel()
                                        val down = pendingDownCanvas
                                        if (!strokeStarted && down != null) {
                                            strokeStarted = true
                                            pendingDownCanvas = null
                                            onDrawStart(down.first, down.second, down.third)
                                        }
                                    }
                                    if (strokeStarted) {
                                        onDrawMove(cx, cy, pressure)
                                    }
                                }
                            } else if (event.pointerCount >= 2) {
                                val p0 = Offset(event.getX(0), event.getY(0))
                                val p1 = Offset(event.getX(1), event.getY(1))
                                val center = Offset((p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f)
                                val dist = hypot(p1.x - p0.x, p1.y - p0.y).coerceAtLeast(1f)
                                val angle = Math.toDegrees(atan2((p1.y - p0.y).toDouble(), (p1.x - p0.x).toDouble())).toFloat()

                                prevTouchCenter?.let { prev ->
                                    val dx = center.x - prev.x
                                    val dy = center.y - prev.y
                                    if (hypot(dx, dy) > 4f) gestureMoved = true
                                    panX += dx
                                    panY += dy
                                }
                                if (prevTouchDist > 1f) {
                                    val scale = dist / prevTouchDist
                                    if (kotlin.math.abs(scale - 1f) > 0.01f) gestureMoved = true
                                    zoom = (zoom * scale).coerceIn(0.15f, 12f)
                                }
                                val dAngle = angle - prevTouchAngle
                                if (kotlin.math.abs(dAngle) < 25f) {
                                    viewRotation += dAngle
                                }
                                prevTouchCenter = center
                                prevTouchDist = dist
                                prevTouchAngle = angle
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            holdPickerJob?.cancel()
                            if (isHoldPicking) {
                                onCommitLivePickedColor()
                                isHoldPicking = false
                                isDrawingPointer = false
                                pendingDownCanvas = null
                                strokeStarted = false
                            } else if (isDrawingPointer) {
                                val duration = System.currentTimeMillis() - gestureStartTime
                                if (!gestureMoved && duration > 450 && state.activeTool != DrawingTool.EYEDROPPER) {
                                    val (cx, cy) = screenToCanvas(event.x, event.y)
                                    onEyedropper(cx.roundToInt(), cy.roundToInt())
                                } else {
                                    val down = pendingDownCanvas
                                    if (!strokeStarted && down != null && event.actionMasked == MotionEvent.ACTION_UP) {
                                        onDrawStart(down.first, down.second, down.third)
                                        onDrawEnd()
                                    } else if (strokeStarted) {
                                        onDrawEnd()
                                    }
                                }
                                pendingDownCanvas = null
                                strokeStarted = false
                                isDrawingPointer = false
                            } else if (maxPointersInGesture == 3) {
                                val startC = multiTouchStartCenter
                                val endC = prevTouchCenter
                                val dx = if (startC != null && endC != null) endC.x - startC.x else 0f
                                if (kotlin.math.abs(dx) > 65f) {
                                    if (dx < 0f) onNextFrame() else onPrevFrame()
                                } else if (!gestureMoved && System.currentTimeMillis() - gestureStartTime < 300) {
                                    onRedo()
                                }
                            } else if (!gestureMoved && System.currentTimeMillis() - gestureStartTime < 300 && maxPointersInGesture == 2) {
                                onUndo()
                            }
                            multiTouchStartCenter = null
                            prevTouchCenter = null
                            prevTouchDist = 0f
                        }
                    }
                    true
                }
        ) {
            val versionTick = state.canvasVersion
            if (versionTick < 0) return@Canvas

            val cw = state.config.width.toFloat()
            val ch = state.config.height.toFloat()

            drawContext.canvas.nativeCanvas.save()
            drawContext.canvas.nativeCanvas.translate(size.width * 0.5f + panX, size.height * 0.5f + panY)
            drawContext.canvas.nativeCanvas.rotate(viewRotation)
            drawContext.canvas.nativeCanvas.scale(
                if (state.mirrorHorizontal) -zoom else zoom,
                if (state.mirrorVertical) -zoom else zoom
            )
            drawContext.canvas.nativeCanvas.translate(-cw * 0.5f, -ch * 0.5f)

            if (state.config.transparentBackground || state.showCheckerboard) {
                drawCheckerboard(cw, ch)
            }
            if (!state.config.transparentBackground) {
                drawRect(
                    color = Color(state.config.backgroundColorArgb),
                    topLeft = Offset.Zero,
                    size = Size(cw, ch)
                )
            }

            if (!state.isPlaying && state.onionSkin.enabled) {
                val onionEntries = AnimationEngine.resolveOnionSkinFrames(
                    state.currentFrameIndex,
                    state.frames.size,
                    state.onionSkin
                )
                for (entry in onionEntries) {
                    val layersToDraw = if (state.onionSkin.selectedLayersOnly) {
                        state.layers.filter { it.id == state.activeLayerId }
                    } else state.layers
                    for (layer in layersToDraw) {
                        if (!layer.isVisible) continue
                        val cel = state.cels[layer.id to entry.frameIndex] ?: continue
                        val bmp = bitmapStore.get(cel.bitmapKey) ?: continue
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                            alpha = (entry.alpha * 255).toInt().coerceIn(10, 220)
                            colorFilter = PorterDuffColorFilter(entry.tintArgb, PorterDuff.Mode.SRC_IN)
                        }
                        if (cel.transform.isIdentity) {
                            drawContext.canvas.nativeCanvas.drawBitmap(bmp, 0f, 0f, paint)
                        } else {
                            val m = LayerCompositor.buildTransformMatrix(cel.transform, state.config.width, state.config.height)
                            drawContext.canvas.nativeCanvas.drawBitmap(bmp, m, paint)
                        }
                    }
                }
            }

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            for (layer in state.layers) {
                if (!layer.isVisible || layer.opacity <= 0f) continue
                val cel = state.cels[layer.id to state.currentFrameIndex] ?: continue
                val bmp = bitmapStore.get(cel.bitmapKey) ?: continue
                val effectiveTransform = if (layer.id == state.activeLayerId && state.activeTransform != null) {
                    state.activeTransform
                } else {
                    cel.transform
                }
                paint.alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
                if (effectiveTransform.isIdentity) {
                    drawContext.canvas.nativeCanvas.drawBitmap(bmp, 0f, 0f, paint)
                } else {
                    val m = LayerCompositor.buildTransformMatrix(effectiveTransform, state.config.width, state.config.height)
                    drawContext.canvas.nativeCanvas.drawBitmap(bmp, m, paint)
                }
            }

            shapePreviewProvider()?.let { (s, e) ->
                val previewColor = Color(state.primaryColorArgb).copy(alpha = state.brushSettings.opacity)
                val stroke = Stroke(width = state.brushSettings.size.coerceAtLeast(1f))
                when (state.activeTool) {
                    DrawingTool.LINE -> drawLine(previewColor, Offset(s.x, s.y), Offset(e.x, e.y), strokeWidth = stroke.width)
                    DrawingTool.DOTTED_LINE -> {
                        val step = (state.brushSettings.size * 2.2f).coerceAtLeast(8f)
                        drawLine(
                            previewColor,
                            Offset(s.x, s.y),
                            Offset(e.x, e.y),
                            strokeWidth = stroke.width,
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                floatArrayOf(state.brushSettings.size.coerceAtLeast(2f), step),
                                0f
                            )
                        )
                    }
                    DrawingTool.RECTANGLE -> drawRect(
                        previewColor,
                        topLeft = Offset(minOf(s.x, e.x), minOf(s.y, e.y)),
                        size = Size(kotlin.math.abs(e.x - s.x), kotlin.math.abs(e.y - s.y)),
                        style = stroke
                    )
                    DrawingTool.CIRCLE -> {
                        val r = hypot(e.x - s.x, e.y - s.y).coerceAtLeast(1f)
                        drawCircle(previewColor, radius = r, center = Offset(s.x, s.y), style = stroke)
                    }
                    DrawingTool.ELLIPSE -> drawOval(
                        previewColor,
                        topLeft = Offset(minOf(s.x, e.x), minOf(s.y, e.y)),
                        size = Size(kotlin.math.abs(e.x - s.x), kotlin.math.abs(e.y - s.y)),
                        style = stroke
                    )
                    DrawingTool.TWO_FOCUS_ELLIPSE -> {
                        val cx = (s.x + e.x) * 0.5f
                        val cy = (s.y + e.y) * 0.5f
                        val focalDist = hypot(e.x - s.x, e.y - s.y).coerceAtLeast(4f)
                        val c = focalDist * 0.5f
                        val a = focalDist * 0.75f
                        val b = kotlin.math.sqrt((a * a - c * c).coerceAtLeast(4f))
                        val angleDeg = Math.toDegrees(atan2((e.y - s.y).toDouble(), (e.x - s.x).toDouble())).toFloat()
                        drawContext.canvas.nativeCanvas.save()
                        drawContext.canvas.nativeCanvas.rotate(angleDeg, cx, cy)
                        drawOval(previewColor, topLeft = Offset(cx - a, cy - b), size = Size(a * 2, b * 2), style = stroke)
                        drawContext.canvas.nativeCanvas.restore()
                        drawCircle(Color(0xFFA3A3A3), radius = 6f / zoom, center = Offset(s.x, s.y))
                        drawCircle(Color(0xFFA3A3A3), radius = 6f / zoom, center = Offset(e.x, e.y))
                    }
                    DrawingTool.TRIANGLE -> {
                        val minX = minOf(s.x, e.x)
                        val maxX = maxOf(s.x, e.x)
                        val minY = minOf(s.y, e.y)
                        val maxY = maxOf(s.y, e.y)
                        val path = androidx.compose.ui.graphics.Path().apply {
                            moveTo((minX + maxX) * 0.5f, minY)
                            lineTo(maxX, maxY)
                            lineTo(minX, maxY)
                            close()
                        }
                        drawPath(path, previewColor, style = stroke)
                    }
                    DrawingTool.DIAMOND -> {
                        val minX = minOf(s.x, e.x)
                        val maxX = maxOf(s.x, e.x)
                        val minY = minOf(s.y, e.y)
                        val maxY = maxOf(s.y, e.y)
                        val cx = (minX + maxX) * 0.5f
                        val cy = (minY + maxY) * 0.5f
                        val path = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx, minY)
                            lineTo(maxX, cy)
                            lineTo(cx, maxY)
                            lineTo(minX, cy)
                            close()
                        }
                        drawPath(path, previewColor, style = stroke)
                    }
                    DrawingTool.PENTAGON, DrawingTool.HEXAGON -> {
                        val sides = if (state.activeTool == DrawingTool.PENTAGON) 5 else 6
                        val r = hypot(e.x - s.x, e.y - s.y).coerceAtLeast(4f)
                        val path = androidx.compose.ui.graphics.Path()
                        for (i in 0 until sides) {
                            val angle = Math.toRadians(-90.0 + i * (360.0 / sides))
                            val px = s.x + (r * cos(angle)).toFloat()
                            val py = s.y + (r * sin(angle)).toFloat()
                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        path.close()
                        drawPath(path, previewColor, style = stroke)
                    }
                    DrawingTool.ARROW -> {
                        drawLine(previewColor, Offset(s.x, s.y), Offset(e.x, e.y), strokeWidth = stroke.width)
                        val angle = atan2((e.y - s.y).toDouble(), (e.x - s.x).toDouble())
                        val headLen = (state.brushSettings.size * 2.8f).coerceIn(14f, 60f)
                        val x1 = e.x - headLen * cos(angle - Math.PI / 6).toFloat()
                        val y1 = e.y - headLen * sin(angle - Math.PI / 6).toFloat()
                        val x2 = e.x - headLen * cos(angle + Math.PI / 6).toFloat()
                        val y2 = e.y - headLen * sin(angle + Math.PI / 6).toFloat()
                        drawLine(previewColor, Offset(e.x, e.y), Offset(x1, y1), strokeWidth = stroke.width)
                        drawLine(previewColor, Offset(e.x, e.y), Offset(x2, y2), strokeWidth = stroke.width)
                    }
                    DrawingTool.STAR -> {
                        val rOuter = hypot(e.x - s.x, e.y - s.y).coerceAtLeast(4f)
                        val rInner = rOuter * 0.42f
                        val path = androidx.compose.ui.graphics.Path()
                        for (i in 0 until 10) {
                            val angle = Math.toRadians(-90.0 + i * 36.0)
                            val r = if (i % 2 == 0) rOuter else rInner
                            val px = s.x + (r * cos(angle)).toFloat()
                            val py = s.y + (r * sin(angle)).toFloat()
                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        path.close()
                        drawPath(path, previewColor, style = stroke)
                    }
                    else -> Unit
                }
            }

            if (state.ruler.enabled) {
                val rcx = cw * state.ruler.centerXRatio
                val rcy = ch * state.ruler.centerYRatio
                val len = hypot(cw, ch)
                val rad = Math.toRadians(state.ruler.angleDegrees.toDouble())
                val ux = cos(rad).toFloat()
                val uy = sin(rad).toFloat()
                val nx = -uy
                val ny = ux
                val halfThick = 14f / zoom
                drawLine(
                    color = Color(0xFFD6D6D6),
                    start = Offset(rcx - ux * len, rcy - uy * len),
                    end = Offset(rcx + ux * len, rcy + uy * len),
                    strokeWidth = 2.5f / zoom
                )
                drawLine(
                    color = Color(0xFF737373),
                    start = Offset(rcx - ux * len + nx * halfThick, rcy - uy * len + ny * halfThick),
                    end = Offset(rcx + ux * len + nx * halfThick, rcy + uy * len + ny * halfThick),
                    strokeWidth = 1.5f / zoom
                )
                var t = -len
                while (t <= len) {
                    val tx = rcx + ux * t
                    val ty = rcy + uy * t
                    drawLine(
                        color = Color(0xFFA3A3A3),
                        start = Offset(tx, ty),
                        end = Offset(tx + nx * (halfThick * 0.65f), ty + ny * (halfThick * 0.65f)),
                        strokeWidth = 1.2f / zoom
                    )
                    t += 40f
                }
            }

            state.activeTransform?.let { t ->
                drawRect(
                    color = Color(0xFF8C8C8C),
                    topLeft = Offset(t.translationX, t.translationY),
                    size = Size(cw * t.scaleX, ch * t.scaleY),
                    style = Stroke(width = 3f / zoom)
                )
            }
            state.snapGuides.forEach { guide ->
                if (guide.isVertical) {
                    drawLine(Color(0xFFB8B8B8), Offset(guide.position, 0f), Offset(guide.position, ch), strokeWidth = 2.5f / zoom)
                } else {
                    drawLine(Color(0xFFB8B8B8), Offset(0f, guide.position), Offset(cw, guide.position), strokeWidth = 2.5f / zoom)
                }
            }

            drawRect(
                color = Color(0xFF525252),
                topLeft = Offset.Zero,
                size = Size(cw, ch),
                style = Stroke(width = 2f / zoom)
            )
            drawContext.canvas.nativeCanvas.restore()
        }

        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .alwaysVisibleFocusRing()
                .clickable { fitToView() },
            shape = CrispCorner,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = "Reset View", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("${(zoom * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
            }
        }

        state.livePickedColorArgb?.let { picked ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = SharpCorner,
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(Color(picked), CrispCorner)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CrispCorner)
                    )
                    Text(
                        text = "Pick #${String.format("%06X", 0xFFFFFF and picked)} (Release)",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        MaskReveal(
            visible = state.ruler.enabled && state.activeTransform == null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(10.dp)
        ) {
            Surface(
                shape = SharpCorner,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(onClick = { onMoveRuler(-0.05f, 0f) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.ArrowBack, "Move Ruler Left", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { onMoveRuler(0f, -0.05f) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.ArrowUpward, "Move Ruler Up", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { onMoveRuler(0f, 0.05f) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.ArrowDownward, "Move Ruler Down", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { onMoveRuler(0.05f, 0f) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.ArrowForward, "Move Ruler Right", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { onRotateRuler(-15f) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.RotateRight, "Rotate -15°", modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = "${state.ruler.angleDegrees.roundToInt()}°",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .clickable {
                                val next = if (state.ruler.angleDegrees == 0f) 90f else if (state.ruler.angleDegrees == 90f) 45f else 0f
                                onSetRulerAngle(next)
                            }
                            .padding(horizontal = 6.dp)
                    )
                    IconButton(onClick = { onRotateRuler(15f) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.RotateRight, "Rotate +15°", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onCloseRuler, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, "Hide Ruler", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        MaskReveal(
            visible = state.activeTransform != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(10.dp)
        ) {
            state.activeTransform?.let { t ->
                Surface(
                    shape = SharpCorner,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = { onNudgeTransform(-5f, 0f) }, modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()) {
                            Icon(Icons.Default.ArrowBack, "Nudge Left", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onNudgeTransform(0f, -5f) }, modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()) {
                            Icon(Icons.Default.ArrowUpward, "Nudge Up", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onNudgeTransform(0f, 5f) }, modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()) {
                            Icon(Icons.Default.ArrowDownward, "Nudge Down", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onNudgeTransform(5f, 0f) }, modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()) {
                            Icon(Icons.Default.ArrowForward, "Nudge Right", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onResizeTransform(0.9f) }, modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()) {
                            Icon(Icons.Default.ZoomOut, "Scale Down", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onResizeTransform(1.1f) }, modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()) {
                            Icon(Icons.Default.ZoomIn, "Scale Up", modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = {
                                val step = if (state.transformSnap15Deg) 15f else 5f
                                onUpdateTransform { it.copy(rotationDegrees = (it.rotationDegrees + step) % 360f) }
                            },
                            modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()
                        ) {
                            Icon(Icons.Default.RotateRight, "Rotate", modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { onUpdateTransform { it.copy(scaleX = -it.scaleX) } },
                            modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()
                        ) {
                            Icon(Icons.Default.Flip, "Flip Horizontal", modifier = Modifier.size(16.dp))
                        }
                        SegmentButton(
                            label = if (state.snappingEnabled) "Snap ON" else "Snap OFF",
                            selected = state.snappingEnabled,
                            onClick = onToggleSnapping
                        )
                        IconButton(onClick = onRemoveActiveCel, modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()) {
                            Icon(Icons.Default.Delete, "Remove Cel Content", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onCancelTransform, modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()) {
                            Icon(Icons.Default.Close, "Cancel Transform", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onCommitTransform, modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()) {
                            Icon(Icons.Default.Check, "Apply Transform", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawCheckerboard(width: Float, height: Float) {
    val tile = 32f
    val light = Color(0xFFE0E0E0)
    val dark = Color(0xFFC2C2C2)
    var y = 0f
    var row = 0
    while (y < height) {
        var x = 0f
        var col = 0
        val th = minOf(tile, height - y)
        while (x < width) {
            val tw = minOf(tile, width - x)
            drawRect(
                color = if ((row + col) % 2 == 0) light else dark,
                topLeft = Offset(x, y),
                size = Size(tw, th)
            )
            x += tile
            col++
        }
        y += tile
        row++
    }
}
