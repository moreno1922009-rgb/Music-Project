package com.mochyy.mochymusic.account

import org.junit.Assert.*
import org.junit.Test

class PortraitCropTest {
    @Test fun initialSquareIsCenteredInBothOrientations() {
        assertEquals(PortraitCrop.Window(100, 0, 400), PortraitCrop.centered(600, 400).window(600, 400))
        assertEquals(PortraitCrop.Window(0, 100, 400), PortraitCrop.centered(400, 600).window(400, 600))
    }

    @Test fun zoomKeepsThePointUnderTheFingers() {
        val crop = PortraitCrop.centered(600, 400).adjust(600, 400, 2f, focusX = .25f, focusY = -.25f)
        assertEquals(PortraitCrop.Window(250, 50, 200), crop.window(600, 400))
    }

    @Test fun draggingMovesImageAndStopsAtPhotoEdges() {
        val centered = PortraitCrop.centered(800, 400)
        val left = centered.adjust(800, 400, 2f, dx = 12f, dy = 12f)
        assertEquals(PortraitCrop.Window(0, 0, 200), left.window(800, 400))
        assertEquals(10, left.adjust(800, 400, 2f, dx = -.05f).window(800, 400).left)
        assertEquals(PortraitCrop.Window(600, 200, 200),
            left.adjust(800, 400, 2f, dx = -14f, dy = -19f).window(800, 400))
    }

    @Test fun oddAndNarrowSourcesNeverProduceAnInvalidWindow() {
        for (w in listOf(1, 2, 101, 1024)) for (h in listOf(1, 3, 301, 1024)) {
            var crop = PortraitCrop.centered(w, h)
            for (scale in listOf(.01f, 1.2f, 5f, 1f)) for (drag in listOf(5f, -5f, .15f)) {
                crop = crop.adjust(w, h, scale, drag, -drag)
                assertTrue(crop.zoom in 1f..3f)
                val (x, y, side) = crop.window(w, h)
                assertTrue(x >= 0 && y >= 0 && side > 0 && x + side <= w && y + side <= h)
            }
        }
    }
}
