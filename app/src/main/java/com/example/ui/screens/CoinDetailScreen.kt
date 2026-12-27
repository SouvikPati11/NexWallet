package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.data.CurrencyFormatter
import com.example.core.model.ChartTimeframe
import com.example.core.model.CryptoAsset
import com.example.ui.components.CoinBadgeIcon
import com.example.ui.components.DemoTestnetBadge
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.InteractivePriceChart
import com.example.ui.components.NetworkStandardChip
import com.example.ui.components.NexCard
import com.example.ui.components.NexTopBar
import com.example.ui.theme.NexError
import com.example.ui.theme.NexSuccess

@Composable
fun CoinDetailScreen(
    asset: CryptoAsset?,
    selectedTimeframe: ChartTimeframe,
    onSelectTimeframe: (ChartTimeframe) -> Unit,
    onSend: (String) -> Unit,
    onReceive: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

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

    val chartPoints = remember(asset.id, selectedTimeframe) {
        val base = asset.sparkline7d
        when (selectedTimeframe) {
            ChartTimeframe.H24 -> base.mapIndexed { i, v -> v * (0.992 + (i % 3) * 0.004) }
            ChartTimeframe.D7 -> base
            ChartTimeframe.M1 -> listOf(
                base.first() * 0.91,
                base.first() * 0.95,
                base.first() * 0.93,
                base[2] * 0.97,
                base[4] * 0.99,
                base.last() * 0.985,
                base.last()
            )
            ChartTimeframe.Y1 -> listOf(
                base.first() * 0.62,
                base.first() * 0.74,
                base.first() * 0.69,
                base[2] * 0.85,
                base[4] * 0.92,
                base.last() * 0.96,
                base.last()
            )
        }
    }

    var scrubbedIndex by remember(selectedTimeframe) { mutableStateOf<Int?>(null) }
    val displayUsd = scrubbedIndex?.let { chartPoints.getOrNull(it) } ?: asset.priceUsd
    val ratio = if (asset.priceUsd > 0) asset.priceInr / asset.priceUsd else 85.10
    val displayInr = displayUsd * ratio
    val isPositive = asset.change24hPercent >= 0
    val changeColor = if (isPositive) NexSuccess else NexError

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
            NexTopBar(title = asset.name, onBack = onBack)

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
                    DemoTestnetBadge(label = "Sample Data")
                }

                // Price headline
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = CurrencyFormatter.formatSmartUsd(displayUsd),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "≈ ${CurrencyFormatter.formatInr(displayInr)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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

                // Interactive chart card
                NexCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        InteractivePriceChart(
                            data = chartPoints,
                            isPositive = isPositive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp),
                            onPointSelected = { scrubbedIndex = it }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ChartTimeframe.entries.forEach { tf ->
                                val selected = selectedTimeframe == tf
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectTimeframe(tf) },
                                    label = { Text(tf.label) },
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

                // Your Balance Card
                NexCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Your Balance",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${CurrencyFormatter.formatCrypto(asset.balance, 6)} ${asset.symbol}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = CurrencyFormatter.formatUsd(asset.valueUsd),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = CurrencyFormatter.formatInr(asset.valueInr),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Market Stats Grid
                NexCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Market Overview",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        StatRow("Market Cap", asset.marketCapUsd)
                        StatRow("24h Volume", asset.volume24hUsd)
                        StatRow("Circulating Supply", asset.circulatingSupply)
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
