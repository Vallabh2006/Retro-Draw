package com.retrodraw.app.ui

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.retrodraw.app.R
import com.retrodraw.core.model.DrawingTool
import com.retrodraw.core.model.PlaybackMode
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var inspectorTab by remember { mutableIntStateOf(0) }
    var showMobileInspector by remember { mutableStateOf(false) }
    var showLandscapeInspector by remember { mutableStateOf(false) }
    var showWikiDialog by remember { mutableStateOf(false) }
    var showStartupSplash by remember { mutableStateOf(true) }
    var showUnsavedExitDialog by remember { mutableStateOf(false) }

    fun showTooltip(name: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(name, duration = SnackbarDuration.Short)
        }
    }

    val imageImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, _, _ -> decoder.isMutableRequired = true }
                } else {
                    @Suppress("DEPRECATION")
                    BitmapFactory.decodeStream(context.contentResolver.openInputStream(uri))
                }
                if (bmp != null) viewModel.importImageBitmap(bmp)
            }
        }
    }

    val videoImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.loadVideoForImport(uri)
        }
    }

    fun attemptBackToGallery() {
        if (state.hasUnsavedChanges) {
            showUnsavedExitDialog = true
        } else {
            viewModel.openGallery()
        }
    }

    BackHandler(
        enabled = !state.showGallery || state.showProjectsDialog || state.showExportDialog ||
            state.showScanDialog || state.showTimelapseDialog || showWikiDialog ||
            showMobileInspector || showLandscapeInspector
    ) {
        when {
            state.showScanDialog -> viewModel.closeScanDialog()
            state.showExportDialog -> viewModel.closeExportDialog()
            state.showProjectsDialog -> viewModel.closeProjectsDialog()
            state.showTimelapseDialog -> viewModel.closeTimelapse()
            showWikiDialog -> showWikiDialog = false
            showMobileInspector -> showMobileInspector = false
            showLandscapeInspector -> showLandscapeInspector = false
            state.activeTransform != null -> viewModel.cancelTransform()
            !state.showGallery -> attemptBackToGallery()
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatus()
    }

    if (state.showGallery && !showStartupSplash) {
        ProjectsGalleryScreen(
            summaries = state.projectSummaries,
            hasActiveCanvas = state.layers.isNotEmpty(),
            onResumeCanvas = viewModel::closeGallery,
            onCreateNewDialog = viewModel::openProjectsDialog,
            onOpenProject = viewModel::loadProject,
            onDuplicateProject = viewModel::duplicateProjectFile,
            onRenameProject = viewModel::renameProjectFile,
            onDeleteProject = viewModel::deleteProjectFile
        )
    } else {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopStudioBar(
                    state = state,
                    onOpenGallery = ::attemptBackToGallery,
                    onOpenProjects = viewModel::openProjectsDialog,
                    onSave = viewModel::saveCurrentProject,
                    onExport = viewModel::openExportDialog,
                    onOpenTimelapse = viewModel::openTimelapse,
                    onMirrorH = viewModel::toggleMirrorH,
                    onToggleTheme = viewModel::toggleTheme,
                    onOpenWiki = { showWikiDialog = true },
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onImportImage = { imageImportLauncher.launch("image/*") },
                    onImportVideo = { videoImportLauncher.launch("video/*") },
                    onOpenScan = { viewModel.openScanForFrame(state.currentFrameIndex, frameByFrame = false) },
                    onShowTooltip = ::showTooltip
                )
            }
        ) { padding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                val isLandscapeCompact = maxWidth > maxHeight && maxHeight < 540.dp
                val isWideTablet = maxWidth >= 840.dp && maxHeight >= 540.dp
                val showInlineInspector = isWideTablet

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (isWideTablet) {
                            ToolRail(
                                activeTool = state.activeTool,
                                primaryColor = state.primaryColorArgb,
                                rulerEnabled = state.ruler.enabled,
                                onSelectTool = viewModel::selectTool,
                                onToggleRuler = viewModel::toggleRuler,
                                onOpenColor = {
                                    inspectorTab = 1
                                    if (!showInlineInspector) showMobileInspector = true
                                },
                                onOpenSettings = {
                                    inspectorTab = 0
                                    if (!showInlineInspector) showMobileInspector = true
                                },
                                onOpenLayers = {
                                    inspectorTab = 2
                                    if (!showInlineInspector) showMobileInspector = true
                                },
                                showInspectorShortcuts = !showInlineInspector,
                                onShowTooltip = ::showTooltip,
                                modifier = Modifier
                                    .width(48.dp)
                                    .fillMaxHeight()
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            DrawingCanvasArea(
                                state = state,
                                bitmapStore = viewModel.bitmapStore,
                                shapePreviewProvider = viewModel::getShapePreview,
                                onDrawStart = viewModel::onDrawStart,
                                onDrawMove = viewModel::onDrawMove,
                                onDrawEnd = viewModel::onDrawEnd,
                                onCancelActiveStroke = viewModel::cancelActiveStroke,
                                onSampleColorLive = viewModel::sampleColorLive,
                                onCommitLivePickedColor = viewModel::commitLivePickedColor,
                                onEyedropper = viewModel::sampleColorAt,
                                onUndo = viewModel::undo,
                                onRedo = viewModel::redo,
                                onPrevFrame = { viewModel.selectFrame((state.currentFrameIndex - 1).coerceAtLeast(0)) },
                                onNextFrame = { viewModel.selectFrame((state.currentFrameIndex + 1).coerceAtMost(state.frames.lastIndex)) },
                                onUpdateTransform = viewModel::updateTransform,
                                onNudgeTransform = viewModel::nudgeTransform,
                                onResizeTransform = viewModel::resizeTransform,
                                onRemoveActiveCel = viewModel::removeActiveCel,
                                onToggleSnapping = viewModel::toggleSnapping,
                                onToggleSnap15 = viewModel::toggleTransformSnap15,
                                onCommitTransform = viewModel::commitTransform,
                                onCancelTransform = viewModel::cancelTransform,
                                onMoveRuler = viewModel::moveRuler,
                                onRotateRuler = viewModel::rotateRuler,
                                onSetRulerAngle = viewModel::setRulerAngle,
                                onCloseRuler = viewModel::toggleRuler
                            )

                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp),
                                shape = CrispCorner,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    IconButton(
                                        onClick = viewModel::undo,
                                        enabled = state.canUndo,
                                        modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()
                                    ) {
                                        Icon(
                                            Icons.Default.Undo,
                                            contentDescription = "Undo",
                                            tint = if (state.canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = viewModel::redo,
                                        enabled = state.canRedo,
                                        modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()
                                    ) {
                                        Icon(
                                            Icons.Default.Redo,
                                            contentDescription = "Redo",
                                            tint = if (state.canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "${state.brushSettings.size.roundToInt()}px · ${(state.brushSettings.opacity * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier
                                            .clickable {
                                                inspectorTab = 0
                                                if (isLandscapeCompact) {
                                                    showLandscapeInspector = true
                                                } else if (!showInlineInspector) {
                                                    showMobileInspector = true
                                                }
                                            }
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (isLandscapeCompact) {
                            if (showLandscapeInspector) {
                                Surface(
                                    modifier = Modifier
                                        .width(248.dp)
                                        .fillMaxHeight(),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    InspectorContent(
                                        state = state,
                                        selectedTab = inspectorTab,
                                        onSelectTab = { inspectorTab = it },
                                        viewModel = viewModel,
                                        onClosePanel = { showLandscapeInspector = false }
                                    )
                                }
                            } else {
                                TimelineBar(
                                    state = state,
                                    renderThumbnail = { idx -> viewModel.renderFrameThumbnail(idx) },
                                    onSelectFrame = viewModel::selectFrame,
                                    onToggleFrameSelection = viewModel::toggleFrameSelection,
                                    onClearFrameSelection = viewModel::clearFrameSelection,
                                    onReorderFrameGroup = viewModel::reorderFrameGroupTo,
                                    onDuplicateFramesCount = viewModel::duplicateFramesCount,
                                    onDeleteFrames = viewModel::deleteFrames,
                                    onTogglePlayback = viewModel::togglePlayback,
                                    onStopPlayback = viewModel::stopPlayback,
                                    onAddBlankFrame = viewModel::addBlankFrame,
                                    onDuplicateFrame = viewModel::duplicateCurrentFrame,
                                    onDeleteFrame = viewModel::deleteCurrentFrame,
                                    onChangeFps = viewModel::changeFps,
                                    onUpdateOnionSkin = viewModel::updateOnionSkin,
                                    onCyclePlaybackMode = {
                                        val modes = PlaybackMode.entries
                                        val next = modes[(modes.indexOf(state.playbackMode) + 1) % modes.size]
                                        viewModel.setPlaybackMode(next)
                                    },
                                    onCycleSpeed = {
                                        val speeds = listOf(0.25f, 0.5f, 1f, 2f)
                                        val idx = speeds.indexOfFirst { it == state.speedMultiplier }
                                        viewModel.setSpeedMultiplier(speeds[(idx + 1) % speeds.size])
                                    },
                                    vertical = true,
                                    modifier = Modifier
                                        .width(116.dp)
                                        .fillMaxHeight()
                                )
                            }
                        }

                        if (showInlineInspector) {
                            Surface(
                                modifier = Modifier
                                    .width(264.dp)
                                    .fillMaxHeight(),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                InspectorContent(
                                    state = state,
                                    selectedTab = inspectorTab,
                                    onSelectTab = { inspectorTab = it },
                                    viewModel = viewModel
                                )
                            }
                        }
                    }

                    if (isLandscapeCompact) {
                        if (state.isPlaying) {
                            LandscapePlaybackBar(
                                state = state,
                                onTogglePlayback = viewModel::togglePlayback,
                                onStopPlayback = viewModel::stopPlayback,
                                onCycleSpeed = {
                                    val speeds = listOf(0.25f, 0.5f, 1f, 2f)
                                    val idx = speeds.indexOfFirst { it == state.speedMultiplier }
                                    viewModel.setSpeedMultiplier(speeds[(idx + 1) % speeds.size])
                                },
                                onCyclePlaybackMode = {
                                    val modes = PlaybackMode.entries
                                    val next = modes[(modes.indexOf(state.playbackMode) + 1) % modes.size]
                                    viewModel.setPlaybackMode(next)
                                }
                            )
                        } else {
                            LandscapeBottomToolBar(
                                activeTool = state.activeTool,
                                primaryColor = state.primaryColorArgb,
                                rulerEnabled = state.ruler.enabled,
                                showInspector = showLandscapeInspector,
                                inspectorTab = inspectorTab,
                                onSelectTool = viewModel::selectTool,
                                onToggleRuler = viewModel::toggleRuler,
                                onOpenPanel = { tab ->
                                    if (showLandscapeInspector && inspectorTab == tab) {
                                        showLandscapeInspector = false
                                    } else {
                                        inspectorTab = tab
                                        showLandscapeInspector = true
                                    }
                                },
                                onShowFrames = { showLandscapeInspector = false },
                                onShowTooltip = ::showTooltip
                            )
                        }
                    } else {
                        TimelineBar(
                            state = state,
                            renderThumbnail = { idx -> viewModel.renderFrameThumbnail(idx) },
                            onSelectFrame = viewModel::selectFrame,
                            onToggleFrameSelection = viewModel::toggleFrameSelection,
                            onClearFrameSelection = viewModel::clearFrameSelection,
                            onReorderFrameGroup = viewModel::reorderFrameGroupTo,
                            onDuplicateFramesCount = viewModel::duplicateFramesCount,
                            onDeleteFrames = viewModel::deleteFrames,
                            onTogglePlayback = viewModel::togglePlayback,
                            onStopPlayback = viewModel::stopPlayback,
                            onAddBlankFrame = viewModel::addBlankFrame,
                            onDuplicateFrame = viewModel::duplicateCurrentFrame,
                            onDeleteFrame = viewModel::deleteCurrentFrame,
                            onChangeFps = viewModel::changeFps,
                            onUpdateOnionSkin = viewModel::updateOnionSkin,
                            onCyclePlaybackMode = {
                                val modes = PlaybackMode.entries
                                val next = modes[(modes.indexOf(state.playbackMode) + 1) % modes.size]
                                viewModel.setPlaybackMode(next)
                            },
                            onCycleSpeed = {
                                val speeds = listOf(0.25f, 0.5f, 1f, 2f)
                                val idx = speeds.indexOfFirst { it == state.speedMultiplier }
                                viewModel.setSpeedMultiplier(speeds[(idx + 1) % speeds.size])
                            },
                            vertical = false
                        )
                        if (!isWideTablet) {
                            PortraitBottomToolBar(
                                activeTool = state.activeTool,
                                primaryColor = state.primaryColorArgb,
                                rulerEnabled = state.ruler.enabled,
                                onSelectTool = viewModel::selectTool,
                                onToggleRuler = viewModel::toggleRuler,
                                onOpenPanel = { tab ->
                                    inspectorTab = tab
                                    showMobileInspector = true
                                },
                                onShowTooltip = ::showTooltip
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMobileInspector) {
        ModalBottomSheet(
            onDismissRequest = { showMobileInspector = false },
            modifier = Modifier.statusBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .height(380.dp)
                    .navigationBarsPadding()
            ) {
                InspectorContent(
                    state = state,
                    selectedTab = inspectorTab,
                    onSelectTab = { inspectorTab = it },
                    viewModel = viewModel,
                    onClosePanel = { showMobileInspector = false }
                )
            }
        }
    }

    if (state.showScanDialog) {
        val prevFrameIdx = (state.scanTargetFrame - 1).takeIf { it >= 0 }
        val prevBmp = remember(prevFrameIdx, state.canvasVersion) {
            prevFrameIdx?.let { viewModel.renderFrameThumbnail(it, state.config.width / 2, state.config.height / 2) }
        }
        PaperScanDialog(
            state = state,
            previousFrameBitmap = prevBmp,
            onDismiss = viewModel::closeScanDialog,
            onUpdateSettings = viewModel::updateScanSettings,
            onToggleFrameByFrame = viewModel::toggleFrameByFrameMode,
            onGeneratePreview = viewModel::generateScanPreview,
            onPlaceScan = viewModel::placeScannedBitmap
        )
    }

    if (state.showExportDialog) {
        ExportDialog(
            state = state,
            renderPreviewFrame = viewModel::renderExportPreviewFrame,
            onDismiss = viewModel::closeExportDialog,
            onExport = viewModel::runExport
        )
    }

    if (state.showProjectsDialog) {
        ProjectsDialog(
            savedProjects = state.savedProjects,
            onDismiss = viewModel::closeProjectsDialog,
            onCreateNew = viewModel::createNewProject,
            onOpenProject = viewModel::loadProject
        )
    }

    if (showWikiDialog) {
        WikiDialog(onDismiss = { showWikiDialog = false })
    }

    if (state.showTimelapseDialog) {
        TimelapseDialog(
            steps = state.timelapseSteps,
            onDismiss = viewModel::closeTimelapse
        )
    }

    state.pendingVideoMeta?.let { meta ->
        VideoImportDialog(
            metadata = meta,
            projectWidth = state.config.width,
            projectHeight = state.config.height,
            importProgress = state.videoImportProgress,
            onDismiss = viewModel::dismissVideoImport,
            onConfirmImport = viewModel::confirmVideoImport
        )
    }

    if (showUnsavedExitDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedExitDialog = false },
            shape = SharpCorner,
            title = { Text("Unsaved Changes") },
            text = { Text("Save changes to '${state.config.name}' before returning to the gallery?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCurrentProject()
                        showUnsavedExitDialog = false
                        viewModel.openGallery()
                    },
                    shape = SharpCorner
                ) { Text("Save & Exit") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = { showUnsavedExitDialog = false },
                        shape = SharpCorner
                    ) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            showUnsavedExitDialog = false
                            viewModel.openGallery(discardChanges = true)
                        },
                        shape = SharpCorner
                    ) { Text("Discard") }
                }
            }
        )
    }

    StartupAnimationOverlay(
        visible = showStartupSplash,
        onFinished = { showStartupSplash = false }
    )
}

