package com.retrodraw.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.retrodraw.core.animation.AnimationEngine
import com.retrodraw.core.animation.TimelineState
import com.retrodraw.core.drawing.CowBitmapStore
import com.retrodraw.core.drawing.DrawingEngine
import com.retrodraw.core.drawing.StrokePoint
import com.retrodraw.core.drawing.StrokeSmoother
import android.net.Uri
import com.retrodraw.core.export.ExportManager
import com.retrodraw.core.export.ProjectStorage
import com.retrodraw.core.export.ProjectSummary
import com.retrodraw.core.export.VideoImportSettings
import com.retrodraw.core.export.VideoImporter
import com.retrodraw.core.export.VideoMetadata
import com.retrodraw.core.layers.ContentBounds
import com.retrodraw.core.layers.LayerCompositor
import com.retrodraw.core.layers.LayerManager
import com.retrodraw.core.layers.SnapEngine
import com.retrodraw.core.layers.SnapGuide
import com.retrodraw.core.model.BlendMode
import com.retrodraw.core.model.BrushSettings
import com.retrodraw.core.model.CelModel
import com.retrodraw.core.model.CelTransform
import com.retrodraw.core.model.DrawingTool
import com.retrodraw.core.model.ExportSettings
import com.retrodraw.core.model.FpsChangeStrategy
import com.retrodraw.core.model.FrameModel
import com.retrodraw.core.model.LayerModel
import com.retrodraw.core.model.LayerType
import com.retrodraw.core.model.OnionSkinSettings
import com.retrodraw.core.model.PlaybackMode
import com.retrodraw.core.model.ProjectConfig
import com.retrodraw.core.model.ResolutionPreset
import com.retrodraw.core.model.ScanDestination
import com.retrodraw.core.model.ScanSettings
import com.retrodraw.core.model.TimelineTimeFormat
import com.retrodraw.core.scan.OnDevicePaperScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

data class RulerState(
    val enabled: Boolean = false,
    val centerXRatio: Float = 0.5f,
    val centerYRatio: Float = 0.5f,
    val angleDegrees: Float = 0f
)

data class HistorySnapshot(
    val layers: List<LayerModel>,
    val activeLayerId: String,
    val frames: List<FrameModel>,
    val currentFrameIndex: Int,
    val cels: Map<Pair<String, Int>, CelModel>
)

