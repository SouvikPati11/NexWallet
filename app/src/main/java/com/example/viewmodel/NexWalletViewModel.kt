package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.blockchain.BlockchainAdapterRegistry
import com.example.core.blockchain.NetworkFeeEstimate
import com.example.core.data.CachedMarketSnapshot
import com.example.core.data.CoinGeckoMarketRepository
import com.example.core.data.CurrencyFormatter
import com.example.core.data.DemoTestnetWalletRepository
import com.example.core.data.MarketDataRepository
import com.example.core.data.MarketErrorKind
import com.example.core.data.MarketFetchResult
import com.example.core.data.UserPreferencesStore
import com.example.core.data.WalletRepository
import com.example.core.model.ChartState
import com.example.core.model.ChartTimeframe
import com.example.core.model.CryptoAsset
import com.example.core.model.FiatCurrency
import com.example.core.model.MainUiState
import com.example.core.model.MarketFilter
import com.example.core.model.MarketPriceQuote
import com.example.core.model.MarketStatus
import com.example.core.model.NetworkEnvironment
import com.example.core.model.TransactionDraft
import com.example.core.security.AddressValidator
import com.example.core.security.BiometricAuthResult
import com.example.core.security.BiometricAvailability
import com.example.core.security.BiometricStatusProvider
import com.example.core.security.CryptoKeystoreManager
import com.example.core.security.SecureWalletGenerator
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class NexWalletViewModel(
    private val preferencesStore: UserPreferencesStore,
    private val walletRepository: WalletRepository = DemoTestnetWalletRepository(),
    private val marketRepository: MarketDataRepository = CoinGeckoMarketRepository(),
    private val keystoreManager: CryptoKeystoreManager = CryptoKeystoreManager(),
    private val chainRegistry: BlockchainAdapterRegistry = BlockchainAdapterRegistry(),
    private val biometricStatusProvider: BiometricStatusProvider? = null,
    private val autoRefreshEnabled: Boolean = true,
    private val autoRefreshIntervalMs: Long = 60_000L
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState(isDemoWallet = walletRepository.isDemoWallet))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var baseDemoAssets: List<CryptoAsset> = emptyList()
    private var lastSnapshot: CachedMarketSnapshot? = null
    private var activeChartCoinId: String? = null
    private var autoRefreshJob: Job? = null
    private var initialBiometricLockChecked = false

    init {
        refreshBiometricAvailability()
        observePreferences()
        initializeData()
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
                _uiState.update { state ->
                    val shouldLockInitial = !initialBiometricLockChecked && biometric
                    if (!initialBiometricLockChecked) {
                        initialBiometricLockChecked = true
                    }
                    state.copy(
                        biometricLockEnabled = biometric,
                        isAppLocked = if (shouldLockInitial) true else if (!biometric) false else state.isAppLocked,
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

    private fun initializeData() {
        viewModelScope.launch {
            baseDemoAssets = walletRepository.loadDemoWalletAssets()
            _uiState.update { it.copy(assets = baseDemoAssets) }

            // Restore cached REAL CoinGecko prices if available (explicitly marked cached until live refresh succeeds).
            val cachedJson = preferencesStore.cachedMarketJson.first()
            if (!cachedJson.isNullOrBlank()) {
                val restored = marketRepository.deserializeCache(cachedJson)
                if (restored != null) {
                    lastSnapshot = restored
                    applyQuotes(restored.quotes)
                    _uiState.update {
                        it.copy(
                            marketStatus = MarketStatus.Cached(
                                updatedAtMs = restored.fetchedAtMs,
                                errorMessage = "Showing last fetched prices while refreshing…",
                                errorKind = MarketErrorKind.OFFLINE
                            )
                        )
                    }
                }
            }

            refreshMarketPrices(isManual = false)
            if (autoRefreshEnabled) {
                startAutoRefreshLoop()
            }
        }
    }

    private fun startAutoRefreshLoop() {
        autoRefreshJob?.cancel()
        autoRefreshJob = viewModelScope.launch {
            while (isActive) {
                delay(autoRefreshIntervalMs)
                if (!_uiState.value.isAppLocked) {
                    refreshMarketPrices(isManual = false)
                }
            }
        }
    }

    fun refreshMarketPrices(isManual: Boolean = true) {
        viewModelScope.launch {
            if (_uiState.value.isRefreshingMarket) return@launch
            _uiState.update {
                it.copy(
                    isRefreshingMarket = true,
                    marketStatus = if (lastSnapshot == null) MarketStatus.Loading else it.marketStatus
                )
            }
            when (val result = marketRepository.fetchLivePrices()) {
                is MarketFetchResult.Success -> {
                    val snapshot = result.data
                    lastSnapshot = snapshot
                    applyQuotes(snapshot.quotes)
                    preferencesStore.saveMarketCache(
                        marketRepository.serializeCache(snapshot),
                        snapshot.fetchedAtMs
                    )
                    _uiState.update {
                        it.copy(
                            isRefreshingMarket = false,
                            marketStatus = MarketStatus.Live(snapshot.fetchedAtMs),
                            statusMessage = if (isManual) "Market prices updated from CoinGecko." else it.statusMessage
                        )
                    }
                }
                is MarketFetchResult.Failure -> {
                    val cached = lastSnapshot
                    _uiState.update {
                        it.copy(
                            isRefreshingMarket = false,
                            marketStatus = if (cached != null) {
                                MarketStatus.Cached(
                                    updatedAtMs = cached.fetchedAtMs,
                                    errorMessage = result.message,
                                    errorKind = result.kind
                                )
                            } else {
                                MarketStatus.Error(
                                    message = result.message,
                                    errorKind = result.kind
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    private fun applyQuotes(quotes: List<MarketPriceQuote>) {
        val byId = quotes.associateBy { it.coinGeckoId }
        val merged = baseDemoAssets.map { asset ->
            val q = byId[asset.coinGeckoId]
            if (q != null) {
                asset.copy(
                    name = if (asset.isStablecoin) "Tether" else q.name,
                    symbol = q.symbol,
                    priceUsd = q.priceUsd,
                    priceInr = q.priceInr,
                    change24hPercent = q.change24hPercent,
                    sparkline7d = q.sparkline7d.ifEmpty { asset.sparkline7d },
                    marketCapUsd = CurrencyFormatter.formatCompactUsd(q.marketCapUsd),
                    volume24hUsd = CurrencyFormatter.formatCompactUsd(q.volume24hUsd),
                    circulatingSupply = CurrencyFormatter.formatCompactSupply(q.circulatingSupply, q.symbol)
                )
            } else {
                asset
            }
        }
        _uiState.update { it.copy(assets = merged) }
    }

    fun loadChartForAsset(
        coinGeckoId: String,
        currency: FiatCurrency = _uiState.value.selectedChartCurrency,
        timeframe: ChartTimeframe = _uiState.value.selectedChartTimeframe
    ) {
        activeChartCoinId = coinGeckoId
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedChartCurrency = currency,
                    selectedChartTimeframe = timeframe,
                    chartState = ChartState.Loading
                )
            }
            when (val res = marketRepository.fetchHistoricalChart(coinGeckoId, currency, timeframe)) {
                is MarketFetchResult.Success -> {
                    val state = if (res.data.size < 2) {
                        ChartState.Empty("No historical data points returned for this timeframe.")
                    } else {
                        ChartState.Loaded(res.data, res.fetchedAtMs)
                    }
                    _uiState.update { it.copy(chartState = state) }
                }
                is MarketFetchResult.Failure -> {
                    val state = if (res.kind == MarketErrorKind.EMPTY_DATA) {
                        ChartState.Empty(res.message)
                    } else {
                        ChartState.Error(res.message, res.kind)
                    }
                    _uiState.update { it.copy(chartState = state) }
                }
            }
        }
    }

    fun setChartTimeframe(timeframe: ChartTimeframe) {
        _uiState.update { it.copy(selectedChartTimeframe = timeframe) }
        activeChartCoinId?.let { loadChartForAsset(it, _uiState.value.selectedChartCurrency, timeframe) }
    }

    fun setChartCurrency(currency: FiatCurrency) {
        _uiState.update { it.copy(selectedChartCurrency = currency) }
        activeChartCoinId?.let { loadChartForAsset(it, currency, _uiState.value.selectedChartTimeframe) }
    }

    // ---- Biometric Security ----

    fun refreshBiometricAvailability() {
        val status = biometricStatusProvider?.checkAvailability() ?: BiometricAvailability.Unavailable(
            "Biometric service unavailable.",
            -1
        )
        _uiState.update { it.copy(biometricAvailability = status) }
    }

    fun onAppBackgrounded() {
        if (_uiState.value.biometricLockEnabled) {
            _uiState.update { it.copy(isAppLocked = true, lockAuthError = null) }
        }
    }

    fun onBiometricAuthResult(result: BiometricAuthResult) {
        when (result) {
            is BiometricAuthResult.Success -> {
                _uiState.update { it.copy(isAppLocked = false, lockAuthError = null) }
            }
            is BiometricAuthResult.FailedAttempt -> {
                val msg = "Biometric not recognized. Please try again."
                _uiState.update {
                    it.copy(
                        lockAuthError = if (it.isAppLocked) msg else it.lockAuthError,
                        statusMessage = if (!it.isAppLocked) msg else it.statusMessage
                    )
                }
            }
            is BiometricAuthResult.Cancelled -> {
                _uiState.update {
                    it.copy(
                        lockAuthError = if (it.isAppLocked) result.message else it.lockAuthError,
                        statusMessage = if (!it.isAppLocked) result.message else it.statusMessage
                    )
                }
            }
            is BiometricAuthResult.Error -> {
                _uiState.update {
                    it.copy(
                        lockAuthError = if (it.isAppLocked) result.message else it.lockAuthError,
                        statusMessage = if (!it.isAppLocked) result.message else it.statusMessage
                    )
                }
            }
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        if (enabled) {
            val availability = biometricStatusProvider?.checkAvailability() ?: _uiState.value.biometricAvailability
            if (availability is BiometricAvailability.Unavailable) {
                _uiState.update {
                    it.copy(
                        biometricAvailability = availability,
                        biometricLockEnabled = false,
                        statusMessage = availability.reason
                    )
                }
                return
            }
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    biometricLockEnabled = enabled,
                    isAppLocked = if (!enabled) false else it.isAppLocked,
                    statusMessage = if (enabled) "Biometric app lock enabled." else "Biometric app lock disabled."
                )
            }
            preferencesStore.setBiometricLockEnabled(enabled)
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
                } else null
                if (encrypted != null) {
                    preferencesStore.saveEncryptedVaultPayload(encrypted)
                }
            } catch (_: Exception) {
                // Never log secrets.
            }
            preferencesStore.setOnboardingCompleted(true)
            preferencesStore.setWalletInitialized(true, label.ifBlank { "Main Wallet" })
            _uiState.update {
                it.copy(
                    walletInitialized = true,
                    walletLabel = label.ifBlank { "Main Wallet" },
                    generatedRecoveryPhrase = emptyList(),
                    statusMessage = "Demo/Testnet wallet initialized locally."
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
                    statusMessage = "Local demo wallet session cleared."
                )
            }
        }
    }

    fun setNetworkEnvironment(env: NetworkEnvironment) {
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

    fun selectSendAsset(assetId: String) {
        _uiState.update { it.copy(selectedSendAssetId = assetId) }
    }

    fun selectReceiveAsset(assetId: String) {
        _uiState.update { it.copy(selectedReceiveAssetId = assetId) }
    }

    fun estimateFee(asset: CryptoAsset): NetworkFeeEstimate {
        val nativeAsset = _uiState.value.assets.firstOrNull { it.symbol == asset.networkFeeSymbol }
        return chainRegistry.adapterFor(asset.network).estimateNetworkFee(
            asset = asset,
            nativeAssetPriceUsd = nativeAsset?.priceUsd,
            nativeAssetPriceInr = nativeAsset?.priceInr
        )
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

    override fun onCleared() {
        autoRefreshJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val preferencesStore: UserPreferencesStore,
        private val biometricStatusProvider: BiometricStatusProvider
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NexWalletViewModel(
                preferencesStore = preferencesStore,
                biometricStatusProvider = biometricStatusProvider
            ) as T
        }
    }
}
