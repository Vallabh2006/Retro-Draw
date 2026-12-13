package com.retrodraw.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectModelsTest {

    @Test(expected = IllegalArgumentException::class)
    fun projectConfigRejectsInvalidFps() {
        ProjectConfig(id = "1", name = "Bad", fps = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun projectConfigRejectsInvalidWidth() {
        ProjectConfig(id = "1", name = "Bad", width = 4, height = 720)
    }

    @Test
    fun celTransformIdentityDetection() {
        val id = CelTransform()
        assertTrue(id.isIdentity)
        assertFalse(id.copy(translationX = 1f).isIdentity)
        assertFalse(id.copy(rotationDegrees = 15f).isIdentity)
    }
}
