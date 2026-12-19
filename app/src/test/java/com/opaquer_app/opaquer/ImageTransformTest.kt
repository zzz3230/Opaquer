package com.opaquer_app.opaquer.ui.workspace

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageTransformTest {
    private val image = Size(400f, 200f)
    private val screen = Size(200f, 400f)

    @Test
    fun quarterTurnFitsPortraitViewport() {
        val rotated = ImageTransform().change(image, screen, Offset.Zero, rotation = 90f)
        assertEquals(1f, rotated.scale(image, screen), 0.001f)
        assertEquals(Offset.Zero, rotated.offset)
    }

    @Test
    fun zoomKeepsTappedPointAndCentersShortAxis() {
        val zoomed = ImageTransform().change(image, screen, Offset(50f, 20f), zoomFactor = 3f)
        assertEquals(-100f, zoomed.offset.x, 0.001f)
        assertEquals(0f, zoomed.offset.y, 0.001f)
    }

    @Test
    fun panStopsAtRotatedEdgesAndZoomIsLimited() {
        val moved = ImageTransform().change(
            image, screen, Offset.Zero, pan = Offset(5000f, -5000f), zoomFactor = 20f, rotation = 90f
        )
        assertEquals(8f, moved.zoom, 0f)
        assertEquals(Offset(700f, -1400f), moved.offset)
        assertEquals(ImageTransform(angle = 90f), moved.change(image, screen, Offset.Zero, zoomFactor = 0.01f))
    }

    @Test
    fun rotationAccountsForChangeInFitScaleAroundFocus() {
        val rotated = ImageTransform(3f).change(image, screen, Offset(20f, 0f), rotation = 90f)
        assertEquals(20f, rotated.offset.x, 0.001f)
        assertEquals(-40f, rotated.offset.y, 0.001f)
    }
}
