package com.jusdots.jusnotes.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class WelcomePage(val eyebrow: String, val title: String, val body: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val welcomePages = listOf(
    WelcomePage(
        "PRIVATE BY DEFAULT",
        "A calmer place for your ideas.",
        "Write, collect, and connect notes in a workspace that works offline. AI is optional and only runs when you ask it to.",
        Icons.Default.Lock
    ),
    WelcomePage(
        "YOUR KNOWLEDGE, CONNECTED",
        "Build a vault that grows with you.",
        "Keep notes in nested folders, link them with [[wiki links]], and follow connections through backlinks and the knowledge graph.",
        Icons.Default.Hub
    ),
    WelcomePage(
        "MAKE IT YOURS",
        "Ready when you are.",
        "Choose a community theme, start from a template, or mirror your notes as Markdown files in a directory you select.",
        Icons.Default.Palette
    )
)

@Composable
fun OnboardingScreen(onComplete: () -> Unit) {
    var pageIndex by remember { mutableIntStateOf(0) }
    val page = welcomePages[pageIndex]
    val isLast = pageIndex == welcomePages.lastIndex

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("JUSNOTES  /  START HERE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(onClick = onComplete) { Text("Skip") }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            OnboardingOrbit(page.icon)
        }

        Surface(
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = page,
                label = "onboardingPage"
            ) { current ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 24.dp)) {
                    Text(current.eyebrow, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp), color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(10.dp))
                    Text(current.title, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(10.dp))
                    Text(current.body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = MaterialTheme.typography.bodyLarge.lineHeight)
                    Spacer(Modifier.height(22.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            welcomePages.indices.forEach { index ->
                                Box(
                                    Modifier.size(if (index == pageIndex) 18.dp else 6.dp, 6.dp)
                                        .clip(CircleShape)
                                        .background(if (index == pageIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                                )
                            }
                        }
                        if (pageIndex > 0) OutlinedButton(onClick = { pageIndex-- }) { Text("Back") }
                        Spacer(Modifier.size(8.dp))
                        Button(onClick = { if (isLast) onComplete() else pageIndex++ }) {
                            Text(if (isLast) "Open my vault" else "Continue")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OnboardingLoadingScreen() {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                androidx.compose.material3.Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(18.dp).size(30.dp))
            }
            Text("JusNotes", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun OnboardingOrbit(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val colors = MaterialTheme.colorScheme
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().height(250.dp)) {
        Canvas(Modifier.size(220.dp)) {
            val center = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
            drawCircle(colors.primary.copy(alpha = 0.10f), radius = size.minDimension * 0.46f, center = center)
            drawCircle(colors.primary.copy(alpha = 0.22f), radius = size.minDimension * 0.34f, center = center, style = Stroke(width = 1.5.dp.toPx()))
            drawCircle(colors.primary.copy(alpha = 0.16f), radius = size.minDimension * 0.20f, center = center)
            val dot = colors.primary
            listOf(0.18f to 0.22f, 0.78f to 0.28f, 0.28f to 0.76f, 0.82f to 0.72f).forEach { (x, y) ->
                drawCircle(dot.copy(alpha = 0.75f), radius = 3.dp.toPx(), center = androidx.compose.ui.geometry.Offset(size.width * x, size.height * y))
            }
        }
        Surface(shape = RoundedCornerShape(27.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest, tonalElevation = 5.dp, shadowElevation = 8.dp) {
            Box(Modifier.size(94.dp), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp))
            }
        }
    }
}