@Composable
private fun TopStudioBar(
    state: StudioUiState,
    onOpenGallery: () -> Unit,
    onOpenProjects: () -> Unit,
    onSave: () -> Unit,
    onExport: () -> Unit,
    onOpenTimelapse: () -> Unit,
    onMirrorH: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenWiki: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onImportImage: () -> Unit,
    onImportVideo: () -> Unit,
    onOpenScan: () -> Unit,
    onShowTooltip: (String) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var importMenuExpanded by remember { mutableStateOf(false) }

    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(easedIndigoGradient(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.primary))
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Image(
                    painter = painterResource(R.drawable.retro_logo),
                    contentDescription = "Retro Draw Logo",
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CrispCorner)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = state.config.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()
                    ) {
                        Icon(Icons.Default.MoreVert, "Menu", modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(text = { Text("Projects Gallery") }, onClick = { menuExpanded = false; onOpenGallery() })
                        DropdownMenuItem(text = { Text("New Canvas") }, onClick = { menuExpanded = false; onOpenProjects() })
                        DropdownMenuItem(text = { Text("Save .rdraw Project") }, onClick = { menuExpanded = false; onSave() })
                        DropdownMenuItem(text = { Text("Export Image / GIF / MP4") }, onClick = { menuExpanded = false; onExport() })
                        DropdownMenuItem(text = { Text("Watch Drawing Timelapse") }, onClick = { menuExpanded = false; onOpenTimelapse() })
                        DropdownMenuItem(text = { Text(if (state.mirrorHorizontal) "Unmirror Canvas" else "Mirror Canvas") }, onClick = { menuExpanded = false; onMirrorH() })
                        DropdownMenuItem(text = { Text(if (state.darkTheme) "Light Gray Theme" else "Dark Gray Theme") }, onClick = { menuExpanded = false; onToggleTheme() })
                        DropdownMenuItem(text = { Text("Open Guide") }, onClick = { menuExpanded = false; onOpenWiki() })
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onUndo,
                    enabled = state.canUndo,
                    modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()
                ) {
                    Icon(
                        Icons.Default.Undo,
                        contentDescription = "Undo",
                        tint = if (state.canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = state.canRedo,
                    modifier = Modifier.size(34.dp).alwaysVisibleFocusRing()
                ) {
                    Icon(
                        Icons.Default.Redo,
                        contentDescription = "Redo",
                        tint = if (state.canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Box {
                    Button(
                        onClick = { importMenuExpanded = true },
                        shape = SharpCorner,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.height(34.dp).alwaysVisibleFocusRing()
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, "Import", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    }
                    DropdownMenu(expanded = importMenuExpanded, onDismissRequest = { importMenuExpanded = false }) {
                        DropdownMenuItem(text = { Text("Import Image") }, onClick = { importMenuExpanded = false; onImportImage() })
                        DropdownMenuItem(text = { Text("Import Video") }, onClick = { importMenuExpanded = false; onImportVideo() })
                        DropdownMenuItem(text = { Text("Camera / Paper Scan") }, onClick = { importMenuExpanded = false; onOpenScan() })
                    }
                }
            }
        }
    }
}

@Composable
private fun LandscapeBottomToolBar(
    activeTool: DrawingTool,
    primaryColor: Int,
    rulerEnabled: Boolean,
    showInspector: Boolean,
    inspectorTab: Int,
    onSelectTool: (DrawingTool) -> Unit,
    onToggleRuler: () -> Unit,
    onOpenPanel: (Int) -> Unit,
    onShowFrames: () -> Unit,
    onShowTooltip: (String) -> Unit
) {
    val drawGroup = listOf(
        DrawingTool.BRUSH to Icons.Default.Brush,
        DrawingTool.PENCIL to Icons.Default.Edit,
        DrawingTool.ERASER to Icons.Default.AutoFixHigh
    )
    val fillPickGroup = listOf(
        DrawingTool.FILL_BUCKET to Icons.Default.FormatColorFill,
        DrawingTool.REVERSE_BUCKET to Icons.Default.AutoFixHigh,
        DrawingTool.EYEDROPPER to Icons.Default.Colorize
    )
    val shapeGroup = listOf(
        DrawingTool.LINE to Icons.Default.HorizontalRule,
        DrawingTool.DOTTED_LINE to Icons.Default.HorizontalRule,
        DrawingTool.CIRCLE to Icons.Default.RadioButtonUnchecked,
        DrawingTool.ELLIPSE to Icons.Default.RadioButtonUnchecked,
        DrawingTool.TWO_FOCUS_ELLIPSE to Icons.Default.RadioButtonUnchecked,
        DrawingTool.RECTANGLE to Icons.Default.CropSquare,
        DrawingTool.TRIANGLE to Icons.Default.CropSquare,
        DrawingTool.DIAMOND to Icons.Default.CropSquare,
        DrawingTool.PENTAGON to Icons.Default.CropSquare,
        DrawingTool.HEXAGON to Icons.Default.CropSquare,
        DrawingTool.ARROW to Icons.Default.HorizontalRule,
        DrawingTool.STAR to Icons.Default.CropSquare
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GroupedToolButton(drawGroup, activeTool, onSelectTool, onShowTooltip)
            GroupedToolButton(fillPickGroup, activeTool, onSelectTool, onShowTooltip)
            GroupedToolButton(shapeGroup, activeTool, onSelectTool, onShowTooltip)
            ToolButton(Icons.Default.Straighten, "Ruler", rulerEnabled, onToggleRuler, onShowTooltip)
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CrispCorner)
                    .background(Color(primaryColor))
                    .border(2.dp, MaterialTheme.colorScheme.onSurface, CrispCorner)
                    .alwaysVisibleFocusRing()
                    .clickable { onOpenPanel(1) }
            )
            ToolButton(Icons.Default.Tune, "Brush & Settings", showInspector && inspectorTab == 0, { onOpenPanel(0) }, onShowTooltip)
            ToolButton(Icons.Default.Layers, "Layers", showInspector && inspectorTab == 2, { onOpenPanel(2) }, onShowTooltip)
            ToolButton(Icons.Default.ViewCarousel, "Frames Strip", !showInspector, onShowFrames, onShowTooltip)
        }
    }
}

