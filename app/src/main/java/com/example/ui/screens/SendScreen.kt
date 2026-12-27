package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.blockchain.NetworkFeeEstimate
import com.example.core.data.CurrencyFormatter
import com.example.core.model.AssetBalanceStatus
import com.example.core.model.CryptoAsset
import com.example.core.model.FiatCurrency
import com.example.core.model.TransactionDraft
import com.example.core.security.AddressValidator
import com.example.ui.components.CoinBadgeIcon
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NetworkModeBadge
import com.example.ui.components.NetworkStandardChip
import com.example.ui.components.NexCard
import com.example.ui.components.NexTopBar
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NexError
import com.example.ui.theme.NexSuccess
import com.example.ui.theme.NexTheme
import com.example.ui.theme.NexWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SendScreen(
    assets: List<CryptoAsset>,
    selectedAssetId: String,
    selectedCurrency: FiatCurrency,
    fxRates: Map<String, Double>,
    estimateFee: (CryptoAsset) -> NetworkFeeEstimate,
    onSelectAsset: (String) -> Unit,
    onValidateDraft: (CryptoAsset, String, String) -> Result<TransactionDraft>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val selectedAsset = remember(assets, selectedAssetId) {
        assets.firstOrNull { it.id == selectedAssetId } ?: assets.firstOrNull()
    }

    var recipientAddress by remember(selectedAssetId) { mutableStateOf("") }
    var amountText by remember(selectedAssetId) { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showAssetPicker by remember { mutableStateOf(false) }
    var reviewDraft by remember { mutableStateOf<TransactionDraft?>(null) }
    var showScannerNotice by remember { mutableStateOf(false) }

    val parsedAmount = amountText.trim().toDoubleOrNull() ?: 0.0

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
                title = "Send Crypto",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = { showScannerNotice = true }) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = "Scan QR code",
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

            val feeEstimate = remember(selectedAsset, assets, selectedCurrency, fxRates) { estimateFee(selectedAsset) }
            val assetPriceFiat = selectedAsset.priceIn(selectedCurrency, fxRates)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                NetworkModeBadge(
                    label = "${selectedAsset.network.displayName} • Broadcasting Locked",
                    tint = NexWarning,
                    containerColor = NexTheme.colors.warningContainer
                )

                // Asset selector card
                NexCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("send_asset_selector"),
                    onClick = { showAssetPicker = true },
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CoinBadgeIcon(
                            symbol = selectedAsset.symbol,
                            size = 40.dp,
                            network = selectedAsset.network,
                            showNetworkBadge = true
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${selectedAsset.name} (${selectedAsset.symbol})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold
                                )
                                if (selectedAsset.tokenStandardLabel != null) {
                                    NetworkStandardChip(label = selectedAsset.tokenStandardLabel)
                                }
                            }
                            Text(
                                text = "Network: ${selectedAsset.network.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Choose cryptocurrency",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Recipient address with inline scan icon
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Recipient Address",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedTextField(
                        value = recipientAddress,
                        onValueChange = {
                            recipientAddress = it
                            validationError = null
                        },
                        placeholder = { Text(AddressValidator.formatHint(selectedAsset.network)) },
                        trailingIcon = {
                            IconButton(onClick = { showScannerNotice = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = "Scan recipient QR code",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("send_address_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )
                }

                // Amount input + MAX + symbol
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val availText = when {
                        selectedAsset.balance != null ->
                            "Avail: ${CurrencyFormatter.formatCrypto(selectedAsset.balance, 6)} ${selectedAsset.symbol}"
                        selectedAsset.balanceStatus == AssetBalanceStatus.SYNCING -> "Syncing balance…"
                        selectedAsset.balanceStatus == AssetBalanceStatus.ERROR -> "Balance unavailable"
                        else -> "No synced balance"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Amount",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = availText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { input ->
                            if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                                amountText = input
                                validationError = null
                            }
                        },
                        placeholder = { Text("0.00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                        trailingIcon = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(end = 8.dp)
                            ) {
                                val canMax = (selectedAsset.balance ?: 0.0) > 0.0
                                if (canMax) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                val bal = selectedAsset.balance ?: 0.0
                                                val fee = feeEstimate.feeAmount ?: 0.0
                                                val maxSend = if (selectedAsset.networkFeeSymbol == selectedAsset.symbol) {
                                                    (bal - fee).coerceAtLeast(0.0)
                                                } else bal
                                                amountText = CurrencyFormatter.formatCrypto(maxSend, 6).replace(",", "")
                                                validationError = null
                                            }
                                    ) {
                                        Text(
                                            text = "MAX",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = selectedAsset.symbol,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("send_amount_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )
                    val amtFiat = assetPriceFiat?.let { CurrencyFormatter.formatFiat(parsedAmount * it, selectedCurrency) }
                    Text(
                        text = amtFiat?.let { "≈ $it (${selectedCurrency.code})" } ?: "Fiat equivalent unavailable",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Fee Breakdown Card — ZERO NexWallet Service Fee explicitly separated
                NexCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    val isNativeFee = selectedAsset.networkFeeSymbol == selectedAsset.symbol
                    val feeAmt = feeEstimate.feeAmount
                    val feeFiat = feeEstimate.feeFiat
                    val totalFiat = if (assetPriceFiat != null && feeFiat != null) {
                        parsedAmount * assetPriceFiat + feeFiat
                    } else null

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Network Fee",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = "Blockchain miner or validator fee",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = feeEstimate.feeBasisLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = feeAmt?.let {
                                        "${CurrencyFormatter.formatCrypto(it, 6)} ${feeEstimate.feeSymbol}"
                                    } ?: "Pending",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = feeFiat?.let {
                                        "≈ ${CurrencyFormatter.formatFiat(it, selectedCurrency)}"
                                    } ?: feeEstimate.estimatedConfirmation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "NexWallet Service Fee",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = NexTheme.colors.successContainer
                            ) {
                                Text(
                                    text = "${selectedCurrency.symbol.trim()}0 • FREE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexSuccess,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Estimated Total",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                val displayCrypto = when {
                                    isNativeFee && feeAmt != null ->
                                        "${CurrencyFormatter.formatCrypto(parsedAmount + feeAmt, 6)} ${selectedAsset.symbol}"
                                    isNativeFee ->
                                        "${CurrencyFormatter.formatCrypto(parsedAmount, 6)} ${selectedAsset.symbol} + fee"
                                    else ->
                                        "${CurrencyFormatter.formatCrypto(parsedAmount, 6)} ${selectedAsset.symbol} + ${feeEstimate.feeSymbol} fee"
                                }
                                Text(
                                    text = displayCrypto,
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = totalFiat?.let {
                                        "≈ ${CurrencyFormatter.formatFiat(it, selectedCurrency)}"
                                    } ?: "Network fee paid in ${feeEstimate.feeSymbol}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (validationError != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = NexError,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = validationError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = NexSuccess,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Zero NexWallet service fee. Only the blockchain network fee applies.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                GradientPrimaryButton(
                    text = "Review Transfer",
                    onClick = {
                        val result = onValidateDraft(selectedAsset, recipientAddress, amountText)
                        result.onSuccess { draft ->
                            reviewDraft = draft
                        }.onFailure { err ->
                            validationError = err.message
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "send_continue_button"
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showAssetPicker) {
        ModalBottomSheet(
            onDismissRequest = { showAssetPicker = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Select Asset & Network",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                assets.forEach { asset ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (asset.id == selectedAsset?.id) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onSelectAsset(asset.id)
                                showAssetPicker = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoinBadgeIcon(
                                symbol = asset.symbol,
                                size = 36.dp,
                                network = asset.network,
                                showNetworkBadge = true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = asset.fullNameWithStandard,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = asset.network.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = asset.balance?.let {
                                    "${CurrencyFormatter.formatCrypto(it, 4)} ${asset.symbol}"
                                } ?: "—",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    reviewDraft?.let { draft ->
        ModalBottomSheet(
            onDismissRequest = { reviewDraft = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Transfer Review",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConfirmRow("Asset", draft.asset.fullNameWithStandard)
                        ConfirmRow("Network", draft.asset.network.displayName)
                        ConfirmRow("To", CurrencyFormatter.shortenAddress(draft.recipientAddress, 10, 8))
                        ConfirmRow("Amount", "${CurrencyFormatter.formatCrypto(draft.amount, 6)} ${draft.asset.symbol}")
                        ConfirmRow(
                            "Network Fee",
                            draft.networkFeeAmount?.let {
                                "${CurrencyFormatter.formatCrypto(it, 6)} ${draft.asset.networkFeeSymbol}"
                            } ?: "Pending live estimate"
                        )
                        ConfirmRow("NexWallet Fee", "${draft.currency.symbol.trim()}0 (Free)")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        ConfirmRow(
                            "Estimated Total",
                            draft.totalFiat?.let {
                                CurrencyFormatter.formatFiat(it, draft.currency)
                            } ?: "${CurrencyFormatter.formatCrypto(draft.totalSendAmount ?: draft.amount, 6)} ${draft.asset.symbol}"
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NexTheme.colors.warningContainer,
                    border = BorderStroke(1.dp, NexWarning.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = NexWarning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Live mainnet outbound broadcasting is currently locked until raw transaction construction, signing, and security integration tests are completed. No transaction has been sent or simulated.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                OutlinedButton(
                    onClick = { reviewDraft = null },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("send_review_close_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Close Review")
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showScannerNotice) {
        ModalBottomSheet(
            onDismissRequest = { showScannerNotice = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "QR Scanner",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Camera QR scanning requires hardware camera testing. Paste any valid BTC, ETH, BSC, TRON, or Solana address directly into the recipient field.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GradientPrimaryButton(
                    text = "Got It",
                    onClick = { showScannerNotice = false },
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ConfirmRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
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
