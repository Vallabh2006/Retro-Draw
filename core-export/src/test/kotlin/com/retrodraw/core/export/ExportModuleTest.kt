package com.retrodraw.core.export

import com.retrodraw.core.model.FrameModel
import com.retrodraw.core.model.LayerModel
import com.retrodraw.core.model.ProjectConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class ExportModuleTest {

    @Test
    fun gifHeaderAndTrailerEncodeValidGif89a() {
        val encoder = GifEncoder(width = 16, height = 16, loopCount = 0)
        val out = ByteArrayOutputStream()
        encoder.writeHeader(out)
        encoder.writeTrailer(out)
        val bytes = out.toByteArray()
        val header = String(bytes, 0, 6, Charsets.US_ASCII)
        assertEquals("GIF89a", header)
        assertEquals(0x3B.toByte(), bytes.last())
    }

    @Test
    fun projectManifestSerializesAndDeserializes() {
        val manifest = ProjectManifest(
            config = ProjectConfig(id = "p1", name = "Test", fps = 24),
            layers = listOf(LayerModel(id = "l1", name = "Ink")),
            frames = listOf(FrameModel(0, 2)),
            cels = emptyList()
        )
        val json = Json { ignoreUnknownKeys = true }
        val encoded = json.encodeToString(manifest)
        val decoded = json.decodeFromString<ProjectManifest>(encoded)
        assertEquals("Test", decoded.config.name)
        assertEquals(24, decoded.config.fps)
        assertTrue(decoded.layers.size == 1)
    }
}