@Composable
private fun PortraitBottomToolBar(
    activeTool: DrawingTool,
    primaryColor: Int,
    rulerEnabled: Boolean,
    onSelectTool: (DrawingTool) -> Unit,
    onToggleRuler: () -> Unit,
    onOpenPanel: (Int) -> Unit,
    onShowTooltip: (String) -> Unit
) {
    val drawGroup = listOf(
        DrawingTool.BRUSH to Icons.Default.Brush,
        DrawingTool.PENCIL to Icons.Default.Edit,
        DrawingTool.ERASER to Icons.Default.AutoFixHigh
    )
    val fillPickGroup = listOf(
        DrawingTool.FILL_BUCKET to Icons.Default.FormatColorFill,
        DrawingTool.REVERSE_BUCKET to Icons.Default.AutoFixHigh,
        DrawingTool.EYEDROPPER to Icons.Default.Colorize
    )
    val shapeGroup = listOf(
        DrawingTool.LINE to Icons.Default.HorizontalRule,
        DrawingTool.DOTTED_LINE to Icons.Default.HorizontalRule,
        DrawingTool.CIRCLE to Icons.Default.RadioButtonUnchecked,
        DrawingTool.ELLIPSE to Icons.Default.RadioButtonUnchecked,
        DrawingTool.TWO_FOCUS_ELLIPSE to Icons.Default.RadioButtonUnchecked,
        DrawingTool.RECTANGLE to Icons.Default.CropSquare,
        DrawingTool.TRIANGLE to Icons.Default.CropSquare,
        DrawingTool.DIAMOND to Icons.Default.CropSquare,
        DrawingTool.PENTAGON to Icons.Default.CropSquare,
        DrawingTool.HEXAGON to Icons.Default.CropSquare,
        DrawingTool.ARROW to Icons.Default.HorizontalRule,
        DrawingTool.STAR to Icons.Default.CropSquare
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            GroupedToolButton(drawGroup, activeTool, onSelectTool, onShowTooltip)
            GroupedToolButton(fillPickGroup, activeTool, onSelectTool, onShowTooltip)
            GroupedToolButton(shapeGroup, activeTool, onSelectTool, onShowTooltip)
            ToolButton(Icons.Default.Straighten, "Ruler", rulerEnabled, onToggleRuler, onShowTooltip)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CrispCorner)
                    .background(Color(primaryColor))
                    .border(2.dp, MaterialTheme.colorScheme.onSurface, CrispCorner)
                    .alwaysVisibleFocusRing()
                    .clickable { onOpenPanel(1) }
            )
            ToolButton(Icons.Default.Tune, "Brush & Settings", false, { onOpenPanel(0) }, onShowTooltip)
            ToolButton(Icons.Default.Layers, "Layers & Resize", false, { onOpenPanel(2) }, onShowTooltip)
        }
    }
}

