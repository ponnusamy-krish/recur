package com.example.recur.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Ring chart. The sweep animation is read only in the draw phase, so it never triggers recomposition.
 */
@Composable
fun DonutChart(
    slices: List<Pair<Color, Float>>,
    modifier: Modifier = Modifier,
    thickness: Dp = 18.dp,
    description: String,
    center: @Composable BoxScope.() -> Unit = {},
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier
            .semantics { contentDescription = description }
            .drawBehind {
                val stroke = thickness.toPx()
                val d = size.minDimension - stroke
                val arc = Size(d, d)
                val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
                drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
                val total = slices.sumOf { it.second.toDouble() }.toFloat()
                if (total <= 0f) return@drawBehind
                val gap = if (slices.size > 1) 2.5f else 0f
                val drawnUntil = -90f + 360f * progress.value
                var start = -90f
                for ((color, value) in slices) {
                    val sweep = 360f * value / total
                    val visible = minOf(start + sweep, drawnUntil) - start
                    if (visible > gap) drawArc(color, start + gap / 2, visible - gap, false, topLeft, arc, style = Stroke(stroke))
                    start += sweep
                }
            },
        contentAlignment = Alignment.Center,
        content = center,
    )
}

/** Simple animated bar chart; the [highlight] bar is drawn solid, the rest tinted. */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    color: Color,
    description: String,
    modifier: Modifier = Modifier,
    pending: List<Float> = emptyList(),
    highlight: Int = values.lastIndex,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(values) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
    }
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(132.dp)) {
            val totals = values.mapIndexed { i, v -> v + (pending.getOrNull(i) ?: 0f) }
            val max = (totals.maxOrNull() ?: 0f).coerceAtLeast(1f)
            val slot = size.width / values.size.coerceAtLeast(1)
            val bw = slot * 0.52f
            val radius = CornerRadius(bw / 3, bw / 3)
            values.forEachIndexed { i, v ->
                val x = i * slot + (slot - bw) / 2
                drawRoundRect(track, Offset(x, 0f), Size(bw, size.height), radius)
                val hTotal = size.height * (totals[i] / max) * progress.value
                if (hTotal > 0f && totals[i] > v) {
                    // Still to come this month: light, so it reads as "not paid yet".
                    drawRoundRect(color.copy(alpha = 0.22f), Offset(x, size.height - hTotal), Size(bw, hTotal), radius)
                }
                val h = size.height * (v / max) * progress.value
                if (h > 0f) {
                    drawRoundRect(
                        if (i == highlight) color else color.copy(alpha = 0.45f),
                        Offset(x, size.height - h), Size(bw, h), radius,
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            labels.forEachIndexed { i, l ->
                Text(
                    l,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (i == highlight) FontWeight.Bold else null,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
