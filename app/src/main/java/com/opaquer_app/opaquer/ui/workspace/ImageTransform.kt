package com.opaquer_app.opaquer.ui.workspace

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal data class ImageTransform(
    val zoom: Float = 1f,
    val angle: Float = 0f,
    val offset: Offset = Offset.Zero
) {
    fun rotatedSize(image: Size): Size {
        val radians = Math.toRadians(angle.toDouble())
        val c = abs(cos(radians)).toFloat()
        val s = abs(sin(radians)).toFloat()
        return Size(image.width * c + image.height * s, image.width * s + image.height * c)
    }

    fun scale(image: Size, viewport: Size): Float {
        val bounds = rotatedSize(image)
        return zoom * minOf(viewport.width / bounds.width, viewport.height / bounds.height)
    }

    // Focus and offset are measured from the viewport center in screen pixels.
    fun change(
        image: Size,
        viewport: Size,
        focus: Offset,
        pan: Offset = Offset.Zero,
        zoomFactor: Float = 1f,
        rotation: Float = 0f
    ): ImageTransform {
        val next = ImageTransform((zoom * zoomFactor).coerceIn(1f, 8f), (angle + rotation) % 360f)
        if (next.zoom == 1f) return next

        // Keep the same image point under the fingers as the fitted scale changes.
        val nextScale = next.scale(image, viewport)
        val relative = (focus - offset) * (nextScale / scale(image, viewport))
        val radians = Math.toRadians(rotation.toDouble())
        val c = cos(radians).toFloat()
        val s = sin(radians).toFloat()
        val target = focus + pan - Offset(
            relative.x * c - relative.y * s,
            relative.x * s + relative.y * c
        )
        val bounds = next.rotatedSize(image) * nextScale
        val limitX = ((bounds.width - viewport.width) / 2f).coerceAtLeast(0f)
        val limitY = ((bounds.height - viewport.height) / 2f).coerceAtLeast(0f)
        return next.copy(offset = Offset(
            target.x.coerceIn(-limitX, limitX),
            target.y.coerceIn(-limitY, limitY)
        ))
    }
}
