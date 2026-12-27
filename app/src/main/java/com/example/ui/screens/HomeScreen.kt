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
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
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
import com.example.core.model.AssetBalanceStatus
import com.example.core.model.CryptoAsset
import com.example.core.model.FiatCurrency
import com.example.core.model.MainUiState
import com.example.core.model.MarketStatus
import com.example.ui.components.CoinBadgeIcon
import com.example.ui.components.NetworkModeBadge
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
    onRefreshAll: () -> Unit,
    onNavigateSend: (String?) -> Unit,
    onNavigateReceive: (String?) -> Unit,
    onNavigateReceiveHistory: () -> Unit,
    onNavigateMarket: () -> Unit,
    onNavigateCoinDetail: (String) -> Unit,
    onOpenSwapInfo: () -> Unit,
    onOpenWalletSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showStatusSheet by remember { mutableStateOf(false) }
    val primaryCurrency = uiState.selectedFiatCurrency
    val secondaryCurrency = if (primaryCurrency == FiatCurrency.USD) FiatCurrency.INR else FiatCurrency.USD
    val fxRates = uiState.fxRates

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
                            text = uiState.walletLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Your Crypto. Your Control.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onRefreshAll,
                        modifier = Modifier.testTag("home_refresh_button")
                    ) {
                        if (uiState.isRefreshingMarket || uiState.isRefreshingBalances) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh prices and balances",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = { showStatusSheet = true },
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Security and sync status",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                            if (uiState.walletIntegrityError != null || uiState.balanceSyncError != null) {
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
            }

            // Wallet Integrity Warning Banner (never silently wipes wallet!)
            val integrityErr = uiState.walletIntegrityError
            if (integrityErr != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, NexError.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_integrity_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = NexError,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Vault Recovery Notice",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = integrityErr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                TextButton(onClick = onOpenWalletSetup, contentPadding = PaddingValues(0.dp)) {
                                    Text("Re-Import Recovery Phrase", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Network Mode & Live Market Status Pills
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NetworkModeBadge(
                        label = "On-Chain • Read-Only",
                        tint = NexSuccess,
                        containerColor = NexTheme.colors.successContainer
                    )
                    MarketStatusChip(
                        status = uiState.marketStatus,
                        onRetry = onRefreshAll
                    )
                }
            }

            // Signature Hero Total Balance Card
            item {
                val btcSpark = uiState.marketCoins.firstOrNull { it.symbol == "BTC" }?.sparkline7d.orEmpty()
                BalanceHeroCard(
                    totalPrimary = uiState.totalBalanceIn(primaryCurrency),
                    totalSecondary = uiState.totalBalanceIn(secondaryCurrency),
                    primaryCurrency = primaryCurrency,
                    secondaryCurrency = secondaryCurrency,
                    change24hPercent = uiState.portfolio24hChangePercent,
                    isVisible = uiState.isBalanceVisible,
                    isRefreshingBalances = uiState.isRefreshingBalances,
                    hasWallet = uiState.walletInitialized && uiState.walletAddresses.isNotEmpty(),
                    sparkline = btcSpark,
                    marketStatus = uiState.marketStatus,
                    onToggleVisibility = onToggleBalanceVisibility,
                    onRetry = onRefreshAll,
                    onSetupWallet = onOpenWalletSetup
                )
            }

            // Quick Actions Row (Send, Receive, History, Swap)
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
                        label = "History",
                        icon = Icons.Rounded.History,
                        gradient = Brush.linearGradient(listOf(BrandGradientMid, Color(0xFF38BDF8))),
                        onClick = onNavigateReceiveHistory,
                        testTag = "quick_action_history"
                    )
                    QuickActionItem(
                        label = "Swap",
                        icon = Icons.Rounded.SwapHoriz,
                        gradient = Brush.linearGradient(listOf(Color(0xFF6366F1), BrandGradientStart)),
                        onClick = onOpenSwapInfo,
                        testTag = "quick_action_swap"
                    )
                }
            }

            // Real Market Error / Offline Banner (Never fakes prices!)
            val status = uiState.marketStatus
            if (status is MarketStatus.Error || status is MarketStatus.Cached) {
                item {
                    val message = when (status) {
                        is MarketStatus.Error -> status.message
                        is MarketStatus.Cached -> "Showing cached prices from ${CurrencyFormatter.formatTime(status.updatedAtMs)}. ${status.errorMessage}"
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
                            TextButton(onClick = onRefreshAll) {
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Live Crypto Prices Section (BTC, ETH, BNB, TRX, USDT, SOL)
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
                    primaryCurrency = primaryCurrency,
                    secondaryCurrency = secondaryCurrency,
                    fxRates = fxRates,
                    onClick = { onNavigateCoinDetail(coin.id) }
                )
            }

            // Real On-Chain Wallet Holdings Section
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your On-Chain Assets",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    if (uiState.lastBalanceSyncMs > 0L) {
                        Text(
                            text = "Synced ${CurrencyFormatter.formatTime(uiState.lastBalanceSyncMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (uiState.isRefreshingBalances) {
                        Text(
                            text = "Syncing…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            val balErr = uiState.balanceSyncError
            if (balErr != null) {
                item {
                    Text(
                        text = "Some networks could not sync: $balErr",
                        style = MaterialTheme.typography.labelSmall,
                        color = NexWarning,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            items(uiState.assets, key = { "holding_${it.id}" }) { asset ->
                HomeHoldingRow(
                    asset = asset,
                    primaryCurrency = primaryCurrency,
                    fxRates = fxRates,
                    isBalanceVisible = uiState.isBalanceVisible,
                    onClick = { onNavigateCoinDetail(asset.id) }
                )
            }
        }
    }

    if (showStatusSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStatusSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Security & Network Status",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NexTheme.colors.successContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Balances, fees, and incoming transactions are fetched live from public mainnet nodes/explorers (BTC Blockstream, ETH/BSC PublicNode + Routescan, TRON TronGrid, Solana Mainnet RPC) using public addresses only.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NexTheme.colors.warningContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Outbound mainnet transaction broadcasting is locked pending full signing, construction, and security verification. No fake or simulated transactions are ever submitted.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Private keys and BIP-39 recovery phrases remain encrypted on-device with Android Keystore AES-256-GCM and are never transmitted or logged.",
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
    totalPrimary: Double?,
    totalSecondary: Double?,
    primaryCurrency: FiatCurrency,
    secondaryCurrency: FiatCurrency,
    change24hPercent: Double?,
    isVisible: Boolean,
    isRefreshingBalances: Boolean,
    hasWallet: Boolean,
    sparkline: List<Double>,
    marketStatus: MarketStatus,
    onToggleVisibility: () -> Unit,
    onRetry: () -> Unit,
    onSetupWallet: () -> Unit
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
                        text = "Total Balance (${primaryCurrency.code})",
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

                val primaryText = when {
                    !isVisible -> "••••••"
                    !hasWallet -> "No Wallet"
                    totalPrimary != null -> CurrencyFormatter.formatFiat(totalPrimary, primaryCurrency)
                    isRefreshingBalances || marketStatus is MarketStatus.Loading -> "Syncing…"
                    else -> "—"
                }
                Text(
                    text = primaryText,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.testTag("home_total_balance")
                )

                val secondaryText = when {
                    !isVisible -> "≈ ${secondaryCurrency.symbol}••••••"
                    !hasWallet -> "Tap to create or import a wallet"
                    totalSecondary != null -> "≈ ${CurrencyFormatter.formatFiat(totalSecondary, secondaryCurrency)}"
                    isRefreshingBalances -> "Reading on-chain balances…"
                    else -> "Tap refresh to sync balances & rates"
                }
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 1,
                    modifier = Modifier.clickable(enabled = !hasWallet || totalPrimary == null) {
                        if (!hasWallet) onSetupWallet() else onRetry()
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                if (change24hPercent != null && hasWallet) {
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
    primaryCurrency: FiatCurrency,
    secondaryCurrency: FiatCurrency,
    fxRates: Map<String, Double>,
    onClick: () -> Unit
) {
    val isPositive = (asset.change24hPercent ?: 0.0) >= 0.0
    val changeColor = if (isPositive) NexSuccess else NexError
    val primaryPrice = asset.priceIn(primaryCurrency, fxRates)
    val secondaryPrice = asset.priceIn(secondaryCurrency, fxRates)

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
                    text = primaryPrice?.let { CurrencyFormatter.formatSmartFiat(it, primaryCurrency) } ?: "—",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = secondaryPrice?.let { CurrencyFormatter.formatSmartFiat(it, secondaryCurrency) } ?: "—",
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
private fun HomeHoldingRow(
    asset: CryptoAsset,
    primaryCurrency: FiatCurrency,
    fxRates: Map<String, Double>,
    isBalanceVisible: Boolean,
    onClick: () -> Unit
) {
    val balText = when {
        !isBalanceVisible -> "••• ${asset.symbol}"
        asset.balance != null -> "${CurrencyFormatter.formatCrypto(asset.balance, 4)} ${asset.symbol}"
        asset.balanceStatus == AssetBalanceStatus.SYNCING -> "Syncing…"
        asset.balanceStatus == AssetBalanceStatus.ERROR -> "Unavailable"
        asset.balanceStatus == AssetBalanceStatus.NO_ADDRESS -> "No address"
        else -> "—"
    }
    val valText = when {
        !isBalanceVisible -> "••••"
        asset.balance == null -> asset.balanceError?.take(28) ?: asset.network.shortName
        else -> asset.valueIn(primaryCurrency, fxRates)?.let {
            "≈ ${CurrencyFormatter.formatFiat(it, primaryCurrency)}"
        } ?: "Rate unavailable"
    }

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
                    text = asset.network.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = balText,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = valText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (asset.balanceStatus == AssetBalanceStatus.ERROR) NexWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
