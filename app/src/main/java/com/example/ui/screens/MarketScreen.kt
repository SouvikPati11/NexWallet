package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.data.CurrencyFormatter
import com.example.core.model.CryptoAsset
import com.example.core.model.MainUiState
import com.example.core.model.MarketFilter
import com.example.core.model.UiDataState
import com.example.ui.components.CoinBadgeIcon
import com.example.ui.components.DemoTestnetBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NexCard
import com.example.ui.components.SparklineChart
import com.example.ui.theme.NexError
import com.example.ui.theme.NexSuccess

@Composable
fun MarketScreen(
    uiState: MainUiState,
    onSearchChange: (String) -> Unit,
    onFilterSelect: (MarketFilter) -> Unit,
    onCoinClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Market",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    if (uiState.isDemoData) {
                        DemoTestnetBadge(label = "Sample Prices")
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = uiState.marketSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search coins (BTC, ETH, BNB, TRX, USDT)...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (uiState.marketSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search query",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("market_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }

            // Filter tabs (All, Top Gainers, Top Losers)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    MarketFilter.entries.forEach { filter ->
                        val selected = uiState.selectedMarketFilter == filter
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onFilterSelect(filter) }
                                .padding(vertical = 6.dp, horizontal = 2.dp)
                                .testTag("market_filter_${filter.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(if (selected) 36.dp else 0.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }

            when (uiState.assetsState) {
                is UiDataState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                is UiDataState.Error -> {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Search,
                            title = "Market unavailable",
                            subtitle = "Unable to load market data right now."
                        )
                    }
                }

                is UiDataState.Success -> {
                    val coins = uiState.filteredMarketCoins
                    if (coins.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Search,
                                title = "No matching coins",
                                subtitle = "Try searching for BTC, ETH, BNB, TRX, or USDT.",
                                actionLabel = "Clear Search",
                                onAction = { onSearchChange("") }
                            )
                        }
                    } else {
                        items(coins, key = { it.id }) { coin ->
                            MarketCoinRow(
                                coin = coin,
                                onClick = { onCoinClick(coin.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketCoinRow(
    coin: CryptoAsset,
    onClick: () -> Unit
) {
    val isPositive = coin.change24hPercent >= 0
    val changeColor = if (isPositive) NexSuccess else NexError
    val displayName = if (coin.symbol == "USDT") "Tether" else coin.name

    NexCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("market_coin_${coin.symbol.lowercase()}"),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoinBadgeIcon(symbol = coin.symbol, size = 44.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1.1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = coin.symbol,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = CurrencyFormatter.formatSmartUsd(coin.priceUsd),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = CurrencyFormatter.formatSmartInr(coin.priceInr),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${if (isPositive) "▲" else "▼"} ${CurrencyFormatter.formatPercent(coin.change24hPercent)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = changeColor,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            SparklineChart(
                data = coin.sparkline7d,
                isPositive = isPositive,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .width(64.dp)
                    .height(32.dp)
            )
        }
    }
}
