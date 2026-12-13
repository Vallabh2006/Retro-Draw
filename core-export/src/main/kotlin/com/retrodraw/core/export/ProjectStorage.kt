package com.retrodraw.core.export

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.retrodraw.core.drawing.CowBitmapStore
import com.retrodraw.core.layers.LayerCompositor
import com.retrodraw.core.model.CelModel
import com.retrodraw.core.model.FrameModel
import com.retrodraw.core.model.LayerModel
import com.retrodraw.core.model.ProjectConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class ProjectManifest(
    val config: ProjectConfig,
    val layers: List<LayerModel>,
    val frames: List<FrameModel>,
    val cels: List<CelModel>
)

data class LoadedProject(
    val config: ProjectConfig,
    val layers: List<LayerModel>,
    val frames: List<FrameModel>,
    val cels: Map<Pair<String, Int>, CelModel>,
    val timelapseFrames: List<ByteArray> = emptyList()
)

data class ProjectSummary(
    val file: File,
    val name: String,
    val width: Int,
    val height: Int,
    val modifiedAt: Long,
    val thumbnail: Bitmap?
)

/**
 * Handles atomic saving & loading of native `.rdraw` (ZIP + JSON manifest + PNG cels + thumbnail + timelapse)
 * as well as project gallery listing, duplication, and renaming.
 */
object ProjectStorage {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun saveRdraw(
        targetFile: File,
        config: ProjectConfig,
        layers: List<LayerModel>,
        frames: List<FrameModel>,
        cels: Map<Pair<String, Int>, CelModel>,
        bitmapStore: CowBitmapStore,
        timelapseFrames: List<ByteArray> = emptyList()
    ) {
        targetFile.parentFile?.mkdirs()
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        val manifest = ProjectManifest(
            config = config.copy(modifiedAt = System.currentTimeMillis()),
            layers = layers,
            frames = frames,
            cels = cels.values.toList()
        )

        ZipOutputStream(BufferedOutputStream(FileOutputStream(tempFile))).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            runCatching {
                val frame0Cels = cels.filterKeys { it.second == 0 }.mapKeys { it.key.first }
                val full = LayerCompositor.compositeFrame(
                    config = config,
                    layers = layers,
                    celsForFrame = frame0Cels,
                    bitmapStore = bitmapStore,
                    includeBackground = !config.transparentBackground
                )
                val thumb = Bitmap.createScaledBitmap(full, 240, 160, true)
                full.recycle()
                zip.putNextEntry(ZipEntry("thumbnail.jpg"))
                thumb.compress(Bitmap.CompressFormat.JPEG, 82, zip)
                thumb.recycle()
                zip.closeEntry()
            }

            timelapseFrames.forEachIndexed { idx, bytes ->
                zip.putNextEntry(ZipEntry("timelapse/step_%04d.jpg".format(idx)))
                zip.write(bytes)
                zip.closeEntry()
            }

            val writtenKeys = HashSet<String>()
            for (cel in manifest.cels) {
                val key = cel.bitmapKey ?: continue
                if (!writtenKeys.add(key)) continue
                val bmp = bitmapStore.get(key) ?: continue
                zip.putNextEntry(ZipEntry("cels/$key.png"))
                bmp.compress(Bitmap.CompressFormat.PNG, 100, zip)
                zip.closeEntry()
            }
        }

        if (targetFile.exists()) {
            targetFile.delete()
        }
        check(tempFile.renameTo(targetFile)) { "Failed to atomically write ${targetFile.name}" }
    }

    fun loadRdraw(sourceFile: File, bitmapStore: CowBitmapStore): LoadedProject {
        var manifest: ProjectManifest? = null
        val loadedBitmaps = HashMap<String, Bitmap>()
        val timelapseMap = sortedMapOf<String, ByteArray>()

        ZipInputStream(sourceFile.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                when {
                    entry.name == "manifest.json" -> {
                        val text = zip.readBytes().toString(Charsets.UTF_8)
                        manifest = json.decodeFromString<ProjectManifest>(text)
                    }
                    entry.name.startsWith("cels/") && entry.name.endsWith(".png") -> {
                        val key = entry.name.removePrefix("cels/").removeSuffix(".png")
                        val bytes = zip.readBytes()
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            ?.copy(Bitmap.Config.ARGB_8888, true)
                        if (bmp != null) {
                            loadedBitmaps[key] = bmp
                        }
                    }
                    entry.name.startsWith("timelapse/") && entry.name.endsWith(".jpg") -> {
                        timelapseMap[entry.name] = zip.readBytes()
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val mf = requireNotNull(manifest) { "Corrupted .rdraw project: missing manifest.json" }
        require(mf.layers.isNotEmpty()) { "Corrupted .rdraw project: no layers found" }
        require(mf.frames.isNotEmpty()) { "Corrupted .rdraw project: no frames found" }
        loadedBitmaps.forEach { (k, bmp) -> bitmapStore.putWithKey(k, bmp) }

        val celMap = mf.cels.associateBy { it.layerId to it.frameIndex }
        return LoadedProject(
            config = mf.config,
            layers = mf.layers,
            frames = mf.frames,
            cels = celMap,
            timelapseFrames = timelapseMap.values.toList()
        )
    }

    fun readSummary(file: File): ProjectSummary? {
        return runCatching {
            var manifest: ProjectManifest? = null
            var thumb: Bitmap? = null
            ZipInputStream(file.inputStream().buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    when (entry.name) {
                        "manifest.json" -> {
                            manifest = json.decodeFromString<ProjectManifest>(zip.readBytes().toString(Charsets.UTF_8))
                        }
                        "thumbnail.jpg" -> {
                            val bytes = zip.readBytes()
                            thumb = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            val mf = manifest ?: return null
            ProjectSummary(
                file = file,
                name = mf.config.name,
                width = mf.config.width,
                height = mf.config.height,
                modifiedAt = file.lastModified(),
                thumbnail = thumb
            )
        }.getOrNull()
    }

    fun duplicateProjectFile(sourceFile: File, targetDir: File): File {
        val tempStore = CowBitmapStore()
        val loaded = loadRdraw(sourceFile, tempStore)
        val copyName = "${loaded.config.name} Copy"
        val safeFileName = copyName.replace(Regex("[^A-Za-z0-9_-]"), "_") + "_${System.currentTimeMillis() % 10000}.rdraw"
        val destFile = File(targetDir, safeFileName)
        saveRdraw(
            targetFile = destFile,
            config = loaded.config.copy(id = UUID.randomUUID().toString(), name = copyName),
            layers = loaded.layers,
            frames = loaded.frames,
            cels = loaded.cels,
            bitmapStore = tempStore,
            timelapseFrames = loaded.timelapseFrames
        )
        tempStore.clear()
        return destFile
    }

    fun renameProjectFile(sourceFile: File, newName: String): File {
        val cleanName = newName.trim().ifBlank { "Untitled" }
        val tempStore = CowBitmapStore()
        val loaded = loadRdraw(sourceFile, tempStore)
        val safeFileName = cleanName.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".rdraw"
        val destFile = File(sourceFile.parentFile, safeFileName)
        saveRdraw(
            targetFile = destFile,
            config = loaded.config.copy(name = cleanName),
            layers = loaded.layers,
            frames = loaded.frames,
            cels = loaded.cels,
            bitmapStore = tempStore,
            timelapseFrames = loaded.timelapseFrames
        )
        tempStore.clear()
        if (destFile.absolutePath != sourceFile.absolutePath) {
            sourceFile.delete()
        }
        return destFile
    }
}
