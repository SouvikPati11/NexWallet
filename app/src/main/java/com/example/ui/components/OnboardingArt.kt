package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrandGradientEnd
import com.example.ui.theme.BrandGradientMid
import com.example.ui.theme.BrandGradientStart
import com.example.ui.theme.NexSuccess
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Splash screen cosmic orbital rings and floating crypto badges inspired by the reference design.
 */
@Composable
fun SplashHeroOrbit(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "splash_orbit")
    val floatPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "float_phase"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.56f

            // Glowing nebula aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BrandGradientMid.copy(alpha = 0.34f),
                        BrandGradientEnd.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = size.width * 0.55f
                ),
                radius = size.width * 0.55f,
                center = Offset(cx, cy)
            )

            // Tilted orbital ellipse
            rotate(degrees = -14f, pivot = Offset(cx, cy)) {
                drawOval(
                    brush = Brush.linearGradient(
                        listOf(BrandGradientStart.copy(alpha = 0.8f), Color(0xFF38BDF8).copy(alpha = 0.5f))
                    ),
                    topLeft = Offset(cx - size.width * 0.42f, cy - size.height * 0.18f),
                    size = Size(size.width * 0.84f, size.height * 0.36f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            rotate(degrees = 18f, pivot = Offset(cx, cy)) {
                drawOval(
                    color = BrandGradientEnd.copy(alpha = 0.35f),
                    topLeft = Offset(cx - size.width * 0.34f, cy - size.height * 0.24f),
                    size = Size(size.width * 0.68f, size.height * 0.48f),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }

            // Subtle wireframe globe arc at the bottom
            val globeR = size.width * 0.58f
            val globeCenter = Offset(cx, size.height + globeR * 0.62f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BrandGradientEnd.copy(alpha = 0.32f), Color.Transparent),
                    center = Offset(cx, size.height * 0.94f),
                    radius = size.width * 0.55f
                ),
                radius = globeR,
                center = globeCenter
            )
            drawCircle(
                color = Color(0xFF3B82F6).copy(alpha = 0.4f),
                radius = globeR,
                center = globeCenter,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        // Floating crypto emblems
        val bobA = (sin(floatPhase) * 7f).dp
        val bobB = (cos(floatPhase) * 8f).dp
        val bobC = (sin(floatPhase + 1.6f) * 6f).dp
        val bobD = (cos(floatPhase + 2.2f) * 6f).dp

        CoinBadgeIcon(
            symbol = "BTC",
            size = 54.dp,
            modifier = Modifier.offset(x = (-78).dp, y = (-26).dp + bobA)
        )
        CoinBadgeIcon(
            symbol = "ETH",
            size = 52.dp,
            modifier = Modifier.offset(x = 76.dp, y = (-12).dp + bobB)
        )
        CoinBadgeIcon(
            symbol = "USDT",
            size = 46.dp,
            modifier = Modifier.offset(x = (-8).dp, y = 24.dp + bobC)
        )
        CoinBadgeIcon(
            symbol = "TRX",
            size = 40.dp,
            modifier = Modifier.offset(x = 58.dp, y = 46.dp + bobD)
        )
    }
}

/**
 * Onboarding Page 1 Art: Shield + Padlock + Floating BTC/ETH/USDT coins.
 */
@Composable
fun OnboardingSecurityArt(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(220.dp)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f

            // Glow halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BrandGradientStart.copy(alpha = 0.32f), Color.Transparent),
                    center = Offset(cx, h * 0.48f),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(cx, h * 0.48f)
            )

            // Orbital ring
            rotate(-16f, pivot = Offset(cx, h * 0.5f)) {
                drawOval(
                    color = BrandGradientEnd.copy(alpha = 0.35f),
                    topLeft = Offset(w * 0.06f, h * 0.28f),
                    size = Size(w * 0.88f, h * 0.42f),
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }

            // Shield body
            val shield = Path().apply {
                moveTo(cx, h * 0.14f)
                lineTo(w * 0.78f, h * 0.25f)
                lineTo(w * 0.74f, h * 0.58f)
                cubicTo(w * 0.71f, h * 0.74f, cx + w * 0.10f, h * 0.83f, cx, h * 0.88f)
                cubicTo(cx - w * 0.10f, h * 0.83f, w * 0.29f, h * 0.74f, w * 0.26f, h * 0.58f)
                lineTo(w * 0.22f, h * 0.25f)
                close()
            }
            drawPath(
                path = shield,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF9061F9), BrandGradientMid, BrandGradientEnd),
                    start = Offset(w * 0.22f, h * 0.14f),
                    end = Offset(w * 0.78f, h * 0.88f)
                )
            )
            drawPath(
                path = shield,
                color = Color.White.copy(alpha = 0.28f),
                style = Stroke(width = 2.dp.toPx())
            )

            // Padlock shackle
            drawArc(
                color = Color.White,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.10f, h * 0.34f),
                size = Size(w * 0.20f, h * 0.20f),
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
            )
            // Padlock body
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(cx - w * 0.13f, h * 0.45f),
                size = Size(w * 0.26f, h * 0.21f),
                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
            )
            // Keyhole
            drawCircle(color = BrandGradientMid, radius = w * 0.032f, center = Offset(cx, h * 0.535f))
            drawLine(
                color = BrandGradientMid,
                start = Offset(cx, h * 0.54f),
                end = Offset(cx, h * 0.60f),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        CoinBadgeIcon("BTC", size = 48.dp, modifier = Modifier.offset(x = (-82).dp, y = (-6).dp))
        CoinBadgeIcon("USDT", size = 46.dp, modifier = Modifier.offset(x = 80.dp, y = 10.dp))
        CoinBadgeIcon("ETH", size = 44.dp, modifier = Modifier.offset(x = (-32).dp, y = 78.dp))
    }
}

