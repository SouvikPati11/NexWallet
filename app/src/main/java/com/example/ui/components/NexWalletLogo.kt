package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BrandGradientEnd
import com.example.ui.theme.BrandGradientMid
import com.example.ui.theme.BrandGradientStart
import com.example.ui.theme.NexTheme

/**
 * Official NexWallet icon-only logo asset (preserved proportions, transparent background).
 */
@Composable
fun NexWalletLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    Image(
        painter = painterResource(id = R.drawable.nexwallet_logo_mark),
        contentDescription = "NexWallet logo",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}

@Composable
fun NexWalletWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 34.sp,
    lightOnDark: Boolean = NexTheme.colors.isDark,
    showTagline: Boolean = true,
    taglineColor: Color? = null
) {
    val nexColor = if (lightOnDark) Color.White else MaterialTheme.colorScheme.onBackground
    val secondaryColor = taglineColor
        ?: if (lightOnDark) Color(0xFFC4CAE8) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(1.dp)
                        .background(secondaryColor.copy(alpha = 0.55f))
                )
                Text(
                    text = "Your Crypto. Your Control.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryColor
                )
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(1.dp)
                        .background(secondaryColor.copy(alpha = 0.55f))
                )
            }
        }
    }
}

/**
 * Full official NexWallet brand lockup.
 * - Light Theme: uses the exact supplied full logo asset (nexwallet_logo_full.png) preserving 900:700 aspect ratio.
 * - Dark Theme: pairs the supplied transparent icon-only mark (nexwallet_logo_mark.png) with high-contrast white/gradient text.
 */
@Composable
fun NexWalletBrandLockup(
    modifier: Modifier = Modifier,
    logoSize: Dp = 96.dp,
    fontSize: TextUnit = 34.sp,
    lightOnDark: Boolean = NexTheme.colors.isDark,
    showTagline: Boolean = true
) {
    if (!lightOnDark && showTagline) {
        Image(
            painter = painterResource(id = R.drawable.nexwallet_logo_full),
            contentDescription = "NexWallet — Your Crypto. Your Control.",
            contentScale = ContentScale.Fit,
            modifier = modifier
                .width((logoSize.value * 2.35f).dp.coerceIn(170.dp, 260.dp))
                .aspectRatio(900f / 700f)
        )
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NexWalletLogoMark(size = logoSize)
            NexWalletWordmark(
                fontSize = fontSize,
                lightOnDark = lightOnDark,
                showTagline = showTagline
            )
        }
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
        NexWalletLogoMark(size = 32.dp)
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
