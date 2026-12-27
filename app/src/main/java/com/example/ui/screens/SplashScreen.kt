package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.NetworkModeBadge
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NexWalletBrandLockup
import com.example.ui.components.SplashHeroOrbit
import com.example.ui.theme.BrandGradientEnd
import com.example.ui.theme.BrandGradientStart
import com.example.ui.theme.HeroDeepNavyBottom
import com.example.ui.theme.HeroDeepNavyMid
import com.example.ui.theme.HeroDeepNavyTop
import com.example.ui.theme.NexTheme
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onGetStarted: () -> Unit,
    onExistingWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale = remember { Animatable(0.84f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            scale.animateTo(1f, animationSpec = tween(620, easing = FastOutSlowInEasing))
        }
        launch {
            alpha.animateTo(1f, animationSpec = tween(550, easing = FastOutSlowInEasing))
        }
    }

    val isDark = NexTheme.colors.isDark
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(HeroDeepNavyTop, HeroDeepNavyMid, HeroDeepNavyBottom))
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFFF7F8FC),
                Color(0xFFF0EDFF),
                Color(0xFFE7F0FF)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            NetworkModeBadge(label = "Non-Custodial • Multi-Chain Wallet")
            Spacer(modifier = Modifier.weight(0.6f))

            Box(
                modifier = Modifier
                    .scale(scale.value)
                    .alpha(alpha.value)
            ) {
                NexWalletBrandLockup(
                    logoSize = 96.dp,
                    fontSize = 38.sp,
                    lightOnDark = isDark,
                    showTagline = true
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            SplashHeroOrbit(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .alpha(alpha.value)
            )

            Spacer(modifier = Modifier.weight(0.8f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(alpha.value),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GradientPrimaryButton(
                    text = "Get Started",
                    onClick = onGetStarted,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "splash_get_started_button"
                )

                OutlinedButton(
                    onClick = onExistingWallet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("splash_import_wallet_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.2.dp,
                        Brush.linearGradient(listOf(BrandGradientStart.copy(alpha = 0.65f), BrandGradientEnd.copy(alpha = 0.65f)))
                    )
                ) {
                    Text(
                        text = "I Already Have a Wallet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
