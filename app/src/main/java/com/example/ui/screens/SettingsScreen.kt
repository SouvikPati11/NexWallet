package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.data.CurrencyFormatter
import com.example.core.model.BlockchainNetwork
import com.example.core.model.ExchangeRateStatus
import com.example.core.model.FiatCurrency
import com.example.core.model.MainUiState
import com.example.core.security.BiometricAvailability
import com.example.ui.components.NexCard
import com.example.ui.components.NexWalletBrandLockup
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NexError
import com.example.ui.theme.NexSuccess
import com.example.ui.theme.NexTheme
import com.example.ui.theme.NexWarning
import com.example.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectFiatCurrency: (FiatCurrency) -> Unit,
    onRefreshFxRates: () -> Unit,
    onRequestToggleBiometric: (Boolean) -> Unit,
    onOpenWalletSetup: () -> Unit,
    onResetWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showFiatSheet by remember { mutableStateOf(false) }
    var showAddressesSheet by remember { mutableStateOf(false) }
    var showNetworkSheet by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var showAboutSheet by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val bioStatusText = when (val bio = uiState.biometricAvailability) {
        is BiometricAvailability.Available ->
            if (uiState.biometricLockEnabled) "Enabled • Locks when app enters background"
            else "Available • Tap to protect with biometrics/PIN"
        is BiometricAvailability.Unavailable -> bio.reason
    }

    val fxSummary = when (val fx = uiState.exchangeRateStatus) {
        is ExchangeRateStatus.Live -> "Live FX • Updated ${CurrencyFormatter.formatTime(fx.updatedAtMs)}"
        is ExchangeRateStatus.Cached -> "Cached FX • ${CurrencyFormatter.formatTime(fx.updatedAtMs)}"
        is ExchangeRateStatus.Loading -> "Loading FX rates…"
        is ExchangeRateStatus.Error -> "FX unavailable (${fx.message})"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )

            // Appearance & Display Currency
            SectionLabel("Appearance & Currency")
            NexCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SettingsIconBadge(
                            icon = Icons.Rounded.Palette,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "App Theme",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Light theme is the default. Saved across restarts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeOptionPill(
                            label = "Light",
                            icon = Icons.Rounded.LightMode,
                            selected = uiState.themeMode == ThemeMode.LIGHT,
                            onClick = { onSelectTheme(ThemeMode.LIGHT) },
                            modifier = Modifier.weight(1f),
                            testTag = "theme_option_light"
                        )
                        ThemeOptionPill(
                            label = "Dark",
                            icon = Icons.Rounded.DarkMode,
                            selected = uiState.themeMode == ThemeMode.DARK,
                            onClick = { onSelectTheme(ThemeMode.DARK) },
                            modifier = Modifier.weight(1f),
                            testTag = "theme_option_dark"
                        )
                        ThemeOptionPill(
                            label = "System",
                            icon = Icons.Rounded.SettingsBrightness,
                            selected = uiState.themeMode == ThemeMode.SYSTEM,
                            onClick = { onSelectTheme(ThemeMode.SYSTEM) },
                            modifier = Modifier.weight(1f),
                            testTag = "theme_option_system"
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsRowItem(
                        icon = Icons.Rounded.AttachMoney,
                        iconTint = NexSuccess,
                        title = "Display Currency (${uiState.selectedFiatCurrency.code})",
                        subtitle = "${uiState.selectedFiatCurrency.displayName} • $fxSummary",
                        onClick = { showFiatSheet = true },
                        testTag = "settings_fiat_currency_item"
                    )
                }
            }

            // Security Settings
            SectionLabel("Security")
            NexCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBadge(
                            icon = Icons.Rounded.Fingerprint,
                            tint = if (uiState.biometricAvailability is BiometricAvailability.Available) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Biometric App Lock",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = bioStatusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (uiState.biometricAvailability is BiometricAvailability.Unavailable) {
                                    NexWarning
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Switch(
                            checked = uiState.biometricLockEnabled,
                            onCheckedChange = onRequestToggleBiometric,
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.testTag("settings_biometric_switch")
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    SettingsRowItem(
                        icon = Icons.Rounded.Shield,
                        iconTint = NexSuccess,
                        title = "Local Vault Encryption",
                        subtitle = if (uiState.isVaultEncrypted) {
                            "Encrypted with Android Keystore AES-256-GCM"
                        } else {
                            "Android Keystore AES-256-GCM ready"
                        },
                        onClick = { showBackupSheet = true }
                    )
                }
            }

            // Wallet Management & Backup
            SectionLabel("Wallet Management")
            NexCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                Column {
                    SettingsRowItem(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        title = uiState.walletLabel,
                        subtitle = if (uiState.walletInitialized) "Manage or import another wallet" else "Create or import a BIP-39 wallet",
                        onClick = onOpenWalletSetup,
                        testTag = "settings_wallet_setup_item"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    SettingsRowItem(
                        icon = Icons.Rounded.Key,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Derived Public Addresses",
                        subtitle = "View BTC, ETH, BSC, TRON & Solana addresses",
                        onClick = { showAddressesSheet = true },
                        testTag = "settings_addresses_item"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    SettingsRowItem(
                        icon = Icons.Rounded.Lock,
                        iconTint = NexError,
                        title = "Reset Local Wallet",
                        subtitle = "Clear stored keys and return to wallet setup",
                        onClick = { showResetConfirm = true },
                        testTag = "settings_reset_item"
                    )
                }
            }

            // Network Preferences
            SectionLabel("Networks & About")
            NexCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                Column {
                    SettingsRowItem(
                        icon = Icons.Rounded.Hub,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Network Preferences",
                        subtitle = "BTC, ETH, BSC, TRON, SOL (Read-Only Active)",
                        onClick = { showNetworkSheet = true },
                        testTag = "settings_network_item"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    SettingsRowItem(
                        icon = Icons.Rounded.Info,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        title = "About NexWallet",
                        subtitle = "v2.0 • Your Crypto. Your Control.",
                        onClick = { showAboutSheet = true },
                        testTag = "settings_about_item"
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showFiatSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFiatSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Select Display Currency",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = fxSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onRefreshFxRates) {
                        Text("Refresh FX")
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                FiatCurrency.entries.forEach { curr ->
                    val selected = curr == uiState.selectedFiatCurrency
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = if (selected) BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectFiatCurrency(curr)
                                showFiatSheet = false
                            }
                            .testTag("fiat_option_${curr.code.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = curr.symbol.trim(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Column {
                                    Text(
                                        text = "${curr.code} — ${curr.displayName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    val rate = uiState.fxRates[curr.code]
                                    Text(
                                        text = if (curr == FiatCurrency.USD) "Default base currency"
                                        else rate?.let { "1 USD ≈ ${CurrencyFormatter.formatCrypto(it, 4)} ${curr.code}" } ?: "FX rate pending",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showAddressesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddressesSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Derived Public Addresses",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Derived strictly on-device from your encrypted BIP-39 seed. Public addresses are safe to share for receiving funds.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BlockchainNetwork.entries.forEach { net ->
                    val addr = uiState.walletAddresses[net].orEmpty()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${net.displayName} (${net.derivationPath})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (addr.isNotBlank()) addr else "Not initialized",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (addr.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("${net.shortName} Address", addr))
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy ${net.shortName} address")
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showNetworkSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNetworkSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Supported Blockchains",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Read-only mainnet balances, fee estimates, and incoming history are active on all 5 networks. Outbound mainnet broadcasting remains locked until signing & security verification completes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BlockchainNetwork.entries.forEach { net ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = net.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${net.derivationPath} • ${net.explorerName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = NexTheme.colors.successContainer
                            ) {
                                Text(
                                    text = "Read-Only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexSuccess,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showBackupSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBackupSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Backup & Security Architecture",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "• Private keys & BIP-39 recovery phrases are NEVER sent to any server.\n• Secrets are NEVER logged or included in cloud backups (allowBackup=false).\n• Local vault uses AES-256-GCM wrapped by Android Keystore.\n• BTC/ETH/BSC/TRON use BIP-32 secp256k1; Solana uses SLIP-0010 Ed25519 (m/44'/501'/0'/0').\n• Biometric lock uses real AndroidX BiometricPrompt + OS device credential fallback.\n• Zero NexWallet service fee is charged on crypto sends.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showAboutSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAboutSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NexWalletBrandLockup(
                    logoSize = 84.dp,
                    fontSize = 30.sp,
                    lightOnDark = NexTheme.colors.isDark,
                    showTagline = true
                )
                Text(
                    text = "Version 2.0 • Native Android (Jetpack Compose, Material 3, MVVM)\nSupports BTC, ETH, BNB, TRX, SOL & USDT (ERC20 / BEP20 / TRC20 / SPL).\nLive market data: CoinGecko v3 & Binance public klines.\nLive FX rates: ExchangeRate-API (open.er-api.com).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Local Wallet?") },
            text = {
                Text("This permanently clears the encrypted local vault and derived addresses from this device and returns you to Wallet Setup. Make sure you have backed up your 12/24-word recovery phrase before resetting.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetWallet()
                    }
                ) {
                    Text("Reset", color = NexError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun SettingsIconBadge(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconBadge(icon, iconTint)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ThemeOptionPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "$label theme",
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
