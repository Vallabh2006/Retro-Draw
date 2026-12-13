package com.retrodraw.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ResolutionPreset(val label: String, val width: Int, val height: Int) {
    HD_720P("720p (16:9)", 1280, 720),
    FHD_1080P("1080p (16:9)", 1920, 1080),
    SQUARE("Square (1:1)", 1080, 1080),
    VERTICAL_9_16("Vertical (9:16)", 1080, 1920),
    RETRO_PIXEL("Retro (320×240)", 320, 240),
    CUSTOM("Custom", 1280, 720)
}

@Serializable
data class ProjectConfig(
    val id: String,
    val name: String,
    val width: Int = 1280,
    val height: Int = 720,
    val fps: Int = 12,
    val backgroundColorArgb: Int = 0xFFFFFFFF.toInt(),
    val transparentBackground: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = System.currentTimeMillis(),
    val appVersion: String = "1.0.1"
) {
    init {
        require(width in 16..4096) { "Canvas width must be 16..4096" }
        require(height in 16..4096) { "Canvas height must be 16..4096" }
        require(fps in 1..120) { "FPS must be 1..120" }
    }
}

@Serializable
enum class LayerType {
    RASTER,
    BACKGROUND,
    REFERENCE
}

@Serializable
enum class BlendMode(val label: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    OVERLAY("Overlay"),
    ADD("Add")
}

@Serializable
data class LayerModel(
    val id: String,
    val name: String,
    val type: LayerType = LayerType.RASTER,
    val blendMode: BlendMode = BlendMode.NORMAL,
    val opacity: Float = 1f,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val alphaLocked: Boolean = false,
    val isStaticAcrossFrames: Boolean = false
)

@Serializable
data class CelTransform(
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotationDegrees: Float = 0f,
    val skewX: Float = 0f,
    val skewY: Float = 0f,
    val pivotX: Float = 0.5f,
    val pivotY: Float = 0.5f
) {
    val isIdentity: Boolean
        get() = translationX == 0f && translationY == 0f &&
            scaleX == 1f && scaleY == 1f &&
            rotationDegrees == 0f && skewX == 0f && skewY == 0f
}

/**
 * A cel binds a (layerId, frameIndex) pair to a copy-on-write [bitmapKey].
 * When [bitmapKey] is null, the cel is empty (targeted by Paper Scan / camera).
 */
@Serializable
data class CelModel(
    val id: String,
    val layerId: String,
    val frameIndex: Int,
    val bitmapKey: String? = null,
    val transform: CelTransform = CelTransform()
) {
    val isEmpty: Boolean get() = bitmapKey == null
}

@Serializable
data class FrameModel(
    val index: Int,
    val durationFrames: Int = 1,
    val label: String = ""
) {
    init {
        require(durationFrames >= 1) { "Frame duration must be >= 1" }
    }
}
