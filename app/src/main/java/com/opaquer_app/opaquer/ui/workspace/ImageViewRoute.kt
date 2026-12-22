package com.opaquer_app.opaquer.ui.workspace

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.opaquer_app.opaquer.R
import com.opaquer_app.opaquer.ui.theme.OpaquerTheme

@Composable
fun ByteArrayImage(bytes: ByteArray, name: String, onBack: () -> Unit, note: String?,
    menu: @Composable () -> Unit, fallback: @Composable () -> Unit) {
    val bitmap = remember(bytes) {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }
    if (bitmap == null) fallback() else ImageViewScreen(bitmap, name, onBack, note, menu)
}

@Composable
internal fun ImageViewScreen(image: ImageBitmap, name: String, onBack: () -> Unit,
    note: String? = null, menu: @Composable () -> Unit = {}) {
    val dimensions = Size(image.width.toFloat(), image.height.toFloat())
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var transform by remember(image, viewport) { mutableStateOf(ImageTransform()) }
    var controlsVisible by remember(image) { mutableStateOf(true) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Canvas(
            Modifier.fillMaxSize()
                .semantics { contentDescription = name }
                .onSizeChanged { viewport = it }
                .pointerInput(image, viewport) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { point ->
                            val area = size.toSize()
                            transform = if (transform.zoom > 1f) ImageTransform(angle = transform.angle)
                            else transform.change(dimensions, area, point - area.center, zoomFactor = 3f)
                        }
                    )
                }
                .pointerInput(image, viewport) {
                    detectTransformGestures { focus, pan, zoom, rotation ->
                        val area = size.toSize()
                        transform = transform.change(dimensions, area, focus - area.center, pan, zoom, rotation)
                    }
                }
        ) {
            val state = transform
            val scale = state.scale(dimensions, size)
            withTransform({
                translate(state.offset.x, state.offset.y)
                rotate(state.angle, center)
                scale(scale, scale, center)
            }) {
                drawImage(image, topLeft = center - dimensions.center)
            }
        }

        if (controlsVisible) {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.86f))
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_up_folder), stringResource(R.string.viewer_back), tint = MaterialTheme.colorScheme.inverseOnSurface)
                }
                Text(
                    name, Modifier.weight(1f), color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = {
                    transform = transform.change(dimensions, viewport.toSize(), Offset.Zero, rotation = 90f)
                }) {
                    Icon(painterResource(R.drawable.ic_rotate), stringResource(R.string.viewer_rotate), tint = MaterialTheme.colorScheme.inverseOnSurface)
                }
                IconButton(onClick = { transform = ImageTransform() }) {
                    Icon(painterResource(R.drawable.ic_fit), stringResource(R.string.viewer_reset), tint = MaterialTheme.colorScheme.inverseOnSurface)
                }
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.inverseOnSurface) { menu() }
            }
            if (!note.isNullOrBlank()) {
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(0f to Color.Transparent,
                            0.3f to Color.Black.copy(alpha = 0.72f), 1f to Color.Black.copy(alpha = 0.9f)))
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .padding(start = 18.dp, end = 18.dp, top = 36.dp, bottom = 16.dp)
                ) {
                    Text(note, color = Color.White, style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.heightIn(max = 168.dp).verticalScroll(rememberScrollState()))
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun ImageViewScreenPreviewer() {
    OpaquerTheme {
        ImageViewScreen(ImageBitmap.imageResource(R.drawable.cat), "cat.jpg", {}, "An evening walk")
    }
}
