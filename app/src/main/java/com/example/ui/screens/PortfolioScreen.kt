package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.data.CurrencyFormatter
import com.example.core.model.AssetBalanceStatus
import com.example.core.model.CryptoAsset
import com.example.core.model.FiatCurrency
import com.example.core.model.MainUiState
import com.example.ui.components.AllocationSlice
import com.example.ui.components.CoinBadgeIcon
import com.example.ui.components.DonutAllocationChart
import com.example.ui.components.NetworkModeBadge
import com.example.ui.components.NetworkStandardChip
import com.example.ui.components.NexCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CoinBitcoinOrange
import com.example.ui.theme.CoinBnbYellow
import com.example.ui.theme.CoinEthereumPurple
import com.example.ui.theme.CoinTronRed
import com.example.ui.theme.CoinUsdtTeal
import com.example.ui.theme.NexSuccess
import com.example.ui.theme.NexTheme
import com.example.ui.theme.NexWarning
import java.util.Locale

private val CoinSolanaTeal = Color(0xFF14F195)

@Composable
fun PortfolioScreen(
    uiState: MainUiState,
    onAssetClick: (String) -> Unit,
    onRefreshAll: () -> Unit,
    onNavigateMarket: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryCurrency = uiState.selectedFiatCurrency
    val secondaryCurrency = if (primaryCurrency == FiatCurrency.USD) FiatCurrency.INR else FiatCurrency.USD
    val fxRates = uiState.fxRates

    val totalPrimary = uiState.totalBalanceIn(primaryCurrency)
    val totalSecondary = uiState.totalBalanceIn(secondaryCurrency)
    val totalUsd = uiState.totalBalanceUsd

    val slices = remember(uiState.assets, totalUsd) {
        if (totalUsd == null || totalUsd <= 0.0) emptyList()
        else {
            val grouped = uiState.assets.groupBy { it.symbol }
            val order = listOf(
                "BTC" to CoinBitcoinOrange,
                "ETH" to CoinEthereumPurple,
                "BNB" to CoinBnbYellow,
                "SOL" to CoinSolanaTeal,
                "USDT" to CoinUsdtTeal,
                "TRX" to CoinTronRed
            )
            order.mapNotNull { (symbol, color) ->
                val sum = grouped[symbol]?.sumOf { it.valueUsd ?: 0.0 } ?: 0.0
                if (sum <= 0.0) null
                else AllocationSlice(
                    label = symbol,
                    percentage = ((sum / totalUsd) * 100.0).toFloat(),
                    color = color
                )
            }
        }
    }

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
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Portfolio",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NetworkModeBadge(
                                label = "On-Chain",
                                tint = NexSuccess,
                                containerColor = NexTheme.colors.successContainer
                            )
                            MarketStatusChip(status = uiState.marketStatus, onRetry = onRefreshAll)
                        }
                    }
                    IconButton(
                        onClick = onRefreshAll,
                        modifier = Modifier.testTag("portfolio_refresh_button")
                    ) {
                        if (uiState.isRefreshingBalances || uiState.isRefreshingMarket) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh portfolio balances",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }

            // Donut Chart & Summary Card
            item {
                NexCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        DonutAllocationChart(
                            slices = slices,
                            strokeWidth = 18.dp,
                            modifier = Modifier
                                .size(144.dp)
                                .testTag("portfolio_allocation_chart")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Assets",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${uiState.assets.size}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = when {
                                    !uiState.isBalanceVisible -> "••••••"
                                    totalPrimary != null -> CurrencyFormatter.formatFiat(totalPrimary, primaryCurrency)
                                    uiState.isRefreshingBalances -> "Syncing…"
                                    else -> "—"
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    !uiState.isBalanceVisible -> "≈ ${secondaryCurrency.symbol}••••••"
                                    totalSecondary != null -> "≈ ${CurrencyFormatter.formatFiat(totalSecondary, secondaryCurrency)}"
                                    !uiState.walletInitialized -> "Create or import a wallet"
                                    else -> "Tap refresh to sync"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.size(4.dp))

                            if (slices.isEmpty()) {
                                Text(
                                    text = if (!uiState.walletInitialized) {
                                        "Allocation appears once your wallet has on-chain balances."
                                    } else if (uiState.isRefreshingBalances) {
                                        "Reading BTC, ETH, BSC, TRON & Solana balances…"
                                    } else {
                                        "No non-zero on-chain balances found yet."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                slices.forEach { slice ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(slice.color)
                                            )
                                            Text(
                                                text = slice.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                        }
                                        Text(
                                            text = "${String.format(Locale.US, "%.1f", slice.percentage)}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.balanceSyncError != null) {
                item {
                    Text(
                        text = "Sync notice: ${uiState.balanceSyncError}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexWarning
                    )
                }
            }

            item {
                SectionHeader(
                    title = "Your Assets",
                    actionLabel = "Market >",
                    onActionClick = onNavigateMarket
                )
            }

            items(uiState.assets, key = { it.id }) { asset ->
                PortfolioAssetCard(
                    asset = asset,
                    primaryCurrency = primaryCurrency,
                    fxRates = fxRates,
                    isBalanceVisible = uiState.isBalanceVisible,
                    onClick = { onAssetClick(asset.id) }
                )
            }
        }
    }
}

@Composable
private fun PortfolioAssetCard(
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
            CurrencyFormatter.formatFiat(it, primaryCurrency)
        } ?: "Rate unavailable"
    }

    NexCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("portfolio_asset_${asset.id}"),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoinBadgeIcon(
                symbol = asset.symbol,
                size = 42.dp,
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
