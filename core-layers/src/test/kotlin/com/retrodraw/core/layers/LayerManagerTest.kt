package com.retrodraw.core.layers

import org.junit.Assert.assertEquals
import org.junit.Test

class LayerManagerTest {

    @Test
    fun reorderLayersMovesItemCleanly() {
        val l1 = LayerManager.createLayer("BG")
        val l2 = LayerManager.createLayer("Ink")
        val l3 = LayerManager.createLayer("FX")
        val reordered = LayerManager.reorderLayers(listOf(l1, l2, l3), 0, 2)
        assertEquals(listOf(l2.id, l3.id, l1.id), reordered.map { it.id })
    }

    @Test
    fun duplicateLayerAppendsCopySuffix() {
        val l1 = LayerManager.createLayer("Lineart")
        val dup = LayerManager.duplicateLayer(l1)
        assertEquals("Lineart Copy", dup.name)
    }
}
