package com.retrodraw.core.layers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapEngineTest {

    @Test
    fun snapsToCanvasCenterAndOtherLayerEdge() {
        // Active box centerX = 494 (near 500 = 1000/2)
        val active = ContentBounds(left = 444f, top = 190f, right = 544f, bottom = 290f)
        val other = ContentBounds(left = 100f, top = 200f, right = 200f, bottom = 300f)

        val res = SnapEngine.snapTranslation(
            activeBounds = active,
            rawTx = 0f,
            rawTy = 0f,
            otherBounds = listOf(other),
            canvasWidth = 1000,
            canvasHeight = 800,
            thresholdPx = 15f
        )

        // centerX 494 -> 500 (+6), top 190 -> other.top 200 (+10)
        assertEquals(6f, res.translationX, 0.01f)
        assertEquals(10f, res.translationY, 0.01f)
        assertTrue(res.guides.any { it.isVertical && it.position == 500f })
        assertTrue(res.guides.any { !it.isVertical && it.position == 200f })
    }
}
