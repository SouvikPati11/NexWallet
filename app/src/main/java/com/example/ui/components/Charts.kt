package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.data.CurrencyFormatter
import com.example.core.model.FiatCurrency
import com.example.core.model.PricePoint
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NexError
import com.example.ui.theme.NexSuccess
import kotlin.math.roundToInt

/**
 * Compact smooth sparkline rendering real 7D market prices.
 */
@Composable
fun SparklineChart(
    data: List<Double>,
    isPositive: Boolean,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 2.dp
) {
    val lineColor = if (isPositive) NexSuccess else NexError
    val mutedColor = MaterialTheme.colorScheme.outline
    Canvas(modifier = modifier) {
        if (data.size < 2) {
            drawLine(
                color = mutedColor,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            return@Canvas
        }
        val minVal = data.minOrNull() ?: 0.0
        val maxVal = data.maxOrNull() ?: 1.0
        val rawRange = maxVal - minVal
        val padY = size.height * 0.14f
        val usableH = size.height - padY * 2f

        val points = data.mapIndexed { idx, value ->
            val x = (idx.toFloat() / (data.size - 1)) * size.width
            val norm = if (rawRange > 0.0) ((value - minVal) / rawRange).toFloat() else 0.5f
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
 * Interactive historical market chart powered by real CoinGecko timestamp/price data.
 * Features Y-axis price labels (INR/USD), green/red trend color from real start->end delta,
 * smooth bezier path, and interactive date+price scrubbing tooltip.
 */
@Composable
fun InteractiveHistoricalChart(
    points: List<PricePoint>,
    currency: FiatCurrency,
    isShortRange: Boolean,
    modifier: Modifier = Modifier,
    onPointSelected: (PricePoint?) -> Unit = {}
) {
    if (points.size < 2) return

    val firstPrice = points.first().price
    val lastPrice = points.last().price
    val isPositive = lastPrice >= firstPrice
    val lineColor = if (isPositive) NexSuccess else NexError
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val minVal = remember(points) { points.minOf { it.price } }
    val maxVal = remember(points) { points.maxOf { it.price } }
    val midVal = (minVal + maxVal) / 2.0
    val formatPrice: (Double) -> String = remember(currency) {
        { value ->
            if (currency == FiatCurrency.INR) CurrencyFormatter.formatSmartInr(value)
            else CurrencyFormatter.formatSmartUsd(value)
        }
    }

    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val activePoint = selectedIndex?.let { points.getOrNull(it) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Tooltip bar showing selected date & price or date range summary
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activePoint != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${CurrencyFormatter.formatChartDateTime(activePoint.timestampMs, isShortRange)}  •  ${formatPrice(activePoint.price)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            } else {
                Text(
                    text = "Tap or drag chart to inspect price",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val deltaPct = if (firstPrice > 0.0) ((lastPrice - firstPrice) / firstPrice) * 100.0 else 0.0
            Text(
                text = CurrencyFormatter.formatPercent(deltaPct),
                style = MaterialTheme.typography.labelSmall,
                color = lineColor,
                fontWeight = FontWeight.Bold
            )
        }

        // Main Chart + Y-Axis labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val idx = ((offset.x / size.width) * (points.size - 1))
                                .roundToInt()
                                .coerceIn(0, points.lastIndex)
                            selectedIndex = idx
                            onPointSelected(points[idx])
                        }
                    }
                    .pointerInput(points) {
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
                                val idx = ((change.position.x / size.width) * (points.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, points.lastIndex)
                                selectedIndex = idx
                                onPointSelected(points[idx])
                            }
                        )
                    }
            ) {
                val padY = size.height * 0.10f
                val usableH = size.height - padY * 2f

                // Grid lines for Max / Mid / Min
                listOf(padY, padY + usableH / 2f, size.height - padY).forEach { y ->
                    drawLine(
                        color = gridColor.copy(alpha = 0.7f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val rawRange = maxVal - minVal
                val coords = points.mapIndexed { idx, pt ->
                    val x = (idx.toFloat() / (points.size - 1)) * size.width
                    val norm = if (rawRange > 0.0) ((pt.price - minVal) / rawRange).toFloat() else 0.5f
                    Offset(x, size.height - padY - norm * usableH)
                }

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val cx = (prev.x + curr.x) / 2f
                        cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, size.height)
                    lineTo(coords.first().x, size.height)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                val focusIdx = selectedIndex ?: coords.lastIndex
                val focusPt = coords[focusIdx]
                if (selectedIndex != null) {
                    drawLine(
                        color = lineColor.copy(alpha = 0.45f),
                        start = Offset(focusPt.x, 0f),
                        end = Offset(focusPt.x, size.height),
                        strokeWidth = 1.4.dp.toPx()
                    )
                }
                drawCircle(color = lineColor.copy(alpha = 0.24f), radius = 10.dp.toPx(), center = focusPt)
                drawCircle(color = Color.White, radius = 5.5.dp.toPx(), center = focusPt)
                drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = focusPt)
            }

            Column(
                modifier = Modifier
                    .width(74.dp)
                    .fillMaxHeight()
                    .padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = formatPrice(maxVal),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = formatPrice(midVal),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = formatPrice(minVal),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        // X-axis start / end dates
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 74.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = CurrencyFormatter.formatChartDateTime(points.first().timestampMs, isShortRange),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = CurrencyFormatter.formatChartDateTime(points.last().timestampMs, isShortRange),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

data class AllocationSlice(
    val label: String,
    val percentage: Float,
    val color: Color
)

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
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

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
