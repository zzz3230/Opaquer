package com.opaquer_app.opaquer.ui.entry

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.opaquer_app.opaquer.ColdKeyGenerator

@Composable
internal fun ColdKeyGeneratorDialog(onDismiss: () -> Unit, onGenerated: (String) -> Unit) {
    val generator = remember { ColdKeyGenerator() }
    var progress by remember { mutableFloatStateOf(0f) }
    val trail = remember { mutableStateListOf<Offset>() }
    val color = MaterialTheme.colorScheme.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate cold key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Move your finger around the area below.")
                Canvas(
                    Modifier.fillMaxWidth().height(180.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .semantics { contentDescription = "Touch area for key generation" }
                        .pointerInput(generator) {
                            detectDragGestures { change, delta ->
                                val point = change.position
                                if (delta != Offset.Zero && point.x >= 0 && point.x < size.width &&
                                    point.y >= 0 && point.y < size.height
                                ) {
                                    generator.record(point.x, point.y, change.uptimeMillis)
                                    progress = generator.progress
                                    if (trail.size == 24) trail.removeAt(0)
                                    trail.add(point)
                                }
                            }
                        }
                ) {
                    trail.forEachIndexed { index, point ->
                        drawCircle(color, 5.dp.toPx(), point, alpha = (index + 1f) / trail.size)
                    }
                }
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text(if (progress == 1f) "Ready." else "Keep moving.")
            }
        },
        confirmButton = {
            Button(enabled = progress == 1f, onClick = {
                val key = generator.generate()
                try {
                    onGenerated(key.toHexString(HexFormat.UpperCase))
                } finally {
                    key.fill(0)
                }
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
