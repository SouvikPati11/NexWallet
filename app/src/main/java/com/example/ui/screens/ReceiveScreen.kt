package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.model.CryptoAsset
import com.example.ui.components.CoinBadgeIcon
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NetworkModeBadge
import com.example.ui.components.NetworkStandardChip
import com.example.ui.components.NexCard
import com.example.ui.components.NexTopBar
import com.example.ui.components.QrCodeCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NexSuccess
import com.example.ui.theme.NexTheme
import com.example.ui.theme.NexWarning
import kotlinx.coroutines.delay

@Composable
fun ReceiveScreen(
    assets: List<CryptoAsset>,
    selectedAssetId: String,
    onSelectAsset: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenWalletSetup: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }

    val selectedAsset = remember(assets, selectedAssetId) {
        assets.firstOrNull { it.id == selectedAssetId } ?: assets.firstOrNull()
    }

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
                .widthIn(max = 520.dp)
        ) {
            NexTopBar(
                title = "Receive Crypto",
                onBack = onBack,
                trailing = {
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("receive_history_nav_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "View receive history",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            )

            if (selectedAsset == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No assets available.")
                }
                return@Column
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Network / Asset selector pills (includes BTC, ETH, BNB, TRX, SOL & all USDT standards)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    assets.forEach { asset ->
                        val isSelected = asset.id == selectedAsset.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                onSelectAsset(asset.id)
                                copied = false
                            },
                            label = {
                                Text(
                                    text = asset.displaySymbol,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("receive_chip_${asset.id}")
                        )
                    }
                }

                NetworkModeBadge(
                    label = "${selectedAsset.network.displayName} Mainnet",
                    tint = NexSuccess,
                    containerColor = NexTheme.colors.successContainer
                )

                if (selectedAsset.receiveAddress.isBlank()) {
                    NexCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = "No wallet address yet",
                            subtitle = "Create a new wallet or import an existing BIP-39 recovery phrase to derive your ${selectedAsset.network.displayName} address on-device.",
                            actionLabel = "Set Up Wallet",
                            onAction = onOpenWalletSetup
                        )
                    }
                } else {
                    // QR Code Card
                    NexCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(22.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CoinBadgeIcon(
                                    symbol = selectedAsset.symbol,
                                    size = 34.dp,
                                    network = selectedAsset.network,
                                    showNetworkBadge = true
                                )
                                Text(
                                    text = selectedAsset.fullNameWithStandard,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold
                                )
                                if (selectedAsset.tokenStandardLabel != null) {
                                    NetworkStandardChip(label = selectedAsset.tokenStandardLabel)
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                QrCodeCard(
                                    data = selectedAsset.receiveAddress,
                                    size = 216.dp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            Text(
                                text = "${selectedAsset.network.displayName} Address • ${selectedAsset.network.derivationPath}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = selectedAsset.receiveAddress,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("receive_address_text")
                                )
                            }
                        }
                    }

                    // Copy & Share Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GradientPrimaryButton(
                            text = if (copied) "Copied!" else "Copy Address",
                            onClick = {
                                clipboard.setText(AnnotatedString(selectedAsset.receiveAddress))
                                copied = true
                            },
                            modifier = Modifier.weight(1f),
                            height = 50.dp,
                            testTag = "receive_copy_button"
                        )
                        OutlinedButton(
                            onClick = {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "My NexWallet ${selectedAsset.fullNameWithStandard} (${selectedAsset.network.displayName}) address:\n${selectedAsset.receiveAddress}"
                                    )
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share wallet address"))
                            },
                            modifier = Modifier
                                .weight(0.75f)
                                .height(50.dp)
                                .testTag("receive_share_button"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.Share,
                                contentDescription = "Share wallet address",
                                tint = if (copied) NexSuccess else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Share",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Receive History & Explorer Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenHistory,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("receive_view_history_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Receive History")
                        }
                        OutlinedButton(
                            onClick = {
                                openSafeHttpsUrl(
                                    context,
                                    "${selectedAsset.network.addressExplorerBase}${selectedAsset.receiveAddress}"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("receive_explorer_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(selectedAsset.network.explorerName)
                        }
                    }
                }

                // Clear Network Warning
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NexTheme.colors.warningContainer,
                    border = BorderStroke(1.dp, NexWarning.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = NexWarning,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Send only ${selectedAsset.displaySymbol} on the ${selectedAsset.network.displayName} network to this address. Sending any other asset or network may result in permanent loss.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
