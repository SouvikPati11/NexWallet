package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.data.CurrencyFormatter
import com.example.core.model.BlockchainNetwork
import com.example.core.model.IncomingTransaction
import com.example.core.model.MainUiState
import com.example.core.model.TransactionStatus
import com.example.ui.components.CoinBadgeIcon
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NetworkStandardChip
import com.example.ui.components.NexCard
import com.example.ui.components.NexTopBar
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NexError
import com.example.ui.theme.NexSuccess
import com.example.ui.theme.NexWarning

/**
 * Complete real Receive Transaction History screen.
 * Displays ONLY actual incoming transactions retrieved from BTC, ETH, BSC, TRON, and Solana public providers.
 * Never generates sample or fabricated entries.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiveHistoryScreen(
    uiState: MainUiState,
    onSelectNetworkFilter: (BlockchainNetwork?) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var selectedTx by remember { mutableStateOf<IncomingTransaction?>(null) }
    var copiedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (uiState.receiveHistory.isEmpty() && !uiState.isLoadingReceiveHistory) {
            onRefresh()
        }
    }

    val items = uiState.filteredReceiveHistory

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
                .widthIn(max = 640.dp)
        ) {
            NexTopBar(
                title = "Receive History",
                onBack = onBack,
                trailing = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("receive_history_refresh_button")
                    ) {
                        if (uiState.isLoadingReceiveHistory) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh incoming transactions",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            )

            // Network filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.receiveHistoryFilter == null,
                    onClick = { onSelectNetworkFilter(null) },
                    label = { Text("All") },
                    modifier = Modifier.testTag("history_filter_all"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
                BlockchainNetwork.entries.forEach { net ->
                    FilterChip(
                        selected = uiState.receiveHistoryFilter == net,
                        onClick = { onSelectNetworkFilter(net) },
                        label = { Text(net.shortName) },
                        modifier = Modifier.testTag("history_filter_${net.id}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            if (uiState.receiveHistoryLastSyncMs > 0L) {
                Text(
                    text = "Last checked: ${CurrencyFormatter.formatTime(uiState.receiveHistoryLastSyncMs)} • Mainnet read-only",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                )
            }

            if (uiState.receiveHistoryError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .testTag("receive_history_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = NexError,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = uiState.receiveHistoryError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            when {
                uiState.isLoadingReceiveHistory && items.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Scanning BTC, ETH, BSC, TRON & Solana…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                items.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Inbox,
                            title = "No incoming transactions",
                            subtitle = if (uiState.walletAddresses.isEmpty()) {
                                "Create or import a wallet to monitor incoming blockchain transfers."
                            } else {
                                "No incoming transactions were found for your active wallet addresses yet. Only verified on-chain records appear here."
                            },
                            actionLabel = "Refresh",
                            onAction = onRefresh
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(items, key = { it.uniqueKey }) { tx ->
                            IncomingTxRow(tx = tx, onClick = { selectedTx = tx })
                        }
                        if (uiState.hasMoreReceiveHistory) {
                            item {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    enabled = !uiState.isLoadingMoreReceiveHistory,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("history_load_more_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    if (uiState.isLoadingMoreReceiveHistory) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Load More Transactions")
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    selectedTx?.let { tx ->
        ModalBottomSheet(
            onDismissRequest = {
                selectedTx = null
                copiedNotice = false
            },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CoinBadgeIcon(symbol = tx.symbol, size = 40.dp, network = tx.network, showNetworkBadge = true)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Received ${tx.symbol}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tx.network.displayName + (tx.tokenStandard?.let { " • $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TxStatusChip(tx.status)
                }

                Text(
                    text = "+${CurrencyFormatter.formatCrypto(tx.amount, 8)} ${tx.symbol}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = NexSuccess,
                    fontWeight = FontWeight.Bold
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                DetailInfoLine("Date & Time", CurrencyFormatter.formatDateTime(tx.timestampMs))
                DetailInfoLine("From", tx.fromAddress?.let { CurrencyFormatter.shortenAddress(it, 10, 8) } ?: "Unavailable")
                DetailInfoLine("To", CurrencyFormatter.shortenAddress(tx.toAddress, 10, 8))
                DetailInfoLine("Confirmations", tx.confirmations?.toString() ?: "Reported by explorer")
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Transaction Hash", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = tx.txHash,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("Transaction Hash", tx.txHash))
                            copiedNotice = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("tx_detail_copy_hash_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(if (copiedNotice) "Copied" else "Copy Hash")
                    }
                    GradientPrimaryButton(
                        text = tx.network.explorerName,
                        onClick = { openSafeHttpsUrl(context, tx.explorerUrl) },
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        testTag = "tx_detail_open_explorer_button"
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun IncomingTxRow(
    tx: IncomingTransaction,
    onClick: () -> Unit
) {
    NexCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("incoming_tx_${tx.txHash.take(10)}"),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NexSuccess.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = "Incoming transfer",
                    tint = NexSuccess,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Received ${tx.symbol}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.SemiBold
                    )
                    NetworkStandardChip(label = tx.tokenStandard ?: tx.network.shortName)
                }
                Text(
                    text = "${CurrencyFormatter.formatDateTime(tx.timestampMs)} • ${tx.fromAddress?.let { CurrencyFormatter.shortenAddress(it, 6, 4) } ?: tx.network.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "+${CurrencyFormatter.formatCrypto(tx.amount, 6)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = NexSuccess,
                    fontWeight = FontWeight.Bold
                )
                TxStatusChip(tx.status)
            }
        }
    }
}

@Composable
private fun TxStatusChip(status: TransactionStatus) {
    val color = when (status) {
        TransactionStatus.CONFIRMED -> NexSuccess
        TransactionStatus.PENDING -> NexWarning
        TransactionStatus.FAILED -> NexError
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun DetailInfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Medium)
    }
}

internal fun openSafeHttpsUrl(context: Context, url: String) {
    val uri = Uri.parse(url)
    if (uri.scheme.equals("https", ignoreCase = true)) {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
