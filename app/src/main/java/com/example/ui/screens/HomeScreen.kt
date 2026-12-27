package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.data.CurrencyFormatter
import com.example.core.model.CryptoAsset
import com.example.core.model.MainUiState
import com.example.core.model.MarketStatus
import com.example.ui.components.CoinBadgeIcon
import com.example.ui.components.DemoTestnetBadge
import com.example.ui.components.NetworkStandardChip
import com.example.ui.components.NexCard
import com.example.ui.components.NexWalletLogoMark
import com.example.ui.components.SectionHeader
import com.example.ui.components.SparklineChart
import com.example.ui.theme.BrandGradientEnd
import com.example.ui.theme.BrandGradientMid
import com.example.ui.theme.BrandGradientStart
import com.example.ui.theme.NexError
import com.example.ui.theme.NexSuccess
import com.example.ui.theme.NexTheme
import com.example.ui.theme.NexWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: MainUiState,
    onToggleBalanceVisibility: () -> Unit,
    onRefresh: () -> Unit,
    onNavigateSend: (String?) -> Unit,
    onNavigateReceive: (String?) -> Unit,
    onNavigateMarket: () -> Unit,
    onNavigateCoinDetail: (String) -> Unit,
    onOpenSwapInfo: () -> Unit,
    onOpenBuyInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showNotificationsSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Greeting Header with Official NexWallet Logo Mark
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        NexWalletLogoMark(size = 32.dp)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hello, ${uiState.userName}!",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "NexWallet • ${uiState.walletLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("home_refresh_button")
                    ) {
                        if (uiState.isRefreshingMarket) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh live prices",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = { showNotificationsSheet = true },
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Notifications",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(NexError)
                            )
                        }
                    }
                }
            }

            // Explicit Separation Pills: DEMO WALLET vs REAL MARKET PRICE STATUS
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DemoTestnetBadge(label = "DEMO WALLET")
                    MarketStatusChip(
                        status = uiState.marketStatus,
                        onRetry = onRefresh
                    )
                }
            }

            // Signature Hero Total Balance Card (Reference Layout)
            item {
                val btcSpark = uiState.marketCoins.firstOrNull { it.symbol == "BTC" }?.sparkline7d.orEmpty()
                BalanceHeroCard(
                    totalUsd = uiState.totalBalanceUsd,
                    totalInr = uiState.totalBalanceInr,
                    change24hPercent = uiState.portfolio24hChangePercent,
                    isVisible = uiState.isBalanceVisible,
                    sparkline = btcSpark,
                    marketStatus = uiState.marketStatus,
                    onToggleVisibility = onToggleBalanceVisibility,
                    onRetryPrices = onRefresh
                )
            }

            // Quick Actions Row (Send, Receive, Swap, Buy)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    QuickActionItem(
                        label = "Send",
                        icon = Icons.Rounded.ArrowUpward,
                        gradient = Brush.linearGradient(listOf(BrandGradientStart, BrandGradientMid)),
                        onClick = { onNavigateSend(null) },
                        testTag = "quick_action_send"
                    )
                    QuickActionItem(
                        label = "Receive",
                        icon = Icons.Rounded.ArrowDownward,
                        gradient = Brush.linearGradient(listOf(Color(0xFF4F46E5), BrandGradientEnd)),
                        onClick = { onNavigateReceive(null) },
                        testTag = "quick_action_receive"
                    )
                    QuickActionItem(
                        label = "Swap",
                        icon = Icons.Rounded.SwapHoriz,
                        gradient = Brush.linearGradient(listOf(BrandGradientMid, Color(0xFF38BDF8))),
                        onClick = onOpenSwapInfo,
                        testTag = "quick_action_swap"
                    )
                    QuickActionItem(
                        label = "Buy",
                        icon = Icons.Rounded.ShoppingBag,
                        gradient = Brush.linearGradient(listOf(Color(0xFF6366F1), BrandGradientStart)),
                        onClick = onOpenBuyInfo,
                        testTag = "quick_action_buy"
                    )
                }
            }

            // Real Market Error / Offline Banner (Never fakes prices!)
            val status = uiState.marketStatus
            if (status is MarketStatus.Error || status is MarketStatus.Cached) {
                item {
                    val message = when (status) {
                        is MarketStatus.Error -> status.message
                        is MarketStatus.Cached -> "Offline/delayed: showing cached prices from ${CurrencyFormatter.formatTime(status.updatedAtMs)}."
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (status is MarketStatus.Error) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            NexTheme.colors.warningContainer
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_market_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = if (status is MarketStatus.Error) NexError else NexWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onRefresh) {
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Crypto Prices Section (matches reference UI)
            item {
                SectionHeader(
                    title = "Crypto Prices",
                    actionLabel = "See All >",
                    onActionClick = onNavigateMarket
                )
            }

            items(uiState.marketCoins, key = { "market_${it.id}" }) { coin ->
                HomeMarketPriceRow(
                    asset = coin,
                    onClick = { onNavigateCoinDetail(coin.id) }
                )
            }

            // Demo Wallet Holdings Section (clearly labeled DEMO)
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your Demo Holdings",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    DemoTestnetBadge(label = "TESTNET")
                }
            }

            items(uiState.assets, key = { "holding_${it.id}" }) { asset ->
                HomeDemoHoldingRow(
                    asset = asset,
                    isBalanceVisible = uiState.isBalanceVisible,
                    onClick = { onNavigateCoinDetail(asset.id) }
                )
            }
        }
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotificationsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Security & Data Status",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NexTheme.colors.warningContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Wallet balances & addresses are DEMO / TESTNET only. Live mainnet broadcasting is disabled.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NexTheme.colors.successContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Public market prices are fetched directly from CoinGecko REST API v3. No wallet keys or recovery phrases are ever transmitted.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun MarketStatusChip(
    status: MarketStatus,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (label, bg, dotColor) = when (status) {
        is MarketStatus.Loading -> Triple("Loading prices…", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.primary)
        is MarketStatus.Live -> Triple("Live • ${CurrencyFormatter.formatTime(status.updatedAtMs)}", NexTheme.colors.successContainer, NexSuccess)
        is MarketStatus.Cached -> Triple("Cached • ${CurrencyFormatter.formatTime(status.updatedAtMs)}", NexTheme.colors.warningContainer, NexWarning)
        is MarketStatus.Error -> Triple("Prices Unavailable", MaterialTheme.colorScheme.errorContainer, NexError)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable(enabled = status is MarketStatus.Error || status is MarketStatus.Cached, onClick = onRetry)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = dotColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun BalanceHeroCard(
    totalUsd: Double?,
    totalInr: Double?,
    change24hPercent: Double?,
    isVisible: Boolean,
    sparkline: List<Double>,
    marketStatus: MarketStatus,
    onToggleVisibility: () -> Unit,
    onRetryPrices: () -> Unit
) {
    val isDark = NexTheme.colors.isDark
    val isPositive = (change24hPercent ?: 0.0) >= 0.0
    val cardBrush = if (isDark) {
        Brush.linearGradient(listOf(Color(0xFF1A2151), Color(0xFF131D42), Color(0xFF162552)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF6542E8), Color(0xFF4D58ED), Color(0xFF2878F0)))
    }
    val shadowMod = if (!isDark) {
        Modifier.shadow(
            elevation = 16.dp,
            shape = RoundedCornerShape(24.dp),
            spotColor = BrandGradientMid.copy(alpha = 0.35f)
        )
    } else Modifier

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(shadowMod)
            .clip(RoundedCornerShape(24.dp))
            .background(cardBrush)
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Total Balance (DEMO)",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    IconButton(
                        onClick = onToggleVisibility,
                        modifier = Modifier.testTag("toggle_balance_visibility")
                    ) {
                        Icon(
                            imageVector = if (isVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "Toggle balance visibility",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                val usdText = when {
                    !isVisible -> "••••••"
                    totalUsd != null -> CurrencyFormatter.formatUsd(totalUsd)
                    marketStatus is MarketStatus.Loading -> "Loading…"
                    else -> "Unavailable"
                }
                Text(
                    text = usdText,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.testTag("home_total_balance_usd")
                )

                val inrText = when {
                    !isVisible -> "≈ ₹••••••"
                    totalInr != null -> "≈ ${CurrencyFormatter.formatInr(totalInr)}"
                    marketStatus is MarketStatus.Loading -> "Fetching CoinGecko rates…"
                    else -> "Tap refresh to load live value"
                }
                Text(
                    text = inrText,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 1,
                    modifier = if (totalUsd == null && marketStatus !is MarketStatus.Loading) {
                        Modifier.clickable(onClick = onRetryPrices)
                    } else Modifier
                )

                Spacer(modifier = Modifier.height(6.dp))

                if (change24hPercent != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (isPositive) NexSuccess.copy(alpha = 0.24f)
                                else NexError.copy(alpha = 0.28f)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${if (isPositive) "▲" else "▼"} ${CurrencyFormatter.formatPercent(change24hPercent)} (24h)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (sparkline.size >= 2) {
                SparklineChart(
                    data = sparkline,
                    isPositive = isPositive,
                    strokeWidth = 2.6.dp,
                    modifier = Modifier
                        .width(96.dp)
                        .height(64.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickActionItem(
    label: String,
    icon: ImageVector,
    gradient: Brush,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(gradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun HomeMarketPriceRow(
    asset: CryptoAsset,
    onClick: () -> Unit
) {
    val isPositive = (asset.change24hPercent ?: 0.0) >= 0.0
    val changeColor = if (isPositive) NexSuccess else NexError

    NexCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_price_${asset.symbol.lowercase()}"),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoinBadgeIcon(symbol = asset.symbol, size = 40.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1.1f)) {
                Text(
                    text = asset.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = asset.symbol,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SparklineChart(
                data = asset.sparkline7d,
                isPositive = isPositive,
                strokeWidth = 1.9.dp,
                modifier = Modifier
                    .width(56.dp)
                    .height(28.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = asset.priceUsd?.let { CurrencyFormatter.formatSmartUsd(it) } ?: "—",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = asset.priceInr?.let { CurrencyFormatter.formatSmartInr(it) } ?: "—",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = asset.change24hPercent?.let {
                        "${if (isPositive) "▲" else "▼"} ${CurrencyFormatter.formatPercent(it)}"
                    } ?: "—",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (asset.change24hPercent != null) changeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun HomeDemoHoldingRow(
    asset: CryptoAsset,
    isBalanceVisible: Boolean,
    onClick: () -> Unit
) {
    NexCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_asset_${asset.id}"),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoinBadgeIcon(
                symbol = asset.symbol,
                size = 38.dp,
                network = asset.network,
                showNetworkBadge = true
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = asset.symbol,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    if (asset.tokenStandardLabel != null) {
                        NetworkStandardChip(label = asset.tokenStandardLabel)
                    }
                }
                Text(
                    text = "${asset.network.displayName} • DEMO",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isBalanceVisible) {
                        "${CurrencyFormatter.formatCrypto(asset.balance, 4)} ${asset.symbol}"
                    } else {
                        "••• ${asset.symbol}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isBalanceVisible) {
                        asset.valueInr?.let { "≈ ${CurrencyFormatter.formatInr(it)}" } ?: "Price unavailable"
                    } else {
                        "••••"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