data class StudioUiState(
    val config: ProjectConfig = ProjectConfig(id = UUID.randomUUID().toString(), name = "Untitled Animation"),
    val layers: List<LayerModel> = emptyList(),
    val activeLayerId: String = "",
    val frames: List<FrameModel> = listOf(FrameModel(0)),
    val currentFrameIndex: Int = 0,
    val cels: Map<Pair<String, Int>, CelModel> = emptyMap(),
    val activeTool: DrawingTool = DrawingTool.BRUSH,
    val brushSettings: BrushSettings = BrushSettings(),
    val primaryColorArgb: Int = Color.BLACK,
    val secondaryColorArgb: Int = Color.WHITE,
    val recentColors: List<Int> = listOf(
        Color.BLACK, 0xFF333333.toInt(), 0xFF666666.toInt(),
        0xFF999999.toInt(), 0xFFCCCCCC.toInt(), Color.WHITE
    ),
    val onionSkin: OnionSkinSettings = OnionSkinSettings(),
    val playbackMode: PlaybackMode = PlaybackMode.LOOP,
    val speedMultiplier: Float = 1f,
    val isPlaying: Boolean = false,
    val actualFps: Float = 0f,
    val timeFormat: TimelineTimeFormat = TimelineTimeFormat.FRAMES,
    val mirrorHorizontal: Boolean = false,
    val mirrorVertical: Boolean = false,
    val showCheckerboard: Boolean = true,
    val darkTheme: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val canvasVersion: Long = 0L,
    val activeTransform: CelTransform? = null,
    val transformSnap15Deg: Boolean = true,
    val snappingEnabled: Boolean = true,
    val snapGuides: List<SnapGuide> = emptyList(),
    val livePickedColorArgb: Int? = null,
    val statusMessage: String? = null,
    val showScanDialog: Boolean = false,
    val scanTargetFrame: Int = 0,
    val scanFrameByFrameMode: Boolean = false,
    val scanSettings: ScanSettings = ScanSettings(),
    val lastCapturedFrameIndex: Int? = null,
    val showExportDialog: Boolean = false,
    val exportProgress: Float? = null,
    val lastExportedFile: File? = null,
    val showProjectsDialog: Boolean = false,
    val savedProjects: List<File> = emptyList(),
    val showGallery: Boolean = true,
    val projectSummaries: List<ProjectSummary> = emptyList(),
    val showTimelapseDialog: Boolean = false,
    val timelapseSteps: List<ByteArray> = emptyList(),
    val hasUnsavedChanges: Boolean = false,
    val selectedFrameIndices: Set<Int> = emptySet(),
    val pendingVideoMeta: VideoMetadata? = null,
    val videoImportProgress: Float? = null,
    val ruler: RulerState = RulerState()
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    val bitmapStore = CowBitmapStore()
    private val scanner = OnDevicePaperScanner()

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<HistorySnapshot>()
    private val redoStack = ArrayDeque<HistorySnapshot>()
    private val maxHistory = 100

    private var strokeSmoother = StrokeSmoother(0.20f)
    private var activeStrokeBitmapKey: String? = null
    private var activeStrokeCanvas: Canvas? = null
    private var lastStrokePoint: StrokePoint? = null
    private var rulerStrokeAnchor: Pair<Float, Float>? = null
    private var shapeStartPoint: StrokePoint? = null
    private var shapeCurrentPoint: StrokePoint? = null

    private var playbackJob: Job? = null
    private var autoSaveJob: Job? = null
    private var playbackDirection = 1

    private val projectsDir = File(application.filesDir, "projects").apply { mkdirs() }
    private val autosaveFile = File(projectsDir, "autosave.rdraw")
    private val exportsDir = File(application.cacheDir, "exports").apply { mkdirs() }

    init {
        if (autosaveFile.exists()) {
            runCatching {
                val loaded = ProjectStorage.loadRdraw(autosaveFile, bitmapStore)
                _uiState.update {
                    it.copy(
                        config = loaded.config,
                        layers = loaded.layers,
                        activeLayerId = loaded.layers.lastOrNull()?.id ?: "",
                        frames = loaded.frames,
                        currentFrameIndex = 0,
                        cels = loaded.cels,
                        timelapseSteps = loaded.timelapseFrames,
                        canvasVersion = it.canvasVersion + 1
                    )
                }
            }.onFailure {
                createNewProject("Untitled Animation", ResolutionPreset.HD_720P.width, ResolutionPreset.HD_720P.height, 12, Color.WHITE, false)
            }
        } else {
            createNewProject("Untitled Animation", ResolutionPreset.HD_720P.width, ResolutionPreset.HD_720P.height, 12, Color.WHITE, false)
        }
        refreshSavedProjects()
        startAutosaveLoop()
    }

    fun createNewProject(
        name: String,
        width: Int,
        height: Int,
        fps: Int,
        bgColor: Int,
        transparentBg: Boolean
    ) {
        stopPlayback()
        clearHistory()
        bitmapStore.clear()
        val defaultLayer = LayerManager.createLayer("Ink Layer", LayerType.RASTER)
        val config = ProjectConfig(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { "Untitled Animation" },
            width = width.coerceIn(64, 4096),
            height = height.coerceIn(64, 4096),
            fps = fps.coerceIn(1, 120),
            backgroundColorArgb = bgColor,
            transparentBackground = transparentBg
        )
        _uiState.update {
            it.copy(
                config = config,
                layers = listOf(defaultLayer),
                activeLayerId = defaultLayer.id,
                frames = listOf(FrameModel(0)),
                currentFrameIndex = 0,
                cels = emptyMap(),
                timelapseSteps = emptyList(),
                activeTransform = null,
                showGallery = false,
                hasUnsavedChanges = false,
                canUndo = false,
                canRedo = false,
                canvasVersion = it.canvasVersion + 1,
                statusMessage = "Created ${config.name} (${config.width}×${config.height})"
            )
        }
        saveCurrentProject()
    }

    fun selectTool(tool: DrawingTool) {
        if (_uiState.value.activeTransform != null && tool != DrawingTool.TRANSFORM && tool != DrawingTool.QUICK_MOVE) {
            commitTransform()
        }
        if (tool == DrawingTool.TRANSFORM && _uiState.value.activeTransform == null) {
            val cel = currentCel()
            _uiState.update {
                it.copy(
                    activeTool = tool,
                    activeTransform = cel?.transform ?: CelTransform()
                )
            }
        } else {
            _uiState.update { it.copy(activeTool = tool) }
        }
    }

    fun updateBrushSettings(transform: (BrushSettings) -> BrushSettings) {
        _uiState.update {
            val updated = transform(it.brushSettings)
            strokeSmoother = StrokeSmoother(updated.smoothing)
            it.copy(brushSettings = updated)
        }
    }

    fun setPrimaryColor(argb: Int) {
        _uiState.update { state ->
            val recent = (listOf(argb) + state.recentColors.filter { it != argb }).take(16)
            state.copy(primaryColorArgb = argb, recentColors = recent)
        }
    }

    fun clearRecentColors() {
        _uiState.update { state ->
            state.copy(recentColors = listOf(state.primaryColorArgb))
        }
    }

    fun swapColors() {
        _uiState.update {
            it.copy(primaryColorArgb = it.secondaryColorArgb, secondaryColorArgb = it.primaryColorArgb)
        }
    }

    fun toggleTheme() = _uiState.update { it.copy(darkTheme = !it.darkTheme) }
    fun toggleMirrorH() = _uiState.update { it.copy(mirrorHorizontal = !it.mirrorHorizontal) }
    fun toggleMirrorV() = _uiState.update { it.copy(mirrorVertical = !it.mirrorVertical) }
    fun toggleCheckerboard() = _uiState.update { it.copy(showCheckerboard = !it.showCheckerboard) }

    fun onDrawStart(canvasX: Float, canvasY: Float, pressure: Float) {
        val state = _uiState.value
        if (state.isPlaying) return
        val layer = activeLayer() ?: return
        if (layer.isLocked) {
            showStatus("Layer '${layer.name}' is locked")
            return
        }

        when (state.activeTool) {
            DrawingTool.EYEDROPPER -> {
                sampleColorAt(canvasX.roundToInt(), canvasY.roundToInt())
                return
            }
            DrawingTool.FILL_BUCKET -> {
                pushUndoSnapshot()
                performFloodFill(canvasX.roundToInt(), canvasY.roundToInt(), erase = false)
                return
            }
            DrawingTool.REVERSE_BUCKET -> {
                pushUndoSnapshot()
                performFloodFill(canvasX.roundToInt(), canvasY.roundToInt(), erase = true)
                return
            }
            DrawingTool.LINE, DrawingTool.DOTTED_LINE, DrawingTool.RECTANGLE,
            DrawingTool.CIRCLE, DrawingTool.ELLIPSE, DrawingTool.TWO_FOCUS_ELLIPSE,
            DrawingTool.TRIANGLE, DrawingTool.DIAMOND, DrawingTool.PENTAGON,
            DrawingTool.HEXAGON, DrawingTool.ARROW, DrawingTool.STAR -> {
                shapeStartPoint = StrokePoint(canvasX, canvasY, pressure)
                shapeCurrentPoint = shapeStartPoint
                return
            }
            DrawingTool.QUICK_MOVE -> {
                if (state.activeTransform == null) {
                    val cel = currentCel()
                    _uiState.update { it.copy(activeTransform = cel?.transform ?: CelTransform()) }
                }
                lastStrokePoint = StrokePoint(canvasX, canvasY, pressure)
                return
            }
            DrawingTool.TRANSFORM -> {
                lastStrokePoint = StrokePoint(canvasX, canvasY, pressure)
                return
            }
            DrawingTool.BRUSH, DrawingTool.PENCIL, DrawingTool.ERASER -> Unit
            else -> return
        }

        pushUndoSnapshot()
        val celKey = state.activeLayerId to state.currentFrameIndex
        val existingCel = state.cels[celKey]
        val (newBitmapKey, bmp) = bitmapStore.acquireMutable(
            existingCel?.bitmapKey,
            state.config.width,
            state.config.height
        )

        val updatedCel = existingCel?.copy(bitmapKey = newBitmapKey) ?: CelModel(
            id = UUID.randomUUID().toString(),
            layerId = state.activeLayerId,
            frameIndex = state.currentFrameIndex,
            bitmapKey = newBitmapKey
        )
        _uiState.update {
            it.copy(cels = it.cels + (celKey to updatedCel))
        }

        activeStrokeBitmapKey = newBitmapKey
        activeStrokeCanvas = Canvas(bmp)
        strokeSmoother = StrokeSmoother(state.brushSettings.smoothing)
        rulerStrokeAnchor = if (state.ruler.enabled) (canvasX to canvasY) else null
        val pt = strokeSmoother.filter(StrokePoint(canvasX, canvasY, pressure))
        lastStrokePoint = pt

        DrawingEngine.drawDab(
            canvas = activeStrokeCanvas!!,
            point = pt,
            colorArgb = state.primaryColorArgb,
            tool = state.activeTool,
            settings = state.brushSettings,
            alphaLocked = layer.alphaLocked
        )
        bumpCanvasVersion()
    }

    fun onDrawMove(canvasX: Float, canvasY: Float, pressure: Float) {
        val state = _uiState.value
        when (state.activeTool) {
            DrawingTool.LINE, DrawingTool.DOTTED_LINE, DrawingTool.RECTANGLE,
            DrawingTool.CIRCLE, DrawingTool.ELLIPSE, DrawingTool.TWO_FOCUS_ELLIPSE,
            DrawingTool.TRIANGLE, DrawingTool.DIAMOND, DrawingTool.PENTAGON,
            DrawingTool.HEXAGON, DrawingTool.ARROW, DrawingTool.STAR -> {
                shapeCurrentPoint = StrokePoint(canvasX, canvasY, pressure)
                bumpCanvasVersion()
                return
            }
            DrawingTool.QUICK_MOVE, DrawingTool.TRANSFORM -> {
                val prev = lastStrokePoint ?: return
                val dx = canvasX - prev.x
                val dy = canvasY - prev.y
                lastStrokePoint = StrokePoint(canvasX, canvasY, pressure)
                val currentT = state.activeTransform ?: CelTransform()
                val rawTx = currentT.translationX + dx
                val rawTy = currentT.translationY + dy

                if (state.snappingEnabled) {
                    val activeBmp = bitmapStore.get(currentCel()?.bitmapKey)
                    val candidateT = currentT.copy(translationX = rawTx, translationY = rawTy)
                    val activeBounds = if (activeBmp != null) {
                        SnapEngine.computeContentBounds(activeBmp, candidateT, state.config.width, state.config.height)
                    } else {
                        ContentBounds(rawTx, rawTy, rawTx + state.config.width * currentT.scaleX, rawTy + state.config.height * currentT.scaleY)
                    }
                    val otherBounds = state.layers
                        .filter { it.id != state.activeLayerId && it.isVisible }
                        .mapNotNull { layer ->
                            val cel = state.cels[layer.id to state.currentFrameIndex]
                            val bmp = bitmapStore.get(cel?.bitmapKey)
                            if (cel != null && bmp != null) {
                                SnapEngine.computeContentBounds(bmp, cel.transform, state.config.width, state.config.height)
                            } else null
                        }
                    if (activeBounds != null) {
                        val snap = SnapEngine.snapTranslation(
                            activeBounds = activeBounds,
                            rawTx = rawTx,
                            rawTy = rawTy,
                            otherBounds = otherBounds,
                            canvasWidth = state.config.width,
                            canvasHeight = state.config.height
                        )
                        _uiState.update {
                            it.copy(
                                activeTransform = currentT.copy(translationX = snap.translationX, translationY = snap.translationY),
                                snapGuides = snap.guides
                            )
                        }
                        return
                    }
                }
                _uiState.update {
                    it.copy(
                        activeTransform = currentT.copy(translationX = rawTx, translationY = rawTy),
                        snapGuides = emptyList()
                    )
                }
                return
            }
            DrawingTool.BRUSH, DrawingTool.PENCIL, DrawingTool.ERASER -> Unit
            else -> return
        }

        val canvas = activeStrokeCanvas ?: return
        val prev = lastStrokePoint ?: return
        val layer = activeLayer() ?: return
        val (targetX, targetY) = rulerStrokeAnchor?.let { (ax, ay) ->
            val rad = Math.toRadians(state.ruler.angleDegrees.toDouble())
            val ux = kotlin.math.cos(rad).toFloat()
            val uy = kotlin.math.sin(rad).toFloat()
            val proj = (canvasX - ax) * ux + (canvasY - ay) * uy
            (ax + proj * ux) to (ay + proj * uy)
        } ?: (canvasX to canvasY)
        val pt = strokeSmoother.filter(StrokePoint(targetX, targetY, pressure))
        DrawingEngine.drawSegment(
            canvas = canvas,
            from = prev,
            to = pt,
            colorArgb = state.primaryColorArgb,
            tool = state.activeTool,
            settings = state.brushSettings,
            alphaLocked = layer.alphaLocked
        )
        lastStrokePoint = pt
        bumpCanvasVersion()
    }

    fun onDrawEnd() {
        val state = _uiState.value
        if (state.activeTool in listOf(
                DrawingTool.LINE, DrawingTool.DOTTED_LINE, DrawingTool.RECTANGLE,
                DrawingTool.CIRCLE, DrawingTool.ELLIPSE, DrawingTool.TWO_FOCUS_ELLIPSE,
                DrawingTool.TRIANGLE, DrawingTool.DIAMOND, DrawingTool.PENTAGON,
                DrawingTool.HEXAGON, DrawingTool.ARROW, DrawingTool.STAR
            )
        ) {
            val s = shapeStartPoint
            val e = shapeCurrentPoint
            val layer = activeLayer()
            if (s != null && e != null && layer != null && !layer.isLocked) {
                pushUndoSnapshot()
                val celKey = state.activeLayerId to state.currentFrameIndex
                val existingCel = state.cels[celKey]
                val (newKey, bmp) = bitmapStore.acquireMutable(
                    existingCel?.bitmapKey,
                    state.config.width,
                    state.config.height
                )
                val updatedCel = existingCel?.copy(bitmapKey = newKey) ?: CelModel(
                    id = UUID.randomUUID().toString(),
                    layerId = state.activeLayerId,
                    frameIndex = state.currentFrameIndex,
                    bitmapKey = newKey
                )
                DrawingEngine.drawShape(
                    canvas = Canvas(bmp),
                    tool = state.activeTool,
                    startX = s.x,
                    startY = s.y,
                    endX = e.x,
                    endY = e.y,
                    colorArgb = state.primaryColorArgb,
                    settings = state.brushSettings,
                    alphaLocked = layer.alphaLocked
                )
                _uiState.update {
                    it.copy(
                        cels = it.cels + (celKey to updatedCel),
                        canvasVersion = it.canvasVersion + 1
                    )
                }
                recordTimelapseStep()
            }
            shapeStartPoint = null
            shapeCurrentPoint = null
            return
        }

        val hadStroke = activeStrokeBitmapKey != null
        activeStrokeBitmapKey = null
        activeStrokeCanvas = null
        lastStrokePoint = null
        rulerStrokeAnchor = null
        strokeSmoother.reset()
        if (_uiState.value.snapGuides.isNotEmpty()) {
            _uiState.update { it.copy(snapGuides = emptyList()) }
        }
        if (hadStroke) {
            recordTimelapseStep()
            triggerAutoSave()
        }
    }

    fun cancelActiveStroke() {
        if (activeStrokeBitmapKey != null) {
            activeStrokeBitmapKey = null
            activeStrokeCanvas = null
            lastStrokePoint = null
            strokeSmoother.reset()
            undo()
        }
    }

    fun sampleColorLive(x: Int, y: Int) {
        val state = _uiState.value
        val frameCels = celsForFrame(state.cels, state.currentFrameIndex)
        val composite = LayerCompositor.compositeFrame(
            config = state.config,
            layers = state.layers,
            celsForFrame = frameCels,
            bitmapStore = bitmapStore,
            includeBackground = !state.config.transparentBackground
        )
        val picked = DrawingEngine.pickColor(composite, x, y)
        composite.recycle()
        if (picked != null && Color.alpha(picked) > 0) {
            _uiState.update { it.copy(livePickedColorArgb = picked) }
        }
    }

    fun commitLivePickedColor() {
        val picked = _uiState.value.livePickedColorArgb
        _uiState.update { it.copy(livePickedColorArgb = null) }
        if (picked != null) {
            setPrimaryColor(picked)
            showStatus("Picked #${Integer.toHexString(picked).uppercase()}")
        }
    }

    fun getShapePreview(): Pair<StrokePoint, StrokePoint>? {
        val s = shapeStartPoint ?: return null
        val e = shapeCurrentPoint ?: return null
        return s to e
    }

    fun sampleColorAt(x: Int, y: Int) {
        val state = _uiState.value
        val frameCels = celsForFrame(state.cels, state.currentFrameIndex)
        val composite = LayerCompositor.compositeFrame(
            config = state.config,
            layers = state.layers,
            celsForFrame = frameCels,
            bitmapStore = bitmapStore,
            includeBackground = !state.config.transparentBackground
        )
        val picked = DrawingEngine.pickColor(composite, x, y)
        composite.recycle()
        if (picked != null && Color.alpha(picked) > 0) {
            setPrimaryColor(picked)
            showStatus("Picked #${Integer.toHexString(picked).uppercase()}")
        }
    }

    private fun performFloodFill(x: Int, y: Int, erase: Boolean = false) {
        val state = _uiState.value
        val layer = activeLayer() ?: return
        val celKey = state.activeLayerId to state.currentFrameIndex
        val existingCel = state.cels[celKey]
        val (newKey, bmp) = bitmapStore.acquireMutable(
            existingCel?.bitmapKey,
            state.config.width,
            state.config.height
        )
        val sampleBmp = if (state.brushSettings.fillAllLayers && !erase) {
            LayerCompositor.compositeFrame(
                config = state.config,
                layers = state.layers,
                celsForFrame = celsForFrame(state.cels, state.currentFrameIndex),
                bitmapStore = bitmapStore,
                includeBackground = false
            )
        } else null

        DrawingEngine.floodFill(
            targetBitmap = bmp,
            sampleBitmap = sampleBmp,
            startX = x,
            startY = y,
            fillColorArgb = if (erase) Color.TRANSPARENT else state.primaryColorArgb,
            tolerance = state.brushSettings.fillTolerance,
            alphaLocked = if (erase) false else layer.alphaLocked
        )
        sampleBmp?.recycle()

        val updatedCel = existingCel?.copy(bitmapKey = newKey) ?: CelModel(
            id = UUID.randomUUID().toString(),
            layerId = state.activeLayerId,
            frameIndex = state.currentFrameIndex,
            bitmapKey = newKey
        )
        _uiState.update {
            it.copy(cels = it.cels + (celKey to updatedCel), canvasVersion = it.canvasVersion + 1)
        }
        recordTimelapseStep()
    }

    fun updateTransform(updater: (CelTransform) -> CelTransform) {
        val current = _uiState.value.activeTransform ?: currentCel()?.transform ?: CelTransform()
        _uiState.update { it.copy(activeTransform = updater(current)) }
    }

    fun nudgeTransform(dx: Float, dy: Float) {
        updateTransform { it.copy(translationX = it.translationX + dx, translationY = it.translationY + dy) }
    }

    fun toggleTransformSnap15() {
        _uiState.update { it.copy(transformSnap15Deg = !it.transformSnap15Deg) }
    }

    fun toggleSnapping() {
        _uiState.update { it.copy(snappingEnabled = !it.snappingEnabled, snapGuides = emptyList()) }
    }

    fun toggleRuler() {
        _uiState.update { it.copy(ruler = it.ruler.copy(enabled = !it.ruler.enabled)) }
    }

    fun moveRuler(dxRatio: Float, dyRatio: Float) {
        _uiState.update {
            it.copy(
                ruler = it.ruler.copy(
                    centerXRatio = (it.ruler.centerXRatio + dxRatio).coerceIn(0.05f, 0.95f),
                    centerYRatio = (it.ruler.centerYRatio + dyRatio).coerceIn(0.05f, 0.95f)
                )
            )
        }
    }

    fun rotateRuler(deltaDegrees: Float) {
        _uiState.update {
            val nextAngle = ((it.ruler.angleDegrees + deltaDegrees) % 360f + 360f) % 360f
            it.copy(ruler = it.ruler.copy(angleDegrees = nextAngle))
        }
    }

    fun setRulerAngle(degrees: Float) {
        _uiState.update {
            it.copy(ruler = it.ruler.copy(angleDegrees = degrees))
        }
    }

    fun resizeTransform(scaleFactor: Float) {
        updateTransform { t ->
            t.copy(
                scaleX = (t.scaleX * scaleFactor).coerceIn(0.1f, 8f),
                scaleY = (t.scaleY * scaleFactor).coerceIn(0.1f, 8f)
            )
        }
    }

    fun removeActiveCel() {
        val state = _uiState.value
        val celKey = state.activeLayerId to state.currentFrameIndex
        val cel = state.cels[celKey] ?: return
        pushUndoSnapshot()
        bitmapStore.release(cel.bitmapKey)
        _uiState.update {
            it.copy(
                cels = it.cels - celKey,
                activeTransform = null,
                snapGuides = emptyList(),
                canvasVersion = it.canvasVersion + 1,
                statusMessage = "Cleared layer cel"
            )
        }
    }

    fun commitTransform() {
        val state = _uiState.value
        val transform = state.activeTransform ?: return
        val celKey = state.activeLayerId to state.currentFrameIndex
        val cel = state.cels[celKey]
        val srcBmp = bitmapStore.get(cel?.bitmapKey)
        if (cel != null && srcBmp != null && !transform.isIdentity) {
            pushUndoSnapshot()
            val baked = LayerCompositor.bakeTransform(srcBmp, transform, state.config.width, state.config.height)
            val newKey = bitmapStore.putNew(baked)
            bitmapStore.release(cel.bitmapKey)
            val updatedCel = cel.copy(bitmapKey = newKey, transform = CelTransform())
            _uiState.update {
                it.copy(
                    cels = it.cels + (celKey to updatedCel),
                    activeTransform = null,
                    snapGuides = emptyList(),
                    canvasVersion = it.canvasVersion + 1
                )
            }
            recordTimelapseStep()
        } else {
            _uiState.update { it.copy(activeTransform = null, snapGuides = emptyList()) }
        }
    }

    fun cancelTransform() {
        _uiState.update { it.copy(activeTransform = null, snapGuides = emptyList()) }
    }

    fun selectLayer(layerId: String) {
        _uiState.update { it.copy(activeLayerId = layerId) }
    }

    fun addLayer() {
        pushUndoSnapshot()
        val state = _uiState.value
        if (state.layers.size >= 24) {
            showStatus("Soft limit: 24 layers reached for smooth performance")
        }
        val newLayer = LayerManager.createLayer("Layer ${state.layers.size + 1}")
        _uiState.update {
            it.copy(
                layers = it.layers + newLayer,
                activeLayerId = newLayer.id,
                canvasVersion = it.canvasVersion + 1
            )
        }
    }

    fun duplicateActiveLayer() {
        val state = _uiState.value
        val layer = activeLayer() ?: return
        pushUndoSnapshot()
        val copy = LayerManager.duplicateLayer(layer)
        val idx = state.layers.indexOfFirst { it.id == layer.id }
        val newLayers = state.layers.toMutableList().apply { add(idx + 1, copy) }
        val newCels = state.cels.toMutableMap()
        state.cels.filterKeys { it.first == layer.id }.forEach { (key, cel) ->
            val retained = bitmapStore.retain(cel.bitmapKey)
            newCels[copy.id to key.second] = cel.copy(
                id = UUID.randomUUID().toString(),
                layerId = copy.id,
                bitmapKey = retained
            )
        }
        _uiState.update {
            it.copy(
                layers = newLayers,
                activeLayerId = copy.id,
                cels = newCels,
                canvasVersion = it.canvasVersion + 1
            )
        }
    }

    fun deleteActiveLayer() {
        val state = _uiState.value
        if (state.layers.size <= 1) {
            showStatus("Cannot delete the last layer")
            return
        }
        val layer = activeLayer() ?: return
        pushUndoSnapshot()
        val newLayers = state.layers.filterNot { it.id == layer.id }
        val newCels = state.cels.toMutableMap()
        state.cels.filterKeys { it.first == layer.id }.forEach { (key, cel) ->
            bitmapStore.release(cel.bitmapKey)
            newCels.remove(key)
        }
        _uiState.update {
            it.copy(
                layers = newLayers,
                activeLayerId = newLayers.last().id,
                cels = newCels,
                canvasVersion = it.canvasVersion + 1
            )
        }
    }

    fun moveActiveLayer(delta: Int) {
        val state = _uiState.value
        val idx = state.layers.indexOfFirst { it.id == state.activeLayerId }
        val target = idx + delta
        if (idx !in state.layers.indices || target !in state.layers.indices) return
        pushUndoSnapshot()
        _uiState.update {
            it.copy(
                layers = LayerManager.reorderLayers(it.layers, idx, target),
                canvasVersion = it.canvasVersion + 1
            )
        }
    }

    fun mergeActiveLayerDown() {
        val state = _uiState.value
        val idx = state.layers.indexOfFirst { it.id == state.activeLayerId }
        if (idx <= 0) return
        pushUndoSnapshot()
        val topLayer = state.layers[idx]
        val bottomLayer = state.layers[idx - 1]
        val newCels = state.cels.toMutableMap()

        for (frame in state.frames) {
            val topCel = state.cels[topLayer.id to frame.index]
            val bottomCel = state.cels[bottomLayer.id to frame.index]
            if (topCel != null || bottomCel != null) {
                val mergedKey = LayerManager.mergeCelBitmaps(
                    state.config.width,
                    state.config.height,
                    bottomLayer,
                    bottomCel,
                    topLayer,
                    topCel,
                    bitmapStore
                )
                bitmapStore.release(topCel?.bitmapKey)
                bitmapStore.release(bottomCel?.bitmapKey)
                newCels.remove(topLayer.id to frame.index)
                if (mergedKey != null) {
                    newCels[bottomLayer.id to frame.index] = CelModel(
                        id = UUID.randomUUID().toString(),
                        layerId = bottomLayer.id,
                        frameIndex = frame.index,
                        bitmapKey = mergedKey
                    )
                }
            }
        }

        val newLayers = state.layers.toMutableList().apply { removeAt(idx) }
        _uiState.update {
            it.copy(
                layers = newLayers,
                activeLayerId = bottomLayer.id,
                cels = newCels,
                canvasVersion = it.canvasVersion + 1
            )
        }
    }

    fun updateLayer(layerId: String, updater: (LayerModel) -> LayerModel) {
        _uiState.update { state ->
            state.copy(
                layers = state.layers.map { if (it.id == layerId) updater(it) else it },
                canvasVersion = state.canvasVersion + 1
            )
        }
        triggerAutoSave()
    }

    fun selectFrame(index: Int) {
        val clamped = index.coerceIn(0, _uiState.value.frames.lastIndex)
        _uiState.update { it.copy(currentFrameIndex = clamped, activeTransform = null) }
    }

    fun addBlankFrame() {
        pushUndoSnapshot()
        val state = _uiState.value
        val (nextTimeline, insertedIdx) = AnimationEngine.addBlankFrame(
            TimelineState(state.frames, state.cels),
            state.currentFrameIndex
        )
        _uiState.update {
            it.copy(
                frames = nextTimeline.frames,
                cels = nextTimeline.cels,
                currentFrameIndex = insertedIdx,
                canvasVersion = it.canvasVersion + 1
            )
        }
    }

    fun insertEmptyFramesBulk(count: Int) {
        pushUndoSnapshot()
        val state = _uiState.value
        val nextTimeline = AnimationEngine.insertEmptyFrames(
            TimelineState(state.frames, state.cels),
            state.currentFrameIndex,
            count
        )
        _uiState.update {
            it.copy(
                frames = nextTimeline.frames,
                cels = nextTimeline.cels,
                canvasVersion = it.canvasVersion + 1
            )
        }
        showStatus("Added $count empty frames")
    }

    fun duplicateCurrentFrame(advancePlayhead: Boolean) {
        pushUndoSnapshot()
        val state = _uiState.value
        val (nextTimeline, dupIdx) = AnimationEngine.duplicateFrame(
            TimelineState(state.frames, state.cels),
            state.layers,
            state.currentFrameIndex,
            bitmapStore
        )
        _uiState.update {
            it.copy(
                frames = nextTimeline.frames,
                cels = nextTimeline.cels,
                currentFrameIndex = if (advancePlayhead) dupIdx else state.currentFrameIndex,
                canvasVersion = it.canvasVersion + 1
            )
        }
    }

    fun deleteCurrentFrame() {
        val state = _uiState.value
        if (state.frames.size <= 1) return
        pushUndoSnapshot()
        val (nextTimeline, nextIdx) = AnimationEngine.deleteFrame(
            TimelineState(state.frames, state.cels),
            state.currentFrameIndex,
            bitmapStore
        )
        _uiState.update {
            it.copy(
                frames = nextTimeline.frames,
                cels = nextTimeline.cels,
                currentFrameIndex = nextIdx,
                canvasVersion = it.canvasVersion + 1
            )
        }
    }

    fun setFrameDuration(frameIndex: Int, duration: Int) {
        pushUndoSnapshot()
        val state = _uiState.value
        val updated = AnimationEngine.setFrameDuration(
            TimelineState(state.frames, state.cels),
            frameIndex,
            duration
        )
        _uiState.update { it.copy(frames = updated.frames) }
    }

    fun toggleFrameSelection(index: Int) {
        val clamped = index.coerceIn(0, _uiState.value.frames.lastIndex)
        _uiState.update { state ->
            val cur = state.selectedFrameIndices
            val next = if (clamped in cur) cur - clamped else cur + clamped
            state.copy(selectedFrameIndices = next)
        }
    }

    fun duplicateFramesCount(targetIndices: Set<Int>, copies: Int) {
        val safeCopies = copies.coerceIn(1, 50)
        val sorted = targetIndices.filter { it in _uiState.value.frames.indices }.sorted()
        if (sorted.isEmpty()) return
        pushUndoSnapshot()
        var timeline = TimelineState(_uiState.value.frames, _uiState.value.cels)
        val layers = _uiState.value.layers
        var insertAnchor = sorted.last()
        repeat(safeCopies) {
            for (srcIdx in sorted) {
                val (nextTl, dupIdx) = AnimationEngine.duplicateFrame(
                    timeline,
                    layers,
                    srcIdx,
                    bitmapStore
                )
                timeline = nextTl
                insertAnchor = dupIdx
            }
        }
        _uiState.update {
            it.copy(
                frames = timeline.frames,
                cels = timeline.cels,
                currentFrameIndex = insertAnchor.coerceIn(0, timeline.frames.lastIndex),
                selectedFrameIndices = emptySet(),
                canvasVersion = it.canvasVersion + 1,
                statusMessage = "Duplicated ${sorted.size} frame(s) ×$safeCopies"
            )
        }
        triggerAutoSave()
    }

    fun deleteFrames(targetIndices: Set<Int>) {
        val state = _uiState.value
        val toDelete = targetIndices.filter { it in state.frames.indices }.sortedDescending()
        if (toDelete.isEmpty() || state.frames.size <= 1) return
        pushUndoSnapshot()
        var timeline = TimelineState(state.frames, state.cels)
        var nextIdx = state.currentFrameIndex
        for (idx in toDelete) {
            if (timeline.frames.size <= 1) break
            val (nextTl, sel) = AnimationEngine.deleteFrame(timeline, idx, bitmapStore)
            timeline = nextTl
            nextIdx = sel
        }
        _uiState.update {
            it.copy(
                frames = timeline.frames,
                cels = timeline.cels,
                currentFrameIndex = nextIdx,
                selectedFrameIndices = emptySet(),
                canvasVersion = it.canvasVersion + 1,
                statusMessage = "Deleted ${toDelete.size} frame(s)"
            )
        }
        triggerAutoSave()
    }

    fun clearFrameSelection() {
        _uiState.update { it.copy(selectedFrameIndices = emptySet()) }
    }

    fun reorderFrameGroupTo(targetIndex: Int) {
        val state = _uiState.value
        val group = if (state.selectedFrameIndices.isNotEmpty()) {
            state.selectedFrameIndices
        } else {
            setOf(state.currentFrameIndex)
        }
        pushUndoSnapshot()
        val (updated, newSelection) = AnimationEngine.reorderFrameGroup(
            TimelineState(state.frames, state.cels),
            group,
            targetIndex
        )
        val newCurrent = newSelection.firstOrNull() ?: targetIndex.coerceIn(0, updated.frames.lastIndex)
        _uiState.update {
            it.copy(
                frames = updated.frames,
                cels = updated.cels,
                currentFrameIndex = newCurrent,
                selectedFrameIndices = if (state.selectedFrameIndices.isNotEmpty()) newSelection else emptySet(),
                canvasVersion = it.canvasVersion + 1
            )
        }
    }

    fun importImageBitmap(source: Bitmap) {
        val state = _uiState.value
        val layer = activeLayer() ?: return
        if (layer.isLocked) {
            showStatus("Layer '${layer.name}' is locked")
            return
        }
        pushUndoSnapshot()
        val fitted = VideoImporter.formatFrameToAspectAndSize(source, state.config.width, state.config.height)
        val key = bitmapStore.putNew(fitted)
        val celKey = layer.id to state.currentFrameIndex
        bitmapStore.release(state.cels[celKey]?.bitmapKey)
        val cel = CelModel(
            id = UUID.randomUUID().toString(),
            layerId = layer.id,
            frameIndex = state.currentFrameIndex,
            bitmapKey = key
        )
        _uiState.update {
            it.copy(
                cels = it.cels + (celKey to cel),
                activeTransform = CelTransform(),
                canvasVersion = it.canvasVersion + 1,
                statusMessage = "Imported image to Frame ${state.currentFrameIndex + 1}"
            )
        }
        recordTimelapseStep()
    }

    fun loadVideoForImport(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val meta = VideoImporter.readMetadata(getApplication(), uri)
            if (meta == null) {
                showStatus("Could not read video metadata")
            } else {
                _uiState.update { it.copy(pendingVideoMeta = meta, videoImportProgress = null) }
            }
        }
    }

    fun dismissVideoImport() {
        _uiState.update { it.copy(pendingVideoMeta = null, videoImportProgress = null) }
    }

    fun confirmVideoImport(settings: VideoImportSettings) {
        val state = _uiState.value
        val meta = state.pendingVideoMeta ?: return
        val layer = activeLayer() ?: return
        _uiState.update { it.copy(videoImportProgress = 0f) }

        viewModelScope.launch(Dispatchers.IO) {
            val extracted = runCatching {
                VideoImporter.extractFrames(
                    context = getApplication(),
                    meta = meta,
                    settings = settings,
                    projectWidth = state.config.width,
                    projectHeight = state.config.height,
                    onProgress = { p -> _uiState.update { it.copy(videoImportProgress = p) } }
                )
            }.getOrNull()

            if (extracted.isNullOrEmpty()) {
                _uiState.update { it.copy(pendingVideoMeta = null, videoImportProgress = null) }
                showStatus("Video import failed")
                return@launch
            }

            withContext(Dispatchers.Main) {
                pushUndoSnapshot()
                var frames = _uiState.value.frames.toMutableList()
                val newCels = _uiState.value.cels.toMutableMap()
                val startFrame = _uiState.value.currentFrameIndex

                extracted.forEachIndexed { offset, bmp ->
                    val fIdx = startFrame + offset
                    while (fIdx >= frames.size) {
                        frames.add(FrameModel(index = frames.size))
                    }
                    val fitted = if (bmp.width == state.config.width && bmp.height == state.config.height) {
                        bmp
                    } else {
                        VideoImporter.formatFrameToAspectAndSize(bmp, state.config.width, state.config.height).also {
                            bmp.recycle()
                        }
                    }
                    val key = bitmapStore.putNew(fitted)
                    val celKey = layer.id to fIdx
                    bitmapStore.release(newCels[celKey]?.bitmapKey)
                    newCels[celKey] = CelModel(
                        id = UUID.randomUUID().toString(),
                        layerId = layer.id,
                        frameIndex = fIdx,
                        bitmapKey = key
                    )
                }

                _uiState.update {
                    it.copy(
                        frames = frames,
                        cels = newCels,
                        config = it.config.copy(fps = settings.fps.coerceIn(1, 120)),
                        pendingVideoMeta = null,
                        videoImportProgress = null,
                        canvasVersion = it.canvasVersion + 1,
                        statusMessage = "Imported ${extracted.size} video frames at ${settings.fps} FPS"
                    )
                }
                recordTimelapseStep()
            }
        }
    }

    fun changeFps(newFps: Int, strategy: FpsChangeStrategy) {
        val clamped = newFps.coerceIn(1, 120)
        val state = _uiState.value
        val updated = AnimationEngine.changeFps(
            TimelineState(state.frames, state.cels),
            state.config.fps,
            clamped,
            strategy
        )
        _uiState.update {
            it.copy(
                config = it.config.copy(fps = clamped),
                frames = updated.frames
            )
        }
    }

    fun updateOnionSkin(updater: (OnionSkinSettings) -> OnionSkinSettings) {
        _uiState.update { it.copy(onionSkin = updater(it.onionSkin)) }
    }

    fun setPlaybackMode(mode: PlaybackMode) {
        _uiState.update { it.copy(playbackMode = mode) }
    }

    fun setSpeedMultiplier(speed: Float) {
        _uiState.update { it.copy(speedMultiplier = speed) }
    }

    fun cycleTimeFormat() {
        val next = when (_uiState.value.timeFormat) {
            TimelineTimeFormat.FRAMES -> TimelineTimeFormat.SECONDS_FRAMES
            TimelineTimeFormat.SECONDS_FRAMES -> TimelineTimeFormat.TIMECODE
            TimelineTimeFormat.TIMECODE -> TimelineTimeFormat.FRAMES
        }
        _uiState.update { it.copy(timeFormat = next) }
    }

    fun togglePlayback() {
        if (_uiState.value.isPlaying) {
            stopPlayback()
        } else {
            startPlayback()
        }
    }

    private fun startPlayback() {
        playbackJob?.cancel()
        _uiState.update { it.copy(isPlaying = true) }
        playbackJob = viewModelScope.launch {
            var lastTick = System.nanoTime()
            while (isActive && _uiState.value.isPlaying) {
                val state = _uiState.value
                val frame = state.frames.getOrNull(state.currentFrameIndex)
                val hold = frame?.durationFrames ?: 1
                val effectiveFps = (state.config.fps * state.speedMultiplier).coerceIn(0.5f, 120f)
                val delayMs = ((1000f * hold) / effectiveFps).toLong().coerceAtLeast(8L)
                delay(delayMs)

                val now = System.nanoTime()
                val elapsedSec = (now - lastTick) / 1_000_000_000f
                lastTick = now
                val measuredFps = if (elapsedSec > 0f) (hold / elapsedSec) else effectiveFps

                val step = AnimationEngine.nextPlaybackStep(
                    state.currentFrameIndex,
                    state.frames.size,
                    state.playbackMode,
                    playbackDirection
                )
                if (step == null) {
                    stopPlayback()
                    break
                } else {
                    playbackDirection = step.second
                    _uiState.update { it.copy(currentFrameIndex = step.first, actualFps = measuredFps) }
                }
            }
        }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        _uiState.update { it.copy(isPlaying = false, actualFps = 0f) }
    }

    fun openScanForFrame(frameIndex: Int = _uiState.value.currentFrameIndex, frameByFrame: Boolean = false) {
        stopPlayback()
        _uiState.update {
            it.copy(
                showScanDialog = true,
                scanTargetFrame = frameIndex.coerceIn(0, it.frames.lastIndex),
                scanFrameByFrameMode = frameByFrame
            )
        }
    }

    fun closeScanDialog() {
        _uiState.update { it.copy(showScanDialog = false) }
    }

    fun updateScanSettings(updater: (ScanSettings) -> ScanSettings) {
        _uiState.update { it.copy(scanSettings = updater(it.scanSettings)) }
    }

    fun toggleFrameByFrameMode() {
        _uiState.update { it.copy(scanFrameByFrameMode = !it.scanFrameByFrameMode) }
    }

    suspend fun generateScanPreview(source: Bitmap): Bitmap = withContext(Dispatchers.Default) {
        val state = _uiState.value
        scanner.processPreview(source, state.config.width, state.config.height, state.scanSettings)
    }

    fun placeScannedBitmap(
        source: Bitmap,
        destination: ScanDestination,
        continueFrameByFrame: Boolean
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            val targetLayer = activeLayer() ?: LayerManager.createLayer("Scanned Layer").also { newL ->
                _uiState.update { it.copy(layers = listOf(newL), activeLayerId = newL.id) }
            }

            var targetFrame = state.scanTargetFrame
            var layers = _uiState.value.layers
            var frames = _uiState.value.frames
            var cels = _uiState.value.cels
            var layerId = targetLayer.id

            pushUndoSnapshot()

            when (destination) {
                ScanDestination.CURRENT_EMPTY_FRAME, ScanDestination.REPLACE_CURRENT_FRAME -> Unit
                ScanDestination.NEW_LAYER_CURRENT_FRAME -> {
                    val newLayer = LayerManager.createLayer("Scan ${layers.size + 1}")
                    layers = layers + newLayer
                    layerId = newLayer.id
                }
                ScanDestination.NEW_FRAME_AFTER -> {
                    val (tl, idx) = AnimationEngine.addBlankFrame(TimelineState(frames, cels), targetFrame)
                    frames = tl.frames
                    cels = tl.cels
                    targetFrame = idx
                }
                ScanDestination.FILL_EMPTY_RANGE -> {
                    val nextEmpty = AnimationEngine.findNextEmptyFrame(
                        TimelineState(frames, cels),
                        layerId,
                        targetFrame - 1
                    )
                    if (nextEmpty != null) {
                        targetFrame = nextEmpty
                    } else {
                        val (tl, idx) = AnimationEngine.addBlankFrame(TimelineState(frames, cels), frames.lastIndex)
                        frames = tl.frames
                        cels = tl.cels
                        targetFrame = idx
                    }
                }
            }

            val result = withContext(Dispatchers.Default) {
                scanner.scan(
                    source = source,
                    targetFrame = targetFrame,
                    targetLayerId = layerId,
                    targetWidth = state.config.width,
                    targetHeight = state.config.height,
                    settings = state.scanSettings,
                    bitmapStore = bitmapStore
                )
            }

            val newCels = cels.toMutableMap()
            newCels[layerId to targetFrame] = result.cel
            if (result.referenceBitmapKey != null) {
                val refLayer = LayerManager.createLayer("Scan Reference", LayerType.REFERENCE).copy(isVisible = false)
                layers = listOf(refLayer) + layers
                newCels[refLayer.id to targetFrame] = CelModel(
                    id = UUID.randomUUID().toString(),
                    layerId = refLayer.id,
                    frameIndex = targetFrame,
                    bitmapKey = result.referenceBitmapKey
                )
            }

            var nextTarget = targetFrame
            if (continueFrameByFrame) {
                val nextEmpty = AnimationEngine.findNextEmptyFrame(
                    TimelineState(frames, newCels),
                    layerId,
                    targetFrame
                )
                if (nextEmpty != null) {
                    nextTarget = nextEmpty
                } else {
                    val (tl, appendedIdx) = AnimationEngine.addBlankFrame(TimelineState(frames, newCels), frames.lastIndex)
                    frames = tl.frames
                    nextTarget = appendedIdx
                }
            }

            _uiState.update {
                it.copy(
                    layers = layers,
                    activeLayerId = layerId,
                    frames = frames,
                    cels = newCels,
                    currentFrameIndex = targetFrame,
                    scanTargetFrame = nextTarget,
                    lastCapturedFrameIndex = targetFrame,
                    showScanDialog = continueFrameByFrame,
                    activeTransform = if (!continueFrameByFrame) result.cel.transform else null,
                    canvasVersion = it.canvasVersion + 1,
                    statusMessage = "Placed scan into Frame ${targetFrame + 1}"
                )
            }
            recordTimelapseStep()
        }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(captureSnapshot())
        restoreSnapshot(prev)
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(captureSnapshot())
        restoreSnapshot(next)
    }

    private fun pushUndoSnapshot() {
        if (undoStack.size >= maxHistory) {
            val evicted = undoStack.removeFirst()
            releaseSnapshotBitmaps(evicted)
        }
        undoStack.addLast(captureSnapshot())
        redoStack.forEach { releaseSnapshotBitmaps(it) }
        redoStack.clear()
        _uiState.update { it.copy(hasUnsavedChanges = true) }
        updateHistoryFlags()
        triggerAutoSave()
    }

    private fun triggerAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(400L)
            val state = _uiState.value
            if (state.layers.isNotEmpty()) {
                runCatching {
                    ProjectStorage.saveRdraw(autosaveFile, state.config, state.layers, state.frames, state.cels, bitmapStore, state.timelapseSteps)
                    val safeName = state.config.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "project" }
                    val namedFile = File(projectsDir, "$safeName.rdraw")
                    ProjectStorage.saveRdraw(namedFile, state.config, state.layers, state.frames, state.cels, bitmapStore, state.timelapseSteps)
                }
            }
        }
    }

    private fun captureSnapshot(): HistorySnapshot {
        val state = _uiState.value
        val retainedCels = state.cels.mapValues { (_, cel) ->
            cel.copy(bitmapKey = bitmapStore.retain(cel.bitmapKey))
        }
        return HistorySnapshot(
            layers = state.layers,
            activeLayerId = state.activeLayerId,
            frames = state.frames,
            currentFrameIndex = state.currentFrameIndex,
            cels = retainedCels
        )
    }

    private fun restoreSnapshot(snapshot: HistorySnapshot) {
        _uiState.value.cels.values.forEach { bitmapStore.release(it.bitmapKey) }
        _uiState.update {
            it.copy(
                layers = snapshot.layers,
                activeLayerId = snapshot.activeLayerId,
                frames = snapshot.frames,
                currentFrameIndex = snapshot.currentFrameIndex.coerceIn(0, snapshot.frames.lastIndex),
                cels = snapshot.cels,
                activeTransform = null,
                canvasVersion = it.canvasVersion + 1
            )
        }
        updateHistoryFlags()
    }

    private fun releaseSnapshotBitmaps(snapshot: HistorySnapshot) {
        snapshot.cels.values.forEach { bitmapStore.release(it.bitmapKey) }
    }

    private fun clearHistory() {
        undoStack.forEach { releaseSnapshotBitmaps(it) }
        redoStack.forEach { releaseSnapshotBitmaps(it) }
        undoStack.clear()
        redoStack.clear()
    }

    private fun updateHistoryFlags() {
        _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty()) }
    }

    fun openExportDialog() = _uiState.update { it.copy(showExportDialog = true, exportProgress = null, lastExportedFile = null) }
    fun closeExportDialog() = _uiState.update { it.copy(showExportDialog = false) }

    fun runExport(settings: ExportSettings) {
        val state = _uiState.value
        val safeName = state.config.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "retro_draw" }
        val outFile = File(exportsDir, "${safeName}_v1.0.1.${settings.format.extension}")
        _uiState.update { it.copy(exportProgress = 0f, lastExportedFile = null) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                ExportManager.exportProject(
                    outputFile = outFile,
                    settings = settings,
                    config = state.config,
                    layers = state.layers,
                    frames = state.frames,
                    cels = state.cels,
                    bitmapStore = bitmapStore,
                    currentFrameIndex = state.currentFrameIndex,
                    onProgress = { p -> _uiState.update { it.copy(exportProgress = p) } }
                )
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        exportProgress = 1f,
                        lastExportedFile = outFile,
                        statusMessage = "Exported ${outFile.name}"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        exportProgress = null,
                        statusMessage = "Export failed: ${err.message}"
                    )
                }
            }
        }
    }

    fun saveCurrentProject() {
        val state = _uiState.value
        val safeName = state.config.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "project" }
        val file = File(projectsDir, "$safeName.rdraw")
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                ProjectStorage.saveRdraw(file, state.config, state.layers, state.frames, state.cels, bitmapStore, state.timelapseSteps)
            }.onSuccess {
                refreshSavedProjects()
                _uiState.update { it.copy(hasUnsavedChanges = false) }
                showStatus("Saved ${file.name}")
            }.onFailure {
                showStatus("Save failed: ${it.message}")
            }
        }
    }

    fun loadProject(file: File) {
        stopPlayback()
        clearHistory()
        bitmapStore.clear()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                ProjectStorage.loadRdraw(file, bitmapStore)
            }.onSuccess { loaded ->
                _uiState.update {
                    it.copy(
                        config = loaded.config,
                        layers = loaded.layers,
                        activeLayerId = loaded.layers.lastOrNull()?.id ?: "",
                        frames = loaded.frames,
                        currentFrameIndex = 0,
                        cels = loaded.cels,
                        timelapseSteps = loaded.timelapseFrames,
                        showProjectsDialog = false,
                        showGallery = false,
                        hasUnsavedChanges = false,
                        canUndo = false,
                        canRedo = false,
                        canvasVersion = it.canvasVersion + 1,
                        statusMessage = "Opened ${loaded.config.name}"
                    )
                }
            }
        }
    }

    fun openGallery(discardChanges: Boolean = false) {
        stopPlayback()
        refreshSavedProjects()
        _uiState.update {
            it.copy(
                showGallery = true,
                hasUnsavedChanges = if (discardChanges) false else it.hasUnsavedChanges
            )
        }
    }

    fun closeGallery() = _uiState.update { it.copy(showGallery = false) }

    fun duplicateProjectFile(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                ProjectStorage.duplicateProjectFile(file, projectsDir)
            }.onSuccess {
                refreshSavedProjects()
                showStatus("Project duplicated")
            }.onFailure {
                showStatus("Duplicate failed: ${it.message}")
            }
        }
    }

    fun renameProjectFile(file: File, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                ProjectStorage.renameProjectFile(file, newName)
            }.onSuccess {
                refreshSavedProjects()
                showStatus("Renamed to $newName")
            }.onFailure {
                showStatus("Rename failed: ${it.message}")
            }
        }
    }

    fun deleteProjectFile(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            if (file.exists()) file.delete()
            refreshSavedProjects()
            showStatus("Project deleted")
        }
    }

    fun openTimelapse() = _uiState.update { it.copy(showTimelapseDialog = true) }
    fun closeTimelapse() = _uiState.update { it.copy(showTimelapseDialog = false) }

    private fun recordTimelapseStep() {
        val state = _uiState.value
        val frameIndex = state.currentFrameIndex
        viewModelScope.launch(Dispatchers.Default) {
            runCatching {
                val full = LayerCompositor.compositeFrame(
                    config = state.config,
                    layers = state.layers,
                    celsForFrame = celsForFrame(state.cels, frameIndex),
                    bitmapStore = bitmapStore,
                    includeBackground = !state.config.transparentBackground
                )
                val targetW = 480.coerceAtMost(full.width)
                val targetH = ((full.height.toFloat() / full.width) * targetW).roundToInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(full, targetW, targetH, true)
                full.recycle()
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 78, baos)
                scaled.recycle()
                val bytes = baos.toByteArray()
                _uiState.update { cur ->
                    val list = if (cur.timelapseSteps.size >= 300) {
                        cur.timelapseSteps.drop(1) + bytes
                    } else {
                        cur.timelapseSteps + bytes
                    }
                    cur.copy(timelapseSteps = list)
                }
            }
        }
    }

    fun openProjectsDialog() {
        refreshSavedProjects()
        _uiState.update { it.copy(showProjectsDialog = true) }
    }

    fun closeProjectsDialog() = _uiState.update { it.copy(showProjectsDialog = false) }

    private fun refreshSavedProjects() {
        val files = projectsDir.listFiles { f -> f.extension == "rdraw" && f.name != "autosave.rdraw" }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
        val summaries = files.mapNotNull { ProjectStorage.readSummary(it) }
        _uiState.update { it.copy(savedProjects = files, projectSummaries = summaries) }
    }

    private fun startAutosaveLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(15_000L)
                val state = _uiState.value
                if (state.layers.isNotEmpty()) {
                    runCatching {
                        ProjectStorage.saveRdraw(autosaveFile, state.config, state.layers, state.frames, state.cels, bitmapStore, state.timelapseSteps)
                        val safeName = state.config.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "project" }
                        val namedFile = File(projectsDir, "$safeName.rdraw")
                        ProjectStorage.saveRdraw(namedFile, state.config, state.layers, state.frames, state.cels, bitmapStore, state.timelapseSteps)
                    }
                }
            }
        }
    }

    fun renderExportPreviewFrame(frameIndex: Int, includeBackground: Boolean): Bitmap {
        val state = _uiState.value
        val full = LayerCompositor.compositeFrame(
            config = state.config,
            layers = state.layers,
            celsForFrame = celsForFrame(state.cels, frameIndex.coerceIn(0, state.frames.lastIndex)),
            bitmapStore = bitmapStore,
            includeBackground = includeBackground
        )
        val targetW = 480.coerceAtMost(full.width)
        val targetH = ((full.height.toFloat() / full.width) * targetW).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(full, targetW, targetH, true)
        full.recycle()
        return scaled
    }

    fun renderFrameThumbnail(frameIndex: Int, thumbWidth: Int = 96, thumbHeight: Int = 64): Bitmap {
        val state = _uiState.value
        val full = LayerCompositor.compositeFrame(
            config = state.config,
            layers = state.layers,
            celsForFrame = celsForFrame(state.cels, frameIndex),
            bitmapStore = bitmapStore,
            includeBackground = !state.config.transparentBackground
        )
        val scaled = Bitmap.createScaledBitmap(full, thumbWidth, thumbHeight, true)
        full.recycle()
        return scaled
    }

    fun isCelEmpty(layerId: String = _uiState.value.activeLayerId, frameIndex: Int = _uiState.value.currentFrameIndex): Boolean {
        val cel = _uiState.value.cels[layerId to frameIndex]
        return cel == null || cel.isEmpty
    }

    fun clearStatus() = _uiState.update { it.copy(statusMessage = null) }

    private fun showStatus(msg: String) = _uiState.update { it.copy(statusMessage = msg) }
    private fun bumpCanvasVersion() = _uiState.update { it.copy(canvasVersion = it.canvasVersion + 1) }
    private fun activeLayer(): LayerModel? = _uiState.value.layers.find { it.id == _uiState.value.activeLayerId }
    private fun currentCel(): CelModel? = _uiState.value.cels[_uiState.value.activeLayerId to _uiState.value.currentFrameIndex]

    private fun celsForFrame(cels: Map<Pair<String, Int>, CelModel>, frameIndex: Int): Map<String, CelModel> {
        val map = HashMap<String, CelModel>()
        for ((key, cel) in cels) {
            if (key.second == frameIndex) map[key.first] = cel
        }
        return map
    }
}
