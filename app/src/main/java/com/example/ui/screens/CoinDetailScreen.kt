package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.data.CurrencyFormatter
import com.example.core.model.AssetBalanceStatus
import com.example.core.model.ChartState
import com.example.core.model.ChartTimeframe
import com.example.core.model.CryptoAsset
import com.example.core.model.FiatCurrency
import com.example.core.model.PricePoint
import com.example.ui.components.CoinBadgeIcon
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.InteractiveHistoricalChart
import com.example.ui.components.NetworkModeBadge
import com.example.ui.components.NetworkStandardChip
import com.example.ui.components.NexCard
import com.example.ui.components.NexTopBar
import com.example.ui.theme.NexError
import com.example.ui.theme.NexSuccess
import com.example.ui.theme.NexTheme
import com.example.ui.theme.NexWarning

@Composable
fun CoinDetailScreen(
    asset: CryptoAsset?,
    selectedTimeframe: ChartTimeframe,
    selectedCurrency: FiatCurrency,
    fxRates: Map<String, Double>,
    chartState: ChartState,
    onLoadChart: (String, Boolean) -> Unit,
    onSelectTimeframe: (ChartTimeframe) -> Unit,
    onSelectCurrency: (FiatCurrency) -> Unit,
    onSend: (String) -> Unit,
    onReceive: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    LaunchedEffect(asset?.coinGeckoId) {
        asset?.coinGeckoId?.let { onLoadChart(it, false) }
    }

    if (asset == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Text("Asset not found.")
        }
        return
    }

    var scrubbedPoint by remember(selectedTimeframe, selectedCurrency) { mutableStateOf<PricePoint?>(null) }

    val secondaryCurrency = if (selectedCurrency == FiatCurrency.USD) FiatCurrency.INR else FiatCurrency.USD
    val activePrice = scrubbedPoint?.price ?: asset.priceIn(selectedCurrency, fxRates)
    val secondaryPrice = asset.priceIn(secondaryCurrency, fxRates)
    val usdRate = fxRates[selectedCurrency.code]
    val mCapFiat = asset.marketCapUsdRaw?.let { if (selectedCurrency == FiatCurrency.USD) it else usdRate?.let { r -> it * r } }
    val volFiat = asset.volume24hUsdRaw?.let { if (selectedCurrency == FiatCurrency.USD) it else usdRate?.let { r -> it * r } }

    val isPositive = (asset.change24hPercent ?: 0.0) >= 0.0
    val changeColor = if (isPositive) NexSuccess else NexError
    val isShortRange = selectedTimeframe == ChartTimeframe.D1 || selectedTimeframe == ChartTimeframe.D7

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
        ) {
            NexTopBar(
                title = asset.name,
                onBack = onBack,
                trailing = {
                    IconButton(
                        onClick = { onLoadChart(asset.coinGeckoId, true) },
                        modifier = Modifier.testTag("detail_refresh_chart_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh chart",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CoinBadgeIcon(
                        symbol = asset.symbol,
                        size = 48.dp,
                        network = asset.network,
                        showNetworkBadge = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = asset.symbol,
                                style = MaterialTheme.typography.titleMedium,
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
                }

                // Multi-fiat selector chips (scrolls across all 10 supported currencies)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FiatCurrency.entries.forEach { curr ->
                        FilterChip(
                            selected = selectedCurrency == curr,
                            onClick = { onSelectCurrency(curr) },
                            label = { Text(curr.code) },
                            modifier = Modifier.testTag("chart_currency_${curr.code.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }

                // Price headline
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = activePrice?.let { CurrencyFormatter.formatSmartFiat(it, selectedCurrency) } ?: "Unavailable",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = scrubbedPoint?.let {
                                CurrencyFormatter.formatChartDateTime(it.timestampMs, isShortRange)
                            } ?: (secondaryPrice?.let { "≈ ${CurrencyFormatter.formatSmartFiat(it, secondaryCurrency)}" } ?: "—"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (asset.change24hPercent != null && scrubbedPoint == null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isPositive) NexSuccess.copy(alpha = 0.14f) else NexError.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "${if (isPositive) "▲" else "▼"} ${CurrencyFormatter.formatPercent(asset.change24hPercent)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = changeColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // Real Historical Chart Card
                NexCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (chartState) {
                            is ChartState.Idle,
                            is ChartState.Loading -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            is ChartState.Empty -> {
                                EmptyStatePanel(
                                    icon = Icons.AutoMirrored.Rounded.ShowChart,
                                    title = "No chart data",
                                    subtitle = chartState.message,
                                    actionLabel = "Retry",
                                    onAction = { onLoadChart(asset.coinGeckoId, true) }
                                )
                            }
                            is ChartState.Error -> {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.CloudOff,
                                    title = "Chart unavailable",
                                    subtitle = chartState.message,
                                    actionLabel = "Retry",
                                    onAction = { onLoadChart(asset.coinGeckoId, true) }
                                )
                            }
                            is ChartState.Loaded -> {
                                if (chartState.isStale || chartState.sourceNote != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (chartState.isStale) NexTheme.colors.warningContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                    ) {
                                        Text(
                                            text = buildString {
                                                if (chartState.isStale) append("Cached • ${CurrencyFormatter.formatTime(chartState.updatedAtMs)}")
                                                chartState.sourceNote?.let {
                                                    if (isNotEmpty()) append(" • ")
                                                    append(it)
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (chartState.isStale) NexWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                InteractiveHistoricalChart(
                                    points = chartState.points,
                                    currency = selectedCurrency,
                                    isShortRange = isShortRange,
                                    modifier = Modifier.fillMaxWidth(),
                                    onPointSelected = { scrubbedPoint = it }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChartTimeframe.entries.forEach { tf ->
                                val selected = selectedTimeframe == tf
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectTimeframe(tf) },
                                    label = { Text(tf.label) },
                                    modifier = Modifier.testTag("chart_timeframe_${tf.label.lowercase()}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }
                    }
                }

                // Send / Receive CTA row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GradientPrimaryButton(
                        text = "Send ${asset.symbol}",
                        onClick = { onSend(asset.id) },
                        modifier = Modifier.weight(1f),
                        height = 50.dp,
                        testTag = "detail_send_button"
                    )
                    OutlinedButton(
                        onClick = { onReceive(asset.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("detail_receive_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Text(
                            text = "Receive",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Real On-Chain Balance Card
                NexCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    val balDisplay = when {
                        asset.balance != null -> "${CurrencyFormatter.formatCrypto(asset.balance, 6)} ${asset.symbol}"
                        asset.balanceStatus == AssetBalanceStatus.SYNCING -> "Syncing…"
                        asset.balanceStatus == AssetBalanceStatus.ERROR -> "Balance unavailable"
                        asset.balanceStatus == AssetBalanceStatus.NO_ADDRESS -> "No wallet address"
                        else -> "—"
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Your On-Chain Balance",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            NetworkModeBadge(
                                label = "Mainnet",
                                tint = NexSuccess,
                                containerColor = NexTheme.colors.successContainer
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = balDisplay,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = asset.valueIn(selectedCurrency, fxRates)?.let {
                                        CurrencyFormatter.formatFiat(it, selectedCurrency)
                                    } ?: "—",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = asset.valueIn(secondaryCurrency, fxRates)?.let {
                                        CurrencyFormatter.formatFiat(it, secondaryCurrency)
                                    } ?: "—",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (asset.receiveAddress.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    openSafeHttpsUrl(context, "${asset.network.addressExplorerBase}${asset.receiveAddress}")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("detail_open_explorer_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("View Address on ${asset.network.explorerName}")
                            }
                        }
                    }
                }

                // Market Overview Stats
                NexCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Market Overview (${selectedCurrency.code})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        StatRow("Market Cap", CurrencyFormatter.formatCompactFiat(mCapFiat, selectedCurrency))
                        StatRow("24h Volume", CurrencyFormatter.formatCompactFiat(volFiat, selectedCurrency))
                        StatRow("Circulating Supply", CurrencyFormatter.formatCompactSupply(asset.circulatingSupplyRaw, asset.symbol))
                        StatRow("Derivation Path", asset.network.derivationPath)
                    }
                }

                Text(
                    text = "About ${asset.name}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = asset.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold
        )
    }
}
