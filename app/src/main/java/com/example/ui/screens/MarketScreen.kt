package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.data.CurrencyFormatter
import com.example.core.model.CryptoAsset
import com.example.core.model.FiatCurrency
import com.example.core.model.MainUiState
import com.example.core.model.MarketFilter
import com.example.core.model.MarketSortOption
import com.example.core.model.MarketStatus
import com.example.ui.components.CoinBadgeIcon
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
    onSortSelect: (MarketSortOption) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRefresh: () -> Unit,
    onCoinClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = uiState.selectedFiatCurrency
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
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Market",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        MarketStatusChip(
                            status = uiState.marketStatus,
                            onRetry = onRefresh,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("market_refresh_button")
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
                                contentDescription = "Refresh market prices",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = uiState.marketSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search Bitcoin, Solana, ETH…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.marketSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("market_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }

            item {
                // Filter chips: All / Watchlist / Top Gainers / Top Losers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MarketFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = uiState.selectedMarketFilter == filter,
                            onClick = { onFilterSelect(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("market_filter_${filter.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            item {
                // Sort row: Market Cap / Price / 24h %
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Sort:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MarketSortOption.entries.forEach { opt ->
                        FilterChip(
                            selected = uiState.selectedMarketSort == opt,
                            onClick = { onSortSelect(opt) },
                            label = { Text(opt.label) },
                            modifier = Modifier.testTag("market_sort_${opt.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary
                            )
                        )
                    }
                }
            }

            val coins = uiState.filteredMarketCoins
            when {
                uiState.marketStatus is MarketStatus.Loading && !uiState.hasLiveOrCachedPrices -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                uiState.marketStatus is MarketStatus.Error && !uiState.hasLiveOrCachedPrices -> {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.CloudOff,
                            title = "Market data unavailable",
                            subtitle = uiState.marketStatus.message,
                            actionLabel = "Retry",
                            onAction = onRefresh
                        )
                    }
                }
                coins.isEmpty() -> {
                    item {
                        EmptyStatePanel(
                            icon = if (uiState.selectedMarketFilter == MarketFilter.FAVORITES) Icons.Rounded.StarBorder else Icons.Rounded.Search,
                            title = if (uiState.selectedMarketFilter == MarketFilter.FAVORITES) "No watchlist coins yet" else "No matching coins",
                            subtitle = if (uiState.selectedMarketFilter == MarketFilter.FAVORITES) {
                                "Tap the star icon on any cryptocurrency to add it to your watchlist."
                            } else {
                                "Try searching for BTC, ETH, BNB, TRX, USDT, or SOL."
                            },
                            actionLabel = "Show All",
                            onAction = {
                                onSearchChange("")
                                onFilterSelect(MarketFilter.ALL)
                            }
                        )
                    }
                }
                else -> {
                    items(coins, key = { it.id }) { coin ->
                        MarketCoinCard(
                            coin = coin,
                            currency = currency,
                            fxRates = fxRates,
                            isFavorite = uiState.favoriteCoinIds.contains(coin.coinGeckoId),
                            onToggleFavorite = { onToggleFavorite(coin.coinGeckoId) },
                            onClick = { onCoinClick(coin.id) }
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Source: CoinGecko public market data • Primary display: ${currency.code} (${currency.symbol.trim()})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun MarketCoinCard(
    coin: CryptoAsset,
    currency: FiatCurrency,
    fxRates: Map<String, Double>,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    val pct = coin.change24hPercent
    val isPositive = (pct ?: 0.0) >= 0.0
    val changeColor = when {
        pct == null -> MaterialTheme.colorScheme.onSurfaceVariant
        isPositive -> NexSuccess
        else -> NexError
    }
    val primaryPrice = coin.priceIn(currency, fxRates)
    val usdRate = fxRates[currency.code]
    val mCapFiat = coin.marketCapUsdRaw?.let {
        if (currency == FiatCurrency.USD) it else usdRate?.let { r -> it * r }
    }
    val volFiat = coin.volume24hUsdRaw?.let {
        if (currency == FiatCurrency.USD) it else usdRate?.let { r -> it * r }
    }

    NexCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("market_coin_${coin.symbol.lowercase()}"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoinBadgeIcon(symbol = coin.symbol, size = 40.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = coin.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = coin.symbol,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (coin.sparkline7d.size >= 2) {
                    SparklineChart(
                        data = coin.sparkline7d,
                        isPositive = isPositive,
                        modifier = Modifier
                            .width(56.dp)
                            .height(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = primaryPrice?.let { CurrencyFormatter.formatSmartFiat(it, currency) } ?: "—",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = pct?.let { "${if (isPositive) "▲" else "▼"} ${CurrencyFormatter.formatPercent(it)}" } ?: "—",
                        style = MaterialTheme.typography.labelSmall,
                        color = changeColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("market_fav_${coin.symbol.lowercase()}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (isFavorite) "Remove from watchlist" else "Add to watchlist",
                        tint = if (isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "MCap: ${CurrencyFormatter.formatCompactFiat(mCapFiat, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "24h Vol: ${CurrencyFormatter.formatCompactFiat(volFiat, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (currency != FiatCurrency.USD && coin.priceUsd != null) {
                    Text(
                        text = CurrencyFormatter.formatSmartUsd(coin.priceUsd),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