@Composable
private fun LandscapePlaybackBar(
    state: StudioUiState,
    onTogglePlayback: () -> Unit,
    onStopPlayback: () -> Unit,
    onCycleSpeed: () -> Unit,
    onCyclePlaybackMode: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onTogglePlayback, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Pause, "Pause", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onStopPlayback, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Stop, "Stop")
            }
            Text("${state.config.fps} FPS", style = MaterialTheme.typography.labelMedium)
            SegmentButton(label = "${state.speedMultiplier}x", selected = true, onClick = onCycleSpeed)
            IconButton(onClick = onCyclePlaybackMode, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Repeat, state.playbackMode.label)
            }
        }
    }
}

@Composable
private fun ToolRail(
    activeTool: DrawingTool,
    primaryColor: Int,
    rulerEnabled: Boolean,
    onSelectTool: (DrawingTool) -> Unit,
    onToggleRuler: () -> Unit,
    onOpenColor: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLayers: () -> Unit,
    showInspectorShortcuts: Boolean,
    onShowTooltip: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val drawGroup = listOf(
        DrawingTool.BRUSH to Icons.Default.Brush,
        DrawingTool.PENCIL to Icons.Default.Edit,
        DrawingTool.ERASER to Icons.Default.AutoFixHigh
    )
    val fillPickGroup = listOf(
        DrawingTool.FILL_BUCKET to Icons.Default.FormatColorFill,
        DrawingTool.REVERSE_BUCKET to Icons.Default.AutoFixHigh,
        DrawingTool.EYEDROPPER to Icons.Default.Colorize
    )
    val shapeGroup = listOf(
        DrawingTool.LINE to Icons.Default.HorizontalRule,
        DrawingTool.DOTTED_LINE to Icons.Default.HorizontalRule,
        DrawingTool.CIRCLE to Icons.Default.RadioButtonUnchecked,
        DrawingTool.ELLIPSE to Icons.Default.RadioButtonUnchecked,
        DrawingTool.TWO_FOCUS_ELLIPSE to Icons.Default.RadioButtonUnchecked,
        DrawingTool.RECTANGLE to Icons.Default.CropSquare,
        DrawingTool.TRIANGLE to Icons.Default.CropSquare,
        DrawingTool.DIAMOND to Icons.Default.CropSquare,
        DrawingTool.PENTAGON to Icons.Default.CropSquare,
        DrawingTool.HEXAGON to Icons.Default.CropSquare,
        DrawingTool.ARROW to Icons.Default.HorizontalRule,
        DrawingTool.STAR to Icons.Default.CropSquare
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GroupedToolButton(drawGroup, activeTool, onSelectTool, onShowTooltip)
            GroupedToolButton(fillPickGroup, activeTool, onSelectTool, onShowTooltip)
            GroupedToolButton(shapeGroup, activeTool, onSelectTool, onShowTooltip)
            ToolButton(Icons.Default.Straighten, "Ruler", rulerEnabled, onToggleRuler, onShowTooltip)
            if (showInspectorShortcuts) {
                ToolButton(Icons.Default.Tune, "Brush & Settings", false, onOpenSettings, onShowTooltip)
                ToolButton(Icons.Default.Layers, "Layers & Resize", false, onOpenLayers, onShowTooltip)
            }
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CrispCorner)
                    .background(Color(primaryColor))
                    .border(2.dp, MaterialTheme.colorScheme.onSurface, CrispCorner)
                    .alwaysVisibleFocusRing()
                    .clickable { onOpenColor() }
            )
        }
    }
}

