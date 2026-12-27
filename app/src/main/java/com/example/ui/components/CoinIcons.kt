package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.BlockchainNetwork
import com.example.ui.theme.CoinBitcoinOrange
import com.example.ui.theme.CoinBnbYellow
import com.example.ui.theme.CoinEthereumPurple
import com.example.ui.theme.CoinTronRed
import com.example.ui.theme.CoinUsdtTeal

fun coinAccentColor(symbol: String): Color = when (symbol.uppercase()) {
    "BTC" -> CoinBitcoinOrange
    "ETH" -> CoinEthereumPurple
    "BNB" -> CoinBnbYellow
    "TRX" -> CoinTronRed
    "USDT" -> CoinUsdtTeal
    "SOL" -> Color(0xFF14F195)
    else -> CoinEthereumPurple
}

@Composable
fun CoinBadgeIcon(
    symbol: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    network: BlockchainNetwork? = null,
    showNetworkBadge: Boolean = false
) {
    val upper = symbol.uppercase()
    val baseColor = coinAccentColor(upper)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
        ) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f

            // Rich subtle radial gradient sphere background
            drawCircle(
                brush = if (upper == "SOL") {
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF9945FF), Color(0xFF14F195)),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    )
                } else {
                    Brush.radialGradient(
                        colors = listOf(baseColor.copy(alpha = 0.92f), baseColor),
                        center = Offset(w * 0.35f, h * 0.28f),
                        radius = w * 0.85f
                    )
                },
                radius = w / 2f
            )

            when (upper) {
                "BTC" -> {
                    val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    // Tilted subtle B glyph
                    val top = h * 0.27f
                    val bot = h * 0.73f
                    val mid = h * 0.50f
                    val lx = w * 0.39f
                    // Vertical stems
                    drawLine(Color.White, Offset(w * 0.45f, h * 0.19f), Offset(w * 0.45f, h * 0.27f), w * 0.065f, StrokeCap.Round)
                    drawLine(Color.White, Offset(w * 0.54f, h * 0.19f), Offset(w * 0.54f, h * 0.27f), w * 0.065f, StrokeCap.Round)
                    drawLine(Color.White, Offset(w * 0.45f, h * 0.73f), Offset(w * 0.45f, h * 0.81f), w * 0.065f, StrokeCap.Round)
                    drawLine(Color.White, Offset(w * 0.54f, h * 0.73f), Offset(w * 0.54f, h * 0.81f), w * 0.065f, StrokeCap.Round)
                    val path = Path().apply {
                        moveTo(lx, top)
                        lineTo(w * 0.57f, top)
                        cubicTo(w * 0.70f, top, w * 0.70f, mid, w * 0.57f, mid)
                        lineTo(lx, mid)
                        moveTo(w * 0.57f, mid)
                        cubicTo(w * 0.73f, mid, w * 0.73f, bot, w * 0.57f, bot)
                        lineTo(lx, bot)
                        lineTo(lx, top)
                    }
                    drawPath(path, Color.White, style = stroke)
                }

                "ETH" -> {
                    val topPath = Path().apply {
                        moveTo(cx, h * 0.18f)
                        lineTo(w * 0.72f, h * 0.52f)
                        lineTo(cx, h * 0.63f)
                        lineTo(w * 0.28f, h * 0.52f)
                        close()
                    }
                    drawPath(topPath, Color.White.copy(alpha = 0.96f))

                    val rightFacet = Path().apply {
                        moveTo(cx, h * 0.18f)
                        lineTo(w * 0.72f, h * 0.52f)
                        lineTo(cx, h * 0.63f)
                        close()
                    }
                    drawPath(rightFacet, Color(0xFFDCE4FF).copy(alpha = 0.8f))

                    val bottomPath = Path().apply {
                        moveTo(cx, h * 0.68f)
                        lineTo(w * 0.72f, h * 0.56f)
                        lineTo(cx, h * 0.84f)
                        lineTo(w * 0.28f, h * 0.56f)
                        close()
                    }
                    drawPath(bottomPath, Color.White.copy(alpha = 0.92f))
                }

                "BNB" -> {
                    val s = w * 0.11f
                    fun drawDiamond(dx: Float, dy: Float, rad: Float) {
                        val p = Path().apply {
                            moveTo(dx, dy - rad)
                            lineTo(dx + rad, dy)
                            lineTo(dx, dy + rad)
                            lineTo(dx - rad, dy)
                            close()
                        }
                        drawPath(p, Color.White)
                    }
                    drawDiamond(cx, cy - h * 0.20f, s * 1.15f)
                    drawDiamond(cx, cy + h * 0.20f, s * 1.15f)
                    drawDiamond(cx - w * 0.20f, cy, s)
                    drawDiamond(cx + w * 0.20f, cy, s)
                    drawDiamond(cx, cy, s * 0.92f)
                }

                "TRX" -> {
                    val outer = Path().apply {
                        moveTo(w * 0.25f, h * 0.25f)
                        lineTo(w * 0.78f, h * 0.36f)
                        lineTo(w * 0.44f, h * 0.79f)
                        close()
                    }
                    drawPath(
                        outer,
                        Color.White,
                        style = Stroke(width = w * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawLine(Color.White, Offset(w * 0.25f, h * 0.25f), Offset(w * 0.54f, h * 0.47f), w * 0.055f, StrokeCap.Round)
                    drawLine(Color.White, Offset(w * 0.78f, h * 0.36f), Offset(w * 0.54f, h * 0.47f), w * 0.055f, StrokeCap.Round)
                    drawLine(Color.White, Offset(w * 0.44f, h * 0.79f), Offset(w * 0.54f, h * 0.47f), w * 0.055f, StrokeCap.Round)
                    drawLine(Color.White, Offset(w * 0.67f, h * 0.28f), Offset(w * 0.54f, h * 0.47f), w * 0.04f, StrokeCap.Round)
                }

                "USDT" -> {
                    drawLine(Color.White, Offset(w * 0.27f, h * 0.30f), Offset(w * 0.73f, h * 0.30f), w * 0.10f, StrokeCap.Round)
                    drawLine(Color.White, Offset(cx, h * 0.30f), Offset(cx, h * 0.76f), w * 0.10f, StrokeCap.Round)
                    val ring = Path().apply {
                        moveTo(w * 0.24f, h * 0.51f)
                        cubicTo(w * 0.32f, h * 0.59f, w * 0.68f, h * 0.59f, w * 0.76f, h * 0.51f)
                    }
                    drawPath(ring, Color.White, style = Stroke(width = w * 0.058f, cap = StrokeCap.Round))
                }

                "SOL" -> {
                    val barH = h * 0.10f
                    val skew = w * 0.08f
                    val left = w * 0.24f
                    val right = w * 0.76f
                    listOf(0.28f to false, 0.45f to true, 0.62f to false).forEach { (yf, flip) ->
                        val top = h * yf
                        val p = Path().apply {
                            if (!flip) {
                                moveTo(left + skew, top)
                                lineTo(right, top)
                                lineTo(right - skew, top + barH)
                                lineTo(left, top + barH)
                            } else {
                                moveTo(left, top)
                                lineTo(right - skew, top)
                                lineTo(right, top + barH)
                                lineTo(left + skew, top + barH)
                            }
                            close()
                        }
                        drawPath(p, Color.White)
                    }
                }
            }
        }

        if (showNetworkBadge && network != null && network.tokenStandard != null && upper == "USDT") {
            val badgeColor = when (network) {
                BlockchainNetwork.ETHEREUM -> CoinEthereumPurple
                BlockchainNetwork.BNB_SMART_CHAIN -> CoinBnbYellow
                BlockchainNetwork.TRON -> CoinTronRed
                BlockchainNetwork.SOLANA -> Color(0xFF9945FF)
                BlockchainNetwork.BITCOIN -> CoinBitcoinOrange
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * 0.40f)
                    .clip(CircleShape)
                    .background(badgeColor)
                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = network.shortName.take(1),
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun NetworkStandardChip(
    label: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accentColor.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}
