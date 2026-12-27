package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.blockchain.BlockchainAdapterRegistry
import com.example.core.blockchain.BlockchainDataRepository
import com.example.core.blockchain.BlockchainParsers
import com.example.core.blockchain.NetworkFeeEstimate
import com.example.core.blockchain.PublicBlockchainDataRepository
import com.example.core.data.CachedMarketSnapshot
import com.example.core.data.CoinGeckoMarketRepository
import com.example.core.data.ExchangeRateRepository
import com.example.core.data.LiveExchangeRateRepository
import com.example.core.data.MarketDataRepository
import com.example.core.data.MarketErrorKind
import com.example.core.data.MarketFetchResult
import com.example.core.data.RealWalletAssetCatalog
import com.example.core.data.UserPreferencesStore
import com.example.core.data.WalletRepository
import com.example.core.model.AssetBalanceStatus
import com.example.core.model.BlockchainNetwork
import com.example.core.model.ChartState
import com.example.core.model.ChartTimeframe
import com.example.core.model.CryptoAsset
import com.example.core.model.ExchangeRateStatus
import com.example.core.model.FiatCurrency
import com.example.core.model.MainUiState
import com.example.core.model.MarketFilter
import com.example.core.model.MarketPriceQuote
import com.example.core.model.MarketSortOption
import com.example.core.model.MarketStatus
import com.example.core.model.TransactionDraft
import com.example.core.security.AddressValidator
import com.example.core.security.BiometricAuthResult
import com.example.core.security.BiometricAvailability
import com.example.core.security.BiometricStatusProvider
import com.example.core.security.CryptoKeystoreManager
import com.example.core.security.HdWalletDeriver
import com.example.core.security.SecureWalletGenerator
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NexWalletViewModel(
    private val preferencesStore: UserPreferencesStore,
    private val walletRepository: WalletRepository = RealWalletAssetCatalog(),
    private val marketRepository: MarketDataRepository = CoinGeckoMarketRepository(),
    private val exchangeRateRepository: ExchangeRateRepository = LiveExchangeRateRepository(),
    private val blockchainRepository: BlockchainDataRepository = PublicBlockchainDataRepository(),
    private val keystoreManager: CryptoKeystoreManager = CryptoKeystoreManager(),
    private val chainRegistry: BlockchainAdapterRegistry = BlockchainAdapterRegistry(),
    private val biometricStatusProvider: BiometricStatusProvider? = null,
    private val autoRefreshEnabled: Boolean = true,
    private val autoRefreshIntervalMs: Long = 60_000L,
    private val bip39WordListProvider: (() -> List<String>)? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var baseAssets: List<CryptoAsset> = emptyList()
    private var lastMarketSnapshot: CachedMarketSnapshot? = null
    private var lastReceiveCursors: Map<String, String> = emptyMap()
    private var activeChartCoinId: String? = null
    private var autoRefreshJob: Job? = null
    private var isAppInForeground: Boolean = true

    init {
        refreshBiometricAvailability()
        hydrateAndStart()
    }

    private fun hydrateAndStart() {
        viewModelScope.launch {
            // Ensure BIP-39 wordlist is ready if provider supplied
            val bip39Loaded = withContext(Dispatchers.IO) {
                try {
                    val words = bip39WordListProvider?.invoke() ?: SecureWalletGenerator.wordListOrNull()
                    words?.size == 2048
                } catch (_: Exception) {
                    false
                }
            }

            // CRITICAL FIX: Read atomic initial DataStore snapshot BEFORE marking preferences loaded
            // so returning wallet users route straight to Home / Biometric Lock, never Splash/Onboarding.
            val snap = preferencesStore.readInitialSnapshot()

            // Restore encrypted vault integrity safely (NEVER silently wipe or create a new wallet!)
            var integrityError: String? = null
            var restoredAddresses = snap.walletAddresses
            if (snap.walletInitialized) {
                val payload = snap.encryptedVaultPayload
                when {
                    payload.isNullOrBlank() -> {
                        if (restoredAddresses.isEmpty()) {
                            integrityError = "Encrypted wallet data is missing. Your existing wallet was NOT overwritten. Re-import your recovery phrase or reset explicitly."
                        }
                    }
                    keystoreManager.isKeystoreAvailable() -> {
                        val check = keystoreManager.tryDecrypt(payload)
                        if (check.isFailure) {
                            integrityError = "Unable to unlock local encrypted vault with Android Keystore. Do not delete app data if you lack a backup."
                        } else if (restoredAddresses.isEmpty()) {
                            // Re-derive missing public addresses strictly on-device from the decrypted phrase
                            val words = check.getOrNull().orEmpty().trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                            if (words.size == 12 || words.size == 24) {
                                val derived = withContext(Dispatchers.Default) {
                                    val seed = SecureWalletGenerator.mnemonicToSeed(words)
                                    try {
                                        HdWalletDeriver.deriveAllPublicAddresses(seed)
                                    } finally {
                                        seed.fill(0)
                                    }
                                }
                                restoredAddresses = derived
                                preferencesStore.saveWalletAddresses(derived)
                            }
                        }
                    }
                }
            }

            baseAssets = walletRepository.buildAssetCatalog(restoredAddresses)

            // Restore persisted caches immediately (clearly labeled cached/stale until live refresh succeeds)
            val restoredMarket = snap.cachedMarketJson?.takeIf { it.isNotBlank() }?.let {
                marketRepository.deserializeCache(it)
            }
            if (restoredMarket != null) {
                lastMarketSnapshot = restoredMarket
                baseAssets = mergeQuotesIntoAssets(baseAssets, restoredMarket.quotes)
            }

            val restoredFx = snap.cachedFxJson?.takeIf { it.isNotBlank() }?.let {
                exchangeRateRepository.deserializeCache(it)
            }
            val initialFxRates = restoredFx?.rates ?: mapOf("USD" to 1.0)
            val initialFxStatus = if (restoredFx != null) {
                ExchangeRateStatus.Cached(restoredFx.updatedAtMs, restoredFx.rates, "Showing cached FX rates while refreshing…")
            } else {
                ExchangeRateStatus.Loading
            }

            marketRepository.restoreChartCache(snap.cachedChartsJson)

            _uiState.update {
                it.copy(
                    isPreferencesLoaded = true,
                    bip39Ready = bip39Loaded,
                    themeMode = snap.themeMode,
                    selectedFiatCurrency = snap.fiatCurrency,
                    selectedChartCurrency = snap.fiatCurrency,
                    onboardingCompleted = snap.onboardingCompleted,
                    walletInitialized = snap.walletInitialized,
                    walletLabel = snap.walletLabel,
                    walletIntegrityError = integrityError,
                    walletAddresses = restoredAddresses,
                    isBalanceVisible = snap.balanceVisible,
                    biometricLockEnabled = snap.biometricLockEnabled,
                    isAppLocked = snap.biometricLockEnabled,
                    isVaultEncrypted = !snap.encryptedVaultPayload.isNullOrBlank(),
                    favoriteCoinIds = snap.favoriteCoinIds,
                    assets = baseAssets,
                    fxRates = initialFxRates,
                    exchangeRateStatus = initialFxStatus,
                    marketStatus = if (restoredMarket != null) {
                        MarketStatus.Cached(
                            updatedAtMs = restoredMarket.fetchedAtMs,
                            errorMessage = "Showing last fetched prices while refreshing…",
                            errorKind = MarketErrorKind.OFFLINE
                        )
                    } else {
                        MarketStatus.Loading
                    }
                )
            }

            // Refresh real market prices, live FX rates, and real blockchain balances/fees
            refreshExchangeRates()
            refreshMarketPrices(isManual = false)
            if (restoredAddresses.isNotEmpty()) {
                refreshOnChainBalancesAndFees()
            } else {
                refreshNetworkFeesOnly()
            }
            if (autoRefreshEnabled && isAppInForeground) {
                startAutoRefreshLoop()
            }
        }
    }

    private fun startAutoRefreshLoop() {
        autoRefreshJob?.cancel()
        autoRefreshJob = viewModelScope.launch {
            while (isActive) {
                delay(autoRefreshIntervalMs)
                if (isAppInForeground && !_uiState.value.isAppLocked) {
                    refreshMarketPrices(isManual = false)
                }
            }
        }
    }

    fun onAppForegrounded() {
        isAppInForeground = true
        refreshBiometricAvailability()
        if (autoRefreshEnabled && _uiState.value.isPreferencesLoaded) {
            startAutoRefreshLoop()
            if (!_uiState.value.isAppLocked) {
                refreshMarketPrices(isManual = false)
            }
        }
    }

    fun onAppBackgrounded() {
        isAppInForeground = false
        autoRefreshJob?.cancel()
        if (_uiState.value.biometricLockEnabled) {
            _uiState.update { it.copy(isAppLocked = true, lockAuthError = null) }
        }
    }

    // ---- Market Prices & Live FX Rates ----

    fun refreshExchangeRates() {
        viewModelScope.launch {
            when (val res = exchangeRateRepository.fetchRates()) {
                is MarketFetchResult.Success -> {
                    preferencesStore.saveFxCache(
                        exchangeRateRepository.serializeCache(res.data),
                        res.data.updatedAtMs
                    )
                    _uiState.update {
                        it.copy(
                            fxRates = res.data.rates,
                            exchangeRateStatus = ExchangeRateStatus.Live(res.data.updatedAtMs, res.data.rates)
                        )
                    }
                }
                is MarketFetchResult.Failure -> {
                    _uiState.update { state ->
                        val prevRates = state.fxRates
                        val prevStatus = state.exchangeRateStatus
                        val updatedStatus = when (prevStatus) {
                            is ExchangeRateStatus.Live -> ExchangeRateStatus.Cached(prevStatus.updatedAtMs, prevRates, res.message)
                            is ExchangeRateStatus.Cached -> prevStatus.copy(warning = res.message)
                            else -> ExchangeRateStatus.Error(res.message)
                        }
                        state.copy(exchangeRateStatus = updatedStatus)
                    }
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
                    marketStatus = if (lastMarketSnapshot == null) MarketStatus.Loading else it.marketStatus
                )
            }
            when (val result = marketRepository.fetchLivePrices(forceRefresh = isManual)) {
                is MarketFetchResult.Success -> {
                    val snapshot = result.data
                    lastMarketSnapshot = snapshot
                    baseAssets = mergeQuotesIntoAssets(baseAssets, snapshot.quotes)
                    preferencesStore.saveMarketCache(
                        marketRepository.serializeCache(snapshot),
                        snapshot.fetchedAtMs
                    )
                    _uiState.update {
                        it.copy(
                            assets = baseAssets,
                            isRefreshingMarket = false,
                            marketStatus = MarketStatus.Live(snapshot.fetchedAtMs),
                            statusMessage = if (isManual) "Market prices updated from CoinGecko." else it.statusMessage
                        )
                    }
                }
                is MarketFetchResult.Failure -> {
                    val cached = lastMarketSnapshot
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

    private fun mergeQuotesIntoAssets(
        assets: List<CryptoAsset>,
        quotes: List<MarketPriceQuote>
    ): List<CryptoAsset> {
        val byId = quotes.associateBy { it.coinGeckoId }
        return assets.map { asset ->
            val q = byId[asset.coinGeckoId] ?: return@map asset
            asset.copy(
                name = if (asset.isStablecoin) "Tether" else q.name,
                symbol = q.symbol,
                priceUsd = q.priceUsd,
                pricesByFiat = q.pricesByFiat,
                change24hPercent = q.change24hPercent,
                sparkline7d = q.sparkline7d.ifEmpty { asset.sparkline7d },
                marketCapUsdRaw = q.marketCapUsd ?: asset.marketCapUsdRaw,
                volume24hUsdRaw = q.volume24hUsd ?: asset.volume24hUsdRaw,
                circulatingSupplyRaw = q.circulatingSupply ?: asset.circulatingSupplyRaw
            )
        }
    }

    // ---- Historical Charts ----

    fun loadChartForAsset(
        coinGeckoId: String,
        currency: FiatCurrency = _uiState.value.selectedChartCurrency,
        timeframe: ChartTimeframe = _uiState.value.selectedChartTimeframe,
        forceRefresh: Boolean = false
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
            when (
                val res = marketRepository.fetchHistoricalChart(
                    coinGeckoId = coinGeckoId,
                    currency = currency,
                    timeframe = timeframe,
                    fxRates = _uiState.value.fxRates,
                    forceRefresh = forceRefresh
                )
            ) {
                is MarketFetchResult.Success -> {
                    val payload = res.data
                    val state = if (payload.points.size < 2) {
                        ChartState.Empty("No historical data points returned for this timeframe.")
                    } else {
                        preferencesStore.saveChartCache(marketRepository.serializeChartCache())
                        ChartState.Loaded(
                            points = payload.points,
                            updatedAtMs = payload.updatedAtMs,
                            isStale = payload.isStale,
                            sourceNote = payload.sourceNote
                        )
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

    // ---- Real Blockchain Balances, Fees & Receive Transaction History ----

    private fun refreshNetworkFeesOnly() {
        viewModelScope.launch {
            val res = blockchainRepository.fetchLiveBalancesAndFees(emptyMap())
            applyFees(res.feesByAssetId)
        }
    }

    fun refreshOnChainBalancesAndFees(isManual: Boolean = false) {
        val addresses = _uiState.value.walletAddresses
        if (addresses.isEmpty()) {
            refreshNetworkFeesOnly()
            return
        }
        viewModelScope.launch {
            if (_uiState.value.isRefreshingBalances) return@launch
            baseAssets = baseAssets.map { a ->
                if (a.receiveAddress.isNotBlank()) a.copy(balanceStatus = AssetBalanceStatus.SYNCING, balanceError = null)
                else a
            }
            _uiState.update {
                it.copy(
                    assets = baseAssets,
                    isRefreshingBalances = true,
                    balanceSyncError = null
                )
            }
            val res = blockchainRepository.fetchLiveBalancesAndFees(addresses)
            applyFees(res.feesByAssetId)
            baseAssets = baseAssets.map { asset ->
                val bal = res.balancesByAssetId[asset.id]
                val netErr = res.errorsByNetwork[asset.network]
                when {
                    asset.receiveAddress.isBlank() -> asset.copy(balanceStatus = AssetBalanceStatus.NO_ADDRESS)
                    bal != null -> asset.copy(balance = bal, balanceStatus = AssetBalanceStatus.SYNCED, balanceError = null)
                    netErr != null -> asset.copy(balanceStatus = AssetBalanceStatus.ERROR, balanceError = netErr)
                    else -> asset.copy(balanceStatus = AssetBalanceStatus.ERROR, balanceError = "Balance unavailable")
                }
            }
            val errSummary = if (res.errorsByNetwork.isNotEmpty()) {
                res.errorsByNetwork.entries.joinToString(" • ") { "${it.key.shortName}: ${it.value}" }
            } else null

            _uiState.update {
                it.copy(
                    assets = baseAssets,
                    isRefreshingBalances = false,
                    lastBalanceSyncMs = System.currentTimeMillis(),
                    balanceSyncError = errSummary,
                    statusMessage = if (isManual && errSummary == null) "On-chain balances synced." else it.statusMessage
                )
            }
        }
    }

    private fun applyFees(feesByAssetId: Map<String, Pair<Double, String>>) {
        if (feesByAssetId.isEmpty()) return
        baseAssets = baseAssets.map { asset ->
            val fee = feesByAssetId[asset.id] ?: return@map asset
            asset.copy(
                networkFeeAssetAmount = fee.first,
                networkFeeLabel = fee.second
            )
        }
        _uiState.update { it.copy(assets = baseAssets) }
    }

    fun refreshReceiveHistory(reset: Boolean = true) {
        val addresses = _uiState.value.walletAddresses
        if (addresses.isEmpty()) {
            _uiState.update {
                it.copy(
                    receiveHistory = emptyList(),
                    isLoadingReceiveHistory = false,
                    isLoadingMoreReceiveHistory = false,
                    hasMoreReceiveHistory = false,
                    receiveHistoryError = "Create or import a wallet to view incoming transactions."
                )
            }
            return
        }
        viewModelScope.launch {
            if (reset) {
                if (_uiState.value.isLoadingReceiveHistory) return@launch
                lastReceiveCursors = emptyMap()
                _uiState.update {
                    it.copy(isLoadingReceiveHistory = true, receiveHistoryError = null)
                }
            } else {
                if (_uiState.value.isLoadingMoreReceiveHistory || lastReceiveCursors.isEmpty()) return@launch
                _uiState.update {
                    it.copy(isLoadingMoreReceiveHistory = true, receiveHistoryError = null)
                }
            }

            val page = blockchainRepository.fetchIncomingTransactions(
                addresses = addresses,
                cursors = if (reset) emptyMap() else lastReceiveCursors
            )
            lastReceiveCursors = page.nextCursors

            val merged = if (reset) {
                page.transactions
            } else {
                BlockchainParsers.deduplicateAndSort(_uiState.value.receiveHistory + page.transactions)
            }
            val errMsg = if (page.errorsByNetwork.isNotEmpty()) {
                page.errorsByNetwork.entries.joinToString(" • ") { "${it.key.shortName}: ${it.value}" }
            } else null

            _uiState.update {
                it.copy(
                    receiveHistory = merged,
                    isLoadingReceiveHistory = false,
                    isLoadingMoreReceiveHistory = false,
                    hasMoreReceiveHistory = page.hasMore,
                    receiveHistoryError = errMsg,
                    receiveHistoryLastSyncMs = System.currentTimeMillis()
                )
            }
        }
    }

    fun setReceiveHistoryFilter(network: BlockchainNetwork?) {
        _uiState.update { it.copy(receiveHistoryFilter = network) }
    }

    // ---- Fiat Currency, Favorites, Market Sort, Theme ----

    fun setFiatCurrency(currency: FiatCurrency) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedFiatCurrency = currency,
                    selectedChartCurrency = currency,
                    statusMessage = "Display currency set to ${currency.code} (${currency.displayName})."
                )
            }
            preferencesStore.setFiatCurrency(currency)
            activeChartCoinId?.let { loadChartForAsset(it, currency, _uiState.value.selectedChartTimeframe) }
        }
    }

    fun toggleFavoriteCoin(coinGeckoId: String) {
        val updated = _uiState.value.favoriteCoinIds.toMutableSet().apply {
            if (!add(coinGeckoId)) remove(coinGeckoId)
        }.toSet()
        _uiState.update { it.copy(favoriteCoinIds = updated) }
        viewModelScope.launch { preferencesStore.setFavoriteCoinIds(updated) }
    }

    fun setMarketSort(sort: MarketSortOption) {
        _uiState.update { it.copy(selectedMarketSort = sort) }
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

    // ---- Biometric Security ----

    fun refreshBiometricAvailability() {
        val status = biometricStatusProvider?.checkAvailability() ?: BiometricAvailability.Unavailable(
            "Biometric service unavailable.",
            -1
        )
        _uiState.update { it.copy(biometricAvailability = status) }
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

    // ---- Real Wallet Creation / Import / Explicit Reset ----

    fun prepareNewRecoveryPhrase(wordCount: Int = 12) {
        viewModelScope.launch {
            try {
                val words = withContext(Dispatchers.Default) {
                    val wl = bip39WordListProvider?.invoke() ?: SecureWalletGenerator.wordListOrNull()
                    SecureWalletGenerator.generateRecoveryPhrase(wordCount, wl)
                }
                _uiState.update { it.copy(generatedRecoveryPhrase = words, bip39Ready = true) }
            } catch (_: Exception) {
                _uiState.update { it.copy(statusMessage = "Unable to generate recovery phrase. Please try again.") }
            }
        }
    }

    fun finalizeCreateWallet(label: String = "Main Wallet") {
        val phrase = _uiState.value.generatedRecoveryPhrase
        if (phrase.isEmpty()) return
        persistWalletFromWords(phrase, label.ifBlank { "Main Wallet" })
    }

    fun importWallet(rawPhrase: String, label: String = "Imported Wallet"): SecureWalletGenerator.MnemonicValidationResult {
        val wl = bip39WordListProvider?.invoke() ?: SecureWalletGenerator.wordListOrNull()
        val validation = SecureWalletGenerator.validateMnemonicPhrase(rawPhrase, wl)
        if (!validation.isValid) return validation
        persistWalletFromWords(validation.words, label.ifBlank { "Imported Wallet" })
        return validation
    }

    private fun persistWalletFromWords(words: List<String>, label: String) {
        viewModelScope.launch {
            val derivedAddresses = withContext(Dispatchers.Default) {
                val seed = SecureWalletGenerator.mnemonicToSeed(words)
                try {
                    HdWalletDeriver.deriveAllPublicAddresses(seed)
                } finally {
                    seed.fill(0)
                }
            }

            var encryptedStored = false
            try {
                if (keystoreManager.isKeystoreAvailable()) {
                    val encrypted = keystoreManager.encrypt(words.joinToString(" "))
                    preferencesStore.saveEncryptedVaultPayload(encrypted)
                    encryptedStored = true
                }
            } catch (_: Exception) {
                // Never log mnemonic or key material.
            }

            preferencesStore.saveWalletAddresses(derivedAddresses)
            preferencesStore.setOnboardingCompleted(true)
            preferencesStore.setWalletInitialized(true, label)

            val freshCatalog = walletRepository.buildAssetCatalog(derivedAddresses)
            val quotes = lastMarketSnapshot?.quotes
            baseAssets = if (quotes != null) mergeQuotesIntoAssets(freshCatalog, quotes) else freshCatalog

            _uiState.update {
                it.copy(
                    walletInitialized = true,
                    onboardingCompleted = true,
                    walletLabel = label,
                    walletAddresses = derivedAddresses,
                    walletIntegrityError = null,
                    isVaultEncrypted = encryptedStored,
                    assets = baseAssets,
                    generatedRecoveryPhrase = emptyList(),
                    receiveHistory = emptyList(),
                    statusMessage = "Wallet created and derived on-device for BTC, ETH, BSC, TRON & SOL."
                )
            }

            refreshOnChainBalancesAndFees()
        }
    }

    fun resetWallet() {
        viewModelScope.launch {
            preferencesStore.clearWalletSession()
            lastReceiveCursors = emptyMap()
            val emptyCatalog = walletRepository.buildAssetCatalog(emptyMap())
            val quotes = lastMarketSnapshot?.quotes
            baseAssets = if (quotes != null) mergeQuotesIntoAssets(emptyCatalog, quotes) else emptyCatalog
            _uiState.update {
                it.copy(
                    walletInitialized = false,
                    walletLabel = "Main Wallet",
                    walletAddresses = emptyMap(),
                    walletIntegrityError = null,
                    isVaultEncrypted = false,
                    assets = baseAssets,
                    receiveHistory = emptyList(),
                    generatedRecoveryPhrase = emptyList(),
                    statusMessage = "Local wallet session cleared."
                )
            }
        }
    }

    // ---- Market / Send / Receive Helpers ----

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
        val state = _uiState.value
        val nativeAsset = state.assets.firstOrNull { it.symbol == asset.networkFeeSymbol }
        val nativePriceFiat = nativeAsset?.priceIn(state.selectedFiatCurrency, state.fxRates)
        return chainRegistry.adapterFor(asset.network).estimateNetworkFee(
            asset = asset,
            nativeAssetPriceFiat = nativePriceFiat
        )
    }

    fun explorerAddressUrl(network: BlockchainNetwork, address: String): String =
        chainRegistry.adapterFor(network).addressExplorerUrl(address)

    fun validateAndBuildTransactionDraft(
        asset: CryptoAsset,
        recipientAddress: String,
        amountText: String
    ): Result<TransactionDraft> {
        val trimmed = recipientAddress.trim()
        if (!AddressValidator.isValid(trimmed, asset.network)) {
            val detected = AddressValidator.detectLikelyNetwork(trimmed)
            val crossNetHint = if (detected != null && detected != asset.network &&
                !(detected == BlockchainNetwork.ETHEREUM && asset.network == BlockchainNetwork.BNB_SMART_CHAIN)
            ) {
                " This looks like a ${detected.displayName} address. Cross-network transfers are blocked."
            } else ""
            return Result.failure(
                IllegalArgumentException(
                    "Enter a valid ${asset.network.displayName} address (${AddressValidator.formatHint(asset.network)}).$crossNetHint"
                )
            )
        }
        val parsedAmount = amountText.trim().toDoubleOrNull()
        if (parsedAmount == null || parsedAmount <= 0.0) {
            return Result.failure(IllegalArgumentException("Enter a valid amount greater than 0."))
        }
        val available = asset.balance
        val fee = estimateFee(asset)
        if (available != null) {
            val required = if (fee.feeSymbol == asset.symbol && fee.feeAmount != null) parsedAmount + fee.feeAmount else parsedAmount
            if (required > available) {
                return Result.failure(
                    IllegalArgumentException("Amount plus network fee exceeds your available ${asset.displaySymbol} balance.")
                )
            }
        }
        val state = _uiState.value
        return Result.success(
            TransactionDraft(
                asset = asset,
                recipientAddress = trimmed,
                amount = parsedAmount,
                currency = state.selectedFiatCurrency,
                networkFeeAmount = fee.feeAmount,
                networkFeeFiat = fee.feeFiat,
                assetPriceFiat = asset.priceIn(state.selectedFiatCurrency, state.fxRates)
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
        private val biometricStatusProvider: BiometricStatusProvider,
        private val bip39WordListProvider: () -> List<String>
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NexWalletViewModel(
                preferencesStore = preferencesStore,
                biometricStatusProvider = biometricStatusProvider,
                bip39WordListProvider = bip39WordListProvider
            ) as T
        }
    }
}