@Composable
private fun GroupedToolButton(
    items: List<Pair<DrawingTool, ImageVector>>,
    activeTool: DrawingTool,
    onSelectTool: (DrawingTool) -> Unit,
    onShowTooltip: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val activePair = items.find { it.first == activeTool } ?: items.first()
    val isSelected = items.any { it.first == activeTool }

    Box {
        ToolButton(
            icon = activePair.second,
            label = activePair.first.label,
            selected = isSelected,
            onClick = { expanded = true },
            onShowTooltip = onShowTooltip
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { (tool, icon) ->
                DropdownMenuItem(
                    leadingIcon = { Icon(icon, tool.label, modifier = Modifier.size(18.dp)) },
                    text = {
                        Text(
                            text = tool.label,
                            fontWeight = if (tool == activeTool) FontWeight.SemiBold else FontWeight.Medium
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelectTool(tool)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onShowTooltip: (String) -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "ToolBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "ToolFg"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.94f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "ToolScale"
    )
    Surface(
        shape = CrispCorner,
        color = bg,
        modifier = Modifier
            .size(38.dp)
            .scale(scale)
            .alwaysVisibleFocusRing()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { onShowTooltip(label) }
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun InspectorContent(
    state: StudioUiState,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    viewModel: StudioViewModel,
    onClosePanel: () -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { onSelectTab(0) }, icon = { Icon(Icons.Default.Tune, "Brush") })
            Tab(selected = selectedTab == 1, onClick = { onSelectTab(1) }, icon = { Icon(Icons.Default.Palette, "Colour") })
            Tab(selected = selectedTab == 2, onClick = { onSelectTab(2) }, icon = { Icon(Icons.Default.Layers, "Layers") })
        }
        when (selectedTab) {
            0 -> BrushSettingsPanel(
                tool = state.activeTool,
                settings = state.brushSettings,
                onionSkin = state.onionSkin,
                snappingEnabled = state.snappingEnabled,
                onUpdate = viewModel::updateBrushSettings,
                onUpdateOnionSkin = viewModel::updateOnionSkin,
                onToggleSnapping = viewModel::toggleSnapping,
                modifier = Modifier.weight(1f)
            )
            1 -> ColorPanel(
                primaryColor = state.primaryColorArgb,
                secondaryColor = state.secondaryColorArgb,
                recentColors = state.recentColors,
                onSelectColor = viewModel::setPrimaryColor,
                onSwapColors = viewModel::swapColors,
                onClearHistory = viewModel::clearRecentColors,
                modifier = Modifier.weight(1f)
            )
            2 -> LayersPanel(
                layers = state.layers,
                activeLayerId = state.activeLayerId,
                onSelectLayer = viewModel::selectLayer,
                onAddLayer = viewModel::addLayer,
                onDuplicateLayer = viewModel::duplicateActiveLayer,
                onDeleteLayer = viewModel::deleteActiveLayer,
                onMoveLayer = viewModel::moveActiveLayer,
                onMergeDown = viewModel::mergeActiveLayerDown,
                onStartResizeLayer = {
                    viewModel.selectTool(DrawingTool.TRANSFORM)
                    onClosePanel()
                },
                onUpdateLayer = viewModel::updateLayer,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