/**
 * Onboarding Page 2 Art: Smartphone + Upward Market Chart + Floating coins.
 */
@Composable
fun OnboardingMarketArt(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(220.dp)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BrandGradientEnd.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(cx, h * 0.5f),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(cx, h * 0.5f)
            )

            // Tilted device body
            rotate(degrees = 8f, pivot = Offset(cx, h * 0.5f)) {
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(Color(0xFF1F2B56), Color(0xFF0E1531))),
                    topLeft = Offset(cx - w * 0.24f, h * 0.14f),
                    size = Size(w * 0.48f, h * 0.72f),
                    cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                )
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(BrandGradientStart.copy(alpha = 0.75f), BrandGradientEnd.copy(alpha = 0.75f))),
                    topLeft = Offset(cx - w * 0.24f, h * 0.14f),
                    size = Size(w * 0.48f, h * 0.72f),
                    cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                    style = Stroke(width = 2.5.dp.toPx())
                )

                // Rising chart bars
                val barHeights = listOf(0.14f, 0.21f, 0.18f, 0.28f, 0.35f)
                barHeights.forEachIndexed { i, frac ->
                    val bx = cx - w * 0.17f + i * w * 0.075f
                    val bh = h * frac
                    drawRoundRect(
                        color = BrandGradientEnd.copy(alpha = 0.35f + i * 0.12f),
                        topLeft = Offset(bx, h * 0.70f - bh),
                        size = Size(w * 0.048f, bh),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }

                // Growth trend line
                val trend = Path().apply {
                    moveTo(cx - w * 0.18f, h * 0.58f)
                    lineTo(cx - w * 0.06f, h * 0.49f)
                    lineTo(cx + w * 0.02f, h * 0.52f)
                    lineTo(cx + w * 0.16f, h * 0.28f)
                }
                drawPath(
                    trend,
                    brush = Brush.linearGradient(listOf(NexSuccess, Color(0xFF60A5FA))),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                // Arrowhead
                val arrow = Path().apply {
                    moveTo(cx + w * 0.16f, h * 0.28f)
                    lineTo(cx + w * 0.08f, h * 0.29f)
                    lineTo(cx + w * 0.17f, h * 0.36f)
                    close()
                }
                drawPath(arrow, Color(0xFF60A5FA))
            }
        }

        CoinBadgeIcon("BTC", size = 46.dp, modifier = Modifier.offset(x = (-78).dp, y = 26.dp))
        CoinBadgeIcon("BNB", size = 42.dp, modifier = Modifier.offset(x = 76.dp, y = (-26).dp))
        CoinBadgeIcon("ETH", size = 42.dp, modifier = Modifier.offset(x = 46.dp, y = 66.dp))
    }
}

/**
 * Onboarding Page 3 Art: Non-custodial Key Vault & Multi-chain rings.
 */
@Composable
fun OnboardingKeysArt(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(220.dp)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NexSuccess.copy(alpha = 0.22f), BrandGradientMid.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(cx, cy)
            )

            // Concentric vault rings
            drawCircle(
                brush = Brush.linearGradient(listOf(BrandGradientStart, BrandGradientEnd)),
                radius = w * 0.34f,
                center = Offset(cx, cy),
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = BrandGradientMid.copy(alpha = 0.3f),
                radius = w * 0.26f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Center vault badge
            drawCircle(
                brush = Brush.linearGradient(listOf(BrandGradientStart, BrandGradientMid, BrandGradientEnd)),
                radius = w * 0.21f,
                center = Offset(cx, cy)
            )

            // Crisp key icon
            rotate(-45f, pivot = Offset(cx, cy)) {
                drawCircle(
                    color = Color.White,
                    radius = w * 0.068f,
                    center = Offset(cx - w * 0.055f, cy),
                    style = Stroke(width = 6.dp.toPx())
                )
                drawLine(
                    color = Color.White,
                    start = Offset(cx + w * 0.015f, cy),
                    end = Offset(cx + w * 0.125f, cy),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White,
                    start = Offset(cx + w * 0.075f, cy),
                    end = Offset(cx + w * 0.075f, cy + h * 0.048f),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White,
                    start = Offset(cx + w * 0.115f, cy),
                    end = Offset(cx + w * 0.115f, cy + h * 0.038f),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        CoinBadgeIcon("BTC", size = 38.dp, modifier = Modifier.offset(x = (-78).dp, y = (-52).dp))
        CoinBadgeIcon("ETH", size = 38.dp, modifier = Modifier.offset(x = 78.dp, y = (-44).dp))
        CoinBadgeIcon("TRX", size = 36.dp, modifier = Modifier.offset(x = (-68).dp, y = 62.dp))
        CoinBadgeIcon("USDT", size = 38.dp, modifier = Modifier.offset(x = 66.dp, y = 58.dp))
    }
}
