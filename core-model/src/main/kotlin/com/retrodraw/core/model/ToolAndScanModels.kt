package com.retrodraw.core.model

import kotlinx.serialization.Serializable

enum class DrawingTool(val label: String) {
    BRUSH("Brush"),
    PENCIL("Pencil"),
    ERASER("Eraser"),
    LINE("Line"),
    DOTTED_LINE("Dotted Line"),
    RECTANGLE("Rectangle"),
    CIRCLE("Circle"),
    ELLIPSE("Ellipse"),
    TWO_FOCUS_ELLIPSE("2-Focus Ellipse"),
    TRIANGLE("Triangle"),
    DIAMOND("Diamond"),
    PENTAGON("Pentagon"),
    HEXAGON("Hexagon"),
    ARROW("Arrow"),
    STAR("Star"),
    FILL_BUCKET("Fill"),
    REVERSE_BUCKET("Erase Fill"),
    EYEDROPPER("Picker"),
    QUICK_MOVE("Move"),
    TRANSFORM("Transform"),
    RECT_SELECT("Rect Select"),
    LASSO_SELECT("Lasso")
}

enum class BrushType(val label: String) {
    ROUND("Round"),
    HARD_PIXEL("Pixel"),
    CHISEL("Chisel"),
    AIRBRUSH("Airbrush"),
    CHARCOAL("Charcoal")
}

@Serializable
data class BrushSettings(
    val brushType: BrushType = BrushType.ROUND,
    val size: Float = 14f,
    val opacity: Float = 1f,
    val hardness: Float = 0.85f,
    val smoothing: Float = 0.20f,
    val pressureSensitivity: Boolean = true,
    val stylusOnly: Boolean = false,
    val fillTolerance: Int = 32,
    val fillAllLayers: Boolean = false
)

@Serializable
data class OnionSkinSettings(
    val enabled: Boolean = true,
    val showPrevious: Boolean = true,
    val showNext: Boolean = true,
    val previousCount: Int = 3,
    val nextCount: Int = 1,
    val previousTintArgb: Int = 0xFFE53935.toInt(),
    val nextTintArgb: Int = 0xFF43A047.toInt(),
    val baseOpacity: Float = 0.40f,
    val selectedLayersOnly: Boolean = false
)

enum class PlaybackMode(val label: String) {
    LOOP("Loop"),
    PING_PONG("Ping-Pong"),
    ONCE("Once"),
    REVERSE("Reverse")
}

enum class TimelineTimeFormat(val label: String) {
    FRAMES("Frames"),
    SECONDS_FRAMES("Sec+Frames"),
    TIMECODE("Timecode")
}

enum class FpsChangeStrategy {
    KEEP_FRAME_COUNT,
    KEEP_DURATION
}

@Serializable
data class NormalizedPoint(val x: Float, val y: Float)

@Serializable
enum class ScanOutputMode(val label: String) {
    INK_LINES("Clean Ink"),
    SOFT_PENCIL("Soft Pencil"),
    COLOUR("Colour"),
    RAW_PHOTO("Raw Photo")
}

enum class ScanDestination(val label: String) {
    CURRENT_EMPTY_FRAME("This Empty Frame"),
    NEW_LAYER_CURRENT_FRAME("New Layer"),
    REPLACE_CURRENT_FRAME("Replace Frame"),
    NEW_FRAME_AFTER("New Frame After"),
    FILL_EMPTY_RANGE("Fill Empty Frames")
}

@Serializable
data class ScanSettings(
    val threshold: Float = 0.55f,
    val lineThickness: Int = 0,
    val denoise: Float = 0.25f,
    val removeShadows: Boolean = true,
    val outputMode: ScanOutputMode = ScanOutputMode.INK_LINES,
    val invert: Boolean = false,
    val recolorArgb: Int? = null,
    val retainReferenceLayer: Boolean = false,
    val quickAccept: Boolean = false,
    val previousFrameGhost: Boolean = true,
    val ghostOpacity: Float = 0.35f,
    val corners: List<NormalizedPoint> = listOf(
        NormalizedPoint(0.05f, 0.05f),
        NormalizedPoint(0.95f, 0.05f),
        NormalizedPoint(0.95f, 0.95f),
        NormalizedPoint(0.05f, 0.95f)
    )
)

enum class ExportFormat(val label: String, val extension: String) {
    PNG("PNG Image", "png"),
    JPG("JPEG Image", "jpg"),
    WEBP("WebP Image", "webp"),
    GIF("Animated GIF", "gif"),
    MP4("MP4 Video (H.264)", "mp4"),
    RDRAW("Retro Draw Project", "rdraw")
}

@Serializable
data class ExportSettings(
    val format: ExportFormat = ExportFormat.GIF,
    val width: Int = 1280,
    val height: Int = 720,
    val fps: Int = 12,
    val quality: Int = 90,
    val transparentBackground: Boolean = false,
    val frameStart: Int = 0,
    val frameEnd: Int = Int.MAX_VALUE,
    val gifLoopCount: Int = 0
)
