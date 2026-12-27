package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrandGradientEnd
import com.example.ui.theme.BrandGradientMid
import com.example.ui.theme.BrandGradientStart

/**
 * Sleek geometric gradient ribbon "N" logo mark matching the NexWallet reference identity.
 */
@Composable
fun NexWalletLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "NexWallet logo" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = w * 0.21f

        val leftX = w * 0.22f
        val rightX = w * 0.78f
        val topY = h * 0.20f
        val bottomY = h * 0.80f

        // Left upward leg
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(BrandGradientStart, Color(0xFF9F67FF)),
                start = Offset(leftX, bottomY),
                end = Offset(leftX + w * 0.10f, topY)
            ),
            start = Offset(leftX - w * 0.02f, bottomY),
            end = Offset(leftX + w * 0.10f, topY),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )

        // Right upward leg
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(BrandGradientMid, BrandGradientEnd),
                start = Offset(rightX - w * 0.10f, bottomY),
                end = Offset(rightX + w * 0.02f, topY)
            ),
            start = Offset(rightX - w * 0.10f, bottomY),
            end = Offset(rightX + w * 0.02f, topY),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )

        // Glossy diagonal ribbon sweeping over both legs for 3D depth
        val diagPath = Path().apply {
            moveTo(leftX + w * 0.10f, topY)
            lineTo(rightX - w * 0.10f, bottomY)
        }
        drawPath(
            path = diagPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFA78BFA), BrandGradientMid, Color(0xFF3B82F6)),
                start = Offset(leftX, topY),
                end = Offset(rightX, bottomY)
            ),
            style = Stroke(width = strokeW * 1.02f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Subtle specular highlight along top edge of diagonal ribbon
        drawLine(
            color = Color.White.copy(alpha = 0.28f),
            start = Offset(leftX + w * 0.13f, topY + h * 0.02f),
            end = Offset(rightX - w * 0.14f, bottomY - h * 0.12f),
            strokeWidth = strokeW * 0.14f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun NexWalletWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 34.sp,
    lightOnDark: Boolean = false,
    showTagline: Boolean = true,
    taglineColor: Color? = null
) {
    val nexColor = if (lightOnDark) Color.White else MaterialTheme.colorScheme.onBackground
    val secondaryColor = taglineColor
        ?: if (lightOnDark) Color(0xFFC4CAE8) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = nexColor, fontWeight = FontWeight.Bold)) {
                    append("Nex")
                }
                withStyle(
                    SpanStyle(
                        brush = Brush.linearGradient(
                            listOf(BrandGradientStart, BrandGradientMid, BrandGradientEnd)
                        ),
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    append("Wallet")
                }
            },
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = fontSize,
                letterSpacing = (-0.6).sp
            )
        )
        if (showTagline) {
            Text(
                text = "Your Crypto. Your Control.",
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryColor
            )
        }
    }
}

@Composable
fun NexWalletBrandLockup(
    modifier: Modifier = Modifier,
    logoSize: Dp = 84.dp,
    fontSize: TextUnit = 36.sp,
    lightOnDark: Boolean = false,
    showTagline: Boolean = true
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NexWalletLogoMark(size = logoSize)
        NexWalletWordmark(
            fontSize = fontSize,
            lightOnDark = lightOnDark,
            showTagline = showTagline
        )
    }
}

@Composable
fun NexWalletMiniHeaderBrand(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NexWalletLogoMark(size = 28.dp)
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)) {
                    append("Nex")
                }
                withStyle(
                    SpanStyle(
                        brush = Brush.linearGradient(listOf(BrandGradientMid, BrandGradientEnd)),
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    append("Wallet")
                }
            },
            style = MaterialTheme.typography.titleLarge
        )
    }
}
