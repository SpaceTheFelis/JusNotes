package com.jusdots.jusnotes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jusdots.jusnotes.data.Note
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun KnowledgeGraphScreen(viewModel: NoteViewModel, onBack: () -> Unit, onOpenNote: (Int) -> Unit) {
    val allNotes by viewModel.allNonDeletedNotes.collectAsState()
    val notes = remember(allNotes) { allNotes.filterNot { it.isSecret || it.isMap }.sortedByDescending { it.lastModified }.take(120) }
    val byId = remember(notes) { notes.associateBy { it.id } }
    val linkedEdges = remember(notes) {
        notes.flatMap { note ->
            note.linkedNoteIds.mapNotNull { target ->
                if (target in byId && note.id != target) minOf(note.id, target) to maxOf(note.id, target) else null
            }
        }.distinct()
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            Column {
                Text("Knowledge graph", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                Text("${notes.size} notes · ${linkedEdges.size} links", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (notes.isEmpty()) {
            Text("Create notes and connect them with [[wiki links]] to grow your graph.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
        } else {
            BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(26.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                val density = androidx.compose.ui.platform.LocalDensity.current
                val widthPx = with(density) { maxWidth.toPx() }
                val heightPx = with(density) { maxHeight.toPx() }
                val nodePositions = remember(notes, widthPx, heightPx) {
                    val cx = widthPx / 2f
                    val cy = heightPx / 2f
                    val radius = (minOf(widthPx, heightPx) * 0.36f).coerceAtLeast(70f)
                    notes.mapIndexed { index, note ->
                        val angle = (2f * PI.toFloat() * index / notes.size) - PI.toFloat() / 2f
                        val ring = 0.62f + (index % 4) * 0.11f
                        note.id to androidx.compose.ui.geometry.Offset(cx + cos(angle) * radius * ring, cy + sin(angle) * radius * ring)
                    }.toMap()
                }
                val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.36f)
                val nodeColor = MaterialTheme.colorScheme.primary
                Canvas(Modifier.fillMaxSize()) {
                    linkedEdges.forEach { (from, to) ->
                        val a = nodePositions[from] ?: return@forEach
                        val b = nodePositions[to] ?: return@forEach
                        drawLine(lineColor, a, b, strokeWidth = 2.dp.toPx())
                    }
                    nodePositions.values.forEach { point ->
                        drawCircle(nodeColor.copy(alpha = 0.14f), radius = 18.dp.toPx(), center = point)
                        drawCircle(nodeColor, radius = 4.dp.toPx(), center = point, style = Stroke(width = 2.dp.toPx()))
                    }
                }
                notes.forEach { note ->
                    val point = nodePositions[note.id] ?: return@forEach
                    GraphNode(note, Modifier.offset(x = with(density) { point.x.toDp() } - 55.dp, y = with(density) { point.y.toDp() } - 19.dp), onClick = { onOpenNote(note.id) })
                }
            }
        }
    }
}

@Composable
private fun GraphNode(note: Note, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.width(110.dp).height(38.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp)) {
            Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(note.title.ifBlank { "Untitled" }, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
