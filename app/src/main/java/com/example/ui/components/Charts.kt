package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NexError
import com.example.ui.theme.NexSuccess
import kotlin.math.roundToInt

/**
 * Compact smooth sparkline matching the NexWallet market & dashboard cards.
 */
@Composable
fun SparklineChart(
    data: List<Double>,
    isPositive: Boolean,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 2.dp
) {
    val lineColor = if (isPositive) NexSuccess else NexError
    Canvas(modifier = modifier) {
        if (data.size < 2) return@Canvas
        val minVal = data.minOrNull() ?: 0.0
        val maxVal = data.maxOrNull() ?: 1.0
        val range = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0
        val padY = size.height * 0.14f
        val usableH = size.height - padY * 2f

        val points = data.mapIndexed { idx, value ->
            val x = (idx.toFloat() / (data.size - 1)) * size.width
            val norm = ((value - minVal) / range).toFloat()
            Offset(x, size.height - padY - norm * usableH)
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val cx = (prev.x + curr.x) / 2f
                cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.22f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Interactive line chart with gradient fill and scrub readout for Coin Detail screen.
 */
@Composable
fun InteractivePriceChart(
    data: List<Double>,
    isPositive: Boolean,
    modifier: Modifier = Modifier,
    onPointSelected: (Int?) -> Unit = {}
) {
    val lineColor = if (isPositive) NexSuccess else NexError
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    Canvas(
        modifier = modifier
            .pointerInput(data) {
                detectTapGestures { offset ->
                    if (data.size >= 2) {
                        val idx = ((offset.x / size.width) * (data.size - 1))
                            .roundToInt()
                            .coerceIn(0, data.lastIndex)
                        selectedIndex = idx
                        onPointSelected(idx)
                    }
                }
            }
            .pointerInput(data) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        selectedIndex = null
                        onPointSelected(null)
                    },
                    onDragCancel = {
                        selectedIndex = null
                        onPointSelected(null)
                    },
                    onHorizontalDrag = { change, _ ->
                        if (data.size >= 2) {
                            val idx = ((change.position.x / size.width) * (data.size - 1))
                                .roundToInt()
                                .coerceIn(0, data.lastIndex)
                            selectedIndex = idx
                            onPointSelected(idx)
                        }
                    }
                )
            }
    ) {
        if (data.size < 2) return@Canvas
        // Subtle horizontal guide lines
        for (i in 0..3) {
            val y = size.height * (0.15f + i * 0.23f)
            drawLine(
                color = gridColor.copy(alpha = 0.6f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val minVal = data.minOrNull() ?: 0.0
        val maxVal = data.maxOrNull() ?: 1.0
        val range = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0
        val padY = size.height * 0.12f
        val usableH = size.height - padY * 2f

        val points = data.mapIndexed { idx, value ->
            val x = (idx.toFloat() / (data.size - 1)) * size.width
            val norm = ((value - minVal) / range).toFloat()
            Offset(x, size.height - padY - norm * usableH)
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val cx = (prev.x + curr.x) / 2f
                cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.0f))
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val focusIdx = selectedIndex ?: points.lastIndex
        val focusPt = points[focusIdx]
        if (selectedIndex != null) {
            drawLine(
                color = lineColor.copy(alpha = 0.45f),
                start = Offset(focusPt.x, 0f),
                end = Offset(focusPt.x, size.height),
                strokeWidth = 1.5.dp.toPx()
            )
        }
        drawCircle(color = lineColor.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = focusPt)
        drawCircle(color = Color.White, radius = 5.5.dp.toPx(), center = focusPt)
        drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = focusPt)
    }
}

data class AllocationSlice(
    val label: String,
    val percentage: Float,
    val color: Color
)

/**
 * Animated donut chart matching the NexWallet Portfolio allocation screen.
 */
@Composable
fun DonutAllocationChart(
    slices: List<AllocationSlice>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 20.dp,
    centerContent: @Composable () -> Unit = {}
) {
    var played by remember { mutableStateOf(false) }
    val sweepProgress by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "donut_sweep"
    )
    LaunchedEffect(Unit) { played = true }

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier = modifier, contentAlignment = androidx.compose.ui.Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Subtle background ring
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx)
            )

            val total = slices.sumOf { it.percentage.toDouble() }.toFloat().coerceAtLeast(0.01f)
            var currentAngle = -90f
            val gapDeg = if (slices.size > 1) 3.5f else 0f

            slices.forEach { slice ->
                val sliceSweep = (slice.percentage / total) * 360f * sweepProgress
                val drawSweep = (sliceSweep - gapDeg).coerceAtLeast(0f)
                if (drawSweep > 0f) {
                    drawArc(
                        color = slice.color,
                        startAngle = currentAngle + gapDeg / 2f,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                }
                currentAngle += sliceSweep
            }
        }
        centerContent()
    }
}
