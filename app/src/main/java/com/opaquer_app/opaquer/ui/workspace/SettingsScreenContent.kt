package com.opaquer_app.opaquer.ui.workspace

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opaquer_app.opaquerlib.archive.ArchiveStats
import com.opaquer_app.opaquerlib.archive.FileCategory

private fun bytes(value: Long): String {
    if (value < 1024) return "$value B"
    var amount = value.toDouble()
    var unit = 0
    val units = listOf("B", "KiB", "MiB", "GiB", "TiB", "PiB", "EiB")
    while (amount >= 1024) {
        amount /= 1024
        unit++
    }
    return "%.2f %s".format(amount, units[unit])
}

private fun percent(part: Long, total: Long) =
    if (total == 0L) "—" else "%.1f%%".format(100.0 * part / total)

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        content()
    }
}

@Composable
private fun Metric(label: String, value: String, dot: Color? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (dot != null) {
            Spacer(Modifier.size(9.dp).background(dot, CircleShape))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(value, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.End,
            fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun SettingsScreenContent(stats: ArchiveStats, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        with(stats) {
            Section("User Data Blob") {
                val capacityBytes = capacity.toLong()
                Text(bytes(usedBytes) + " of " + bytes(capacityBytes) + " used",
                    color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
                val metadataColor = MaterialTheme.colorScheme.primary
                val previewColor = MaterialTheme.colorScheme.tertiary
                val free = MaterialTheme.colorScheme.outlineVariant
                Canvas(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape)) {
                    val scale = size.width / maxOf(capacityBytes, usedBytes).toFloat()
                    val split = metadataBytes * scale
                    drawRect(free)
                    drawRect(metadataColor, size = Size(split, size.height))
                    drawRect(previewColor, Offset(split, 0f), Size(inlineBytes * scale, size.height))
                }
                Metric("Used", percent(usedBytes, capacityBytes))
                Metric("Metadata", bytes(metadataBytes), metadataColor)
                Metric("Inline previews", bytes(inlineBytes), previewColor)
                Metric("Free", bytes(freeBytes) + " · " + percent(freeBytes, capacityBytes), free)
                if (overflowBytes > 0) Metric("Before preview relocation", bytes(overflowBytes) + " over capacity")
            }
            Section("Archive contents") {
                Metric("Files", fileCount.toString())
                Metric("Folders", folderCount.toString())
                Metric("Total file size", bytes(fileBytes))
                Metric("Previews", previewCount.toString())
                Metric("Preview coverage", percent(previewCount.toLong(), fileCount.toLong()))
                Metric("Total preview size", bytes(inlineBytes + externalBytes))
                Metric("Inline previews", bytes(inlineBytes))
                Metric("External previews", bytes(externalBytes))
            }
            Section("File types") {
                FileCategory.entries.forEach { type ->
                    val totals = categories[type]
                    Metric(type.name.lowercase().replaceFirstChar { it.uppercase() },
                        (totals?.count ?: 0).toString() + " · " + bytes(totals?.bytes ?: 0L))
                }
            }
            Section("Storage") {
                Metric("Archive version", version.toString())
                Metric("Unsaved changes", if (unsaved) "Yes" else "No")
                Metric("Pending deletion", pendingDeletes.toString())
                Metric("Total storage used", bytes(storedBytes))
                Metric("Blobs", blobCount.toString())
                Metric("Block size", bytes(blockSize.toLong()))
                Metric("Maximum file size", "%,d B".format(maxFileSize))
                Metric("Storage efficiency", percent(publishedFileBytes, storedBytes))
                Text("Efficiency compares this archive’s published file size with all blobs in the store.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
