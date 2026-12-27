package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.blockchain.BlockchainAdapterRegistry
import com.example.core.blockchain.NetworkFeeEstimate
import com.example.core.data.DemoTestnetWalletRepository
import com.example.core.data.UserPreferencesStore
import com.example.core.data.WalletRepository
import com.example.core.model.ChartTimeframe
import com.example.core.model.CryptoAsset
import com.example.core.model.MainUiState
import com.example.core.model.MarketFilter
import com.example.core.model.NetworkEnvironment
import com.example.core.model.TransactionDraft
import com.example.core.model.UiDataState
import com.example.core.security.AddressValidator
import com.example.core.security.CryptoKeystoreManager
import com.example.core.security.SecureWalletGenerator
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NexWalletViewModel(
    private val preferencesStore: UserPreferencesStore,
    private val walletRepository: WalletRepository = DemoTestnetWalletRepository(),
    private val keystoreManager: CryptoKeystoreManager = CryptoKeystoreManager(),
    private val chainRegistry: BlockchainAdapterRegistry = BlockchainAdapterRegistry()
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState(isDemoData = walletRepository.isDemoData))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        observePreferences()
        loadMarketAndPortfolio()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            combine(
                preferencesStore.themeMode,
                preferencesStore.onboardingCompleted,
                preferencesStore.walletInitialized,
                preferencesStore.balanceVisible,
                preferencesStore.walletLabel
            ) { theme, onboarded, initialized, balanceVisible, label ->
                PreferenceSnapshot(theme, onboarded, initialized, balanceVisible, label)
            }.collect { snap ->
                _uiState.update {
                    it.copy(
                        themeMode = snap.themeMode,
                        onboardingCompleted = snap.onboardingCompleted,
                        walletInitialized = snap.walletInitialized,
                        isBalanceVisible = snap.balanceVisible,
                        walletLabel = snap.walletLabel
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(
                preferencesStore.biometricLockEnabled,
                preferencesStore.encryptedVaultPayload
            ) { biometric, vault ->
                biometric to !vault.isNullOrBlank()
            }.collect { (biometric, hasVault) ->
                _uiState.update {
                    it.copy(
                        biometricLockEnabled = biometric,
                        isVaultEncrypted = hasVault
                    )
                }
            }
        }
    }

    private data class PreferenceSnapshot(
        val themeMode: ThemeMode,
        val onboardingCompleted: Boolean,
        val walletInitialized: Boolean,
        val balanceVisible: Boolean,
        val walletLabel: String
    )

    fun loadMarketAndPortfolio() {
        viewModelScope.launch {
            _uiState.update { it.copy(assetsState = UiDataState.Loading) }
            try {
                val loaded = walletRepository.loadAssets()
                _uiState.update {
                    it.copy(assetsState = UiDataState.Success(loaded))
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        assetsState = UiDataState.Error(
                            e.message ?: "Unable to load testnet wallet assets."
                        )
                    )
                }
            }
        }
    }

    fun refreshAssets() {
        viewModelScope.launch {
            delay(250)
            loadMarketAndPortfolio()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            _uiState.update { it.copy(themeMode = mode) }
            preferencesStore.setThemeMode(mode)
        }
    }

    fun toggleBalanceVisibility() {
        val next = !_uiState.value.isBalanceVisible
        _uiState.update { it.copy(isBalanceVisible = next) }
        viewModelScope.launch { preferencesStore.setBalanceVisible(next) }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            _uiState.update { it.copy(onboardingCompleted = true) }
            preferencesStore.setOnboardingCompleted(true)
        }
    }

    fun prepareNewRecoveryPhrase() {
        val phrase = SecureWalletGenerator.generateRecoveryPhrase(wordCount = 12)
        _uiState.update { it.copy(generatedRecoveryPhrase = phrase) }
    }

    fun finalizeCreateWallet(label: String = "Main Wallet") {
        val phrase = _uiState.value.generatedRecoveryPhrase
        if (phrase.isEmpty()) return
        viewModelScope.launch {
            try {
                val serialized = phrase.joinToString(" ")
                val encrypted = if (keystoreManager.isKeystoreAvailable()) {
                    keystoreManager.encrypt(serialized)
                } else {
                    null
                }
                if (encrypted != null) {
                    preferencesStore.saveEncryptedVaultPayload(encrypted)
                }
            } catch (_: Exception) {
                // On environments lacking hardware keystore (e.g. JVM unit tests), proceed safely without logging secrets.
            }
            preferencesStore.setOnboardingCompleted(true)
            preferencesStore.setWalletInitialized(true, label.ifBlank { "Main Wallet" })
            _uiState.update {
                it.copy(
                    walletInitialized = true,
                    walletLabel = label.ifBlank { "Main Wallet" },
                    generatedRecoveryPhrase = emptyList(), // Clear plaintext phrase from memory state
                    statusMessage = "Testnet wallet initialized locally."
                )
            }
        }
    }

    fun importWallet(rawPhrase: String, label: String = "Imported Wallet"): SecureWalletGenerator.MnemonicValidationResult {
        val validation = SecureWalletGenerator.validateMnemonicPhrase(rawPhrase)
        if (!validation.isValid) return validation

        viewModelScope.launch {
            try {
                if (keystoreManager.isKeystoreAvailable()) {
                    val encrypted = keystoreManager.encrypt(validation.words.joinToString(" "))
                    preferencesStore.saveEncryptedVaultPayload(encrypted)
                }
            } catch (_: Exception) {
                // Never log mnemonic or key material.
            }
            preferencesStore.setOnboardingCompleted(true)
            preferencesStore.setWalletInitialized(true, label.ifBlank { "Imported Wallet" })
            _uiState.update {
                it.copy(
                    walletInitialized = true,
                    walletLabel = label.ifBlank { "Imported Wallet" },
                    statusMessage = "Recovery phrase format verified for testnet UI preview."
                )
            }
        }
        return validation
    }

    fun resetWalletDemo() {
        viewModelScope.launch {
            preferencesStore.saveEncryptedVaultPayload(null)
            preferencesStore.setWalletInitialized(false, "Main Wallet")
            _uiState.update {
                it.copy(
                    walletInitialized = false,
                    generatedRecoveryPhrase = emptyList(),
                    statusMessage = "Local wallet session cleared."
                )
            }
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(biometricLockEnabled = enabled) }
            preferencesStore.setBiometricLockEnabled(enabled)
        }
    }

    fun setNetworkEnvironment(env: NetworkEnvironment) {
        // Keep mainnet safely locked until audit & integration tests complete.
        if (env == NetworkEnvironment.MAINNET_LOCKED) {
            _uiState.update {
                it.copy(statusMessage = "Mainnet remains locked until security and integration tests complete.")
            }
            return
        }
        _uiState.update { it.copy(networkEnvironment = env) }
    }

    fun updateMarketSearch(query: String) {
        _uiState.update { it.copy(marketSearchQuery = query) }
    }

    fun setMarketFilter(filter: MarketFilter) {
        _uiState.update { it.copy(selectedMarketFilter = filter) }
    }

    fun setChartTimeframe(timeframe: ChartTimeframe) {
        _uiState.update { it.copy(selectedChartTimeframe = timeframe) }
    }

    fun selectSendAsset(assetId: String) {
        _uiState.update { it.copy(selectedSendAssetId = assetId) }
    }

    fun selectReceiveAsset(assetId: String) {
        _uiState.update { it.copy(selectedReceiveAssetId = assetId) }
    }

    fun estimateFee(asset: CryptoAsset): NetworkFeeEstimate {
        return chainRegistry.adapterFor(asset.network).estimateNetworkFee(asset)
    }

    fun validateAndBuildTransactionDraft(
        asset: CryptoAsset,
        recipientAddress: String,
        amountText: String
    ): Result<TransactionDraft> {
        if (!AddressValidator.isValid(recipientAddress, asset.network)) {
            return Result.failure(
                IllegalArgumentException("Enter a valid ${asset.network.displayName} address (${AddressValidator.formatHint(asset.network)}).")
            )
        }
        val parsedAmount = amountText.trim().toDoubleOrNull()
        if (parsedAmount == null || parsedAmount <= 0.0) {
            return Result.failure(IllegalArgumentException("Enter a valid amount greater than 0."))
        }
        val fee = estimateFee(asset)
        val totalRequired = if (fee.feeSymbol == asset.symbol) parsedAmount + fee.feeAmount else parsedAmount
        if (totalRequired > asset.balance) {
            return Result.failure(
                IllegalArgumentException("Amount plus network fee exceeds available ${asset.displaySymbol} balance.")
            )
        }
        return Result.success(
            TransactionDraft(
                asset = asset,
                recipientAddress = recipientAddress.trim(),
                amount = parsedAmount,
                networkFeeAmount = fee.feeAmount,
                networkFeeUsd = fee.feeUsd,
                networkFeeInr = fee.feeInr
            )
        )
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    class Factory(
        private val preferencesStore: UserPreferencesStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NexWalletViewModel(preferencesStore = preferencesStore) as T
        }
    }
}
