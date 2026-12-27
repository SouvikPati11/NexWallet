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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.data.CurrencyFormatter
import com.example.core.model.CryptoAsset
import com.example.core.model.MainUiState
import com.example.ui.components.AllocationSlice
import com.example.ui.components.CoinBadgeIcon
import com.example.ui.components.DemoTestnetBadge
import com.example.ui.components.DonutAllocationChart
import com.example.ui.components.NetworkStandardChip
import com.example.ui.components.NexCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CoinBitcoinOrange
import com.example.ui.theme.CoinBnbYellow
import com.example.ui.theme.CoinEthereumPurple
import com.example.ui.theme.CoinTronRed
import com.example.ui.theme.CoinUsdtTeal
import java.util.Locale

@Composable
fun PortfolioScreen(
    uiState: MainUiState,
    onAssetClick: (String) -> Unit,
    onRefreshPrices: () -> Unit,
    onNavigateMarket: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalUsd = uiState.totalBalanceUsd
    val totalInr = uiState.totalBalanceInr

    val slices = remember(uiState.assets, totalUsd) {
        if (totalUsd == null || totalUsd <= 0.0) emptyList()
        else {
            val grouped = uiState.assets.groupBy { it.symbol }
            val order = listOf(
                "BTC" to CoinBitcoinOrange,
                "ETH" to CoinEthereumPurple,
                "BNB" to CoinBnbYellow,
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
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Portfolio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DemoTestnetBadge(label = "DEMO BALANCES")
                        MarketStatusChip(status = uiState.marketStatus, onRetry = onRefreshPrices)
                    }
                }
            }

            // Donut Chart & Summary Card matching reference UI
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
                                    totalUsd != null -> CurrencyFormatter.formatUsd(totalUsd)
                                    else -> "Price N/A"
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    !uiState.isBalanceVisible -> "≈ ₹••••••"
                                    totalInr != null -> "≈ ${CurrencyFormatter.formatInr(totalInr)}"
                                    else -> "Refresh for live value"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.size(4.dp))

                            if (slices.isEmpty()) {
                                Text(
                                    text = "Allocation appears when live CoinGecko prices load.",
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

            item {
                SectionHeader(
                    title = "Your Assets (DEMO)",
                    actionLabel = "Market >",
                    onActionClick = onNavigateMarket
                )
            }

            items(uiState.assets, key = { it.id }) { asset ->
                PortfolioAssetCard(
                    asset = asset,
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
    isBalanceVisible: Boolean,
    onClick: () -> Unit
) {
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
                        val u = asset.valueUsd?.let { CurrencyFormatter.formatUsd(it) }
                        val r = asset.valueInr?.let { CurrencyFormatter.formatInr(it) }
                        if (u != null && r != null) "$u • $r" else "Price unavailable"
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
