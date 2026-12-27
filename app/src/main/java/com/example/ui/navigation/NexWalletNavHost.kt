package com.example.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NexBottomNavBar
import com.example.ui.components.NexNavigationRail
import com.example.ui.components.NexWalletLogoMark
import com.example.ui.screens.BiometricLockScreen
import com.example.ui.screens.CoinDetailScreen
import com.example.ui.screens.CreateWalletFlowScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImportWalletScreen
import com.example.ui.screens.MarketScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PortfolioScreen
import com.example.ui.screens.ReceiveHistoryScreen
import com.example.ui.screens.ReceiveScreen
import com.example.ui.screens.SendScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WalletSetupScreen
import com.example.viewmodel.NexWalletViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexWalletApp(
    viewModel: NexWalletViewModel,
    onUnlockBiometrics: () -> Unit = {},
    onRequestToggleBiometric: (Boolean) -> Unit = viewModel::setBiometricLockEnabled,
    navController: NavHostController = rememberNavController()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    var infoSheetTitle by remember { mutableStateOf<String?>(null) }
    var infoSheetBody by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    // Wait for atomic DataStore hydration BEFORE deciding the initial start destination.
    // Returning users with an initialized wallet go directly to HOME (behind BiometricLockScreen if enabled)
    // and never see Welcome, Onboarding, or Wallet Setup on normal restarts.
    if (!uiState.isPreferencesLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            NexWalletLogoMark(size = 76.dp)
        }
        return
    }

    val startDestination = remember(uiState.isPreferencesLoaded) {
        when {
            uiState.walletInitialized -> Routes.HOME
            uiState.onboardingCompleted -> Routes.WALLET_SETUP
            else -> Routes.SPLASH
        }
    }

    val topLevelRoutes = setOf(Routes.HOME, Routes.MARKET, Routes.PORTFOLIO, Routes.SETTINGS)
    val showNavigationChrome = currentRoute in topLevelRoutes

    val navigateTopLevel: (String) -> Unit = { target ->
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedScreen = maxWidth >= 600.dp

        val navContent: @Composable (Modifier) -> Unit = { mod ->
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = mod,
                enterTransition = { fadeIn(tween(220)) },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = {
                    slideIntoContainer(
                        AnimatedContentTransitionScope.SlideDirection.End,
                        tween(240)
                    ) + fadeIn(tween(200))
                },
                popExitTransition = {
                    slideOutOfContainer(
                        AnimatedContentTransitionScope.SlideDirection.End,
                        tween(240)
                    ) + fadeOut(tween(180))
                }
            ) {
                composable(Routes.SPLASH) {
                    SplashScreen(
                        onGetStarted = {
                            if (uiState.walletInitialized) {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.SPLASH) { inclusive = true }
                                }
                            } else if (uiState.onboardingCompleted) {
                                navController.navigate(Routes.WALLET_SETUP) {
                                    popUpTo(Routes.SPLASH) { inclusive = true }
                                }
                            } else {
                                navController.navigate(Routes.ONBOARDING) {
                                    popUpTo(Routes.SPLASH) { inclusive = true }
                                }
                            }
                        },
                        onExistingWallet = {
                            navController.navigate(Routes.IMPORT_WALLET)
                        }
                    )
                }

                composable(Routes.ONBOARDING) {
                    OnboardingScreen(
                        onFinished = {
                            viewModel.completeOnboarding()
                            navController.navigate(Routes.WALLET_SETUP) {
                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.WALLET_SETUP) {
                    WalletSetupScreen(
                        onCreateNewWallet = { navController.navigate(Routes.CREATE_WALLET) },
                        onImportExistingWallet = { navController.navigate(Routes.IMPORT_WALLET) }
                    )
                }

                composable(Routes.CREATE_WALLET) {
                    CreateWalletFlowScreen(
                        recoveryPhrase = uiState.generatedRecoveryPhrase,
                        onGeneratePhrase = viewModel::prepareNewRecoveryPhrase,
                        onBack = { navController.popBackStack() },
                        onWalletCreated = {
                            viewModel.finalizeCreateWallet()
                            navController.navigate(Routes.HOME) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.IMPORT_WALLET) {
                    ImportWalletScreen(
                        onBack = { navController.popBackStack() },
                        onValidateAndImport = { phrase, label ->
                            viewModel.importWallet(phrase, label)
                        },
                        onImported = {
                            navController.navigate(Routes.HOME) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.HOME) {
                    HomeScreen(
                        uiState = uiState,
                        onToggleBalanceVisibility = viewModel::toggleBalanceVisibility,
                        onRefreshAll = {
                            viewModel.refreshMarketPrices(isManual = true)
                            viewModel.refreshExchangeRates()
                            viewModel.refreshOnChainBalancesAndFees(isManual = true)
                        },
                        onNavigateSend = { assetId ->
                            if (assetId != null) viewModel.selectSendAsset(assetId)
                            navController.navigate(Routes.SEND)
                        },
                        onNavigateReceive = { assetId ->
                            if (assetId != null) viewModel.selectReceiveAsset(assetId)
                            navController.navigate(Routes.RECEIVE)
                        },
                        onNavigateReceiveHistory = {
                            navController.navigate(Routes.RECEIVE_HISTORY)
                        },
                        onNavigateMarket = { navigateTopLevel(Routes.MARKET) },
                        onNavigateCoinDetail = { id -> navController.navigate(Routes.coinDetail(id)) },
                        onOpenSwapInfo = {
                            infoSheetTitle = "Swap Coming Soon"
                            infoSheetBody = "Decentralized swap routing across Ethereum, BNB Smart Chain, TRON, and Solana will be activated after signing and security verification completes. No simulated trades are executed."
                        },
                        onOpenWalletSetup = {
                            navController.navigate(Routes.WALLET_SETUP)
                        }
                    )
                }

                composable(Routes.MARKET) {
                    MarketScreen(
                        uiState = uiState,
                        onSearchChange = viewModel::updateMarketSearch,
                        onFilterSelect = viewModel::setMarketFilter,
                        onSortSelect = viewModel::setMarketSort,
                        onToggleFavorite = viewModel::toggleFavoriteCoin,
                        onRefresh = {
                            viewModel.refreshMarketPrices(isManual = true)
                            viewModel.refreshExchangeRates()
                        },
                        onCoinClick = { id -> navController.navigate(Routes.coinDetail(id)) }
                    )
                }

                composable(Routes.PORTFOLIO) {
                    PortfolioScreen(
                        uiState = uiState,
                        onAssetClick = { id -> navController.navigate(Routes.coinDetail(id)) },
                        onRefreshAll = {
                            viewModel.refreshMarketPrices(isManual = true)
                            viewModel.refreshExchangeRates()
                            viewModel.refreshOnChainBalancesAndFees(isManual = true)
                        },
                        onNavigateMarket = { navigateTopLevel(Routes.MARKET) }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        uiState = uiState,
                        onSelectTheme = viewModel::setThemeMode,
                        onSelectFiatCurrency = viewModel::setFiatCurrency,
                        onRefreshFxRates = viewModel::refreshExchangeRates,
                        onRequestToggleBiometric = onRequestToggleBiometric,
                        onOpenWalletSetup = { navController.navigate(Routes.WALLET_SETUP) },
                        onResetWallet = {
                            viewModel.resetWallet()
                            navController.navigate(Routes.WALLET_SETUP) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.SEND) {
                    SendScreen(
                        assets = uiState.assets,
                        selectedAssetId = uiState.selectedSendAssetId,
                        selectedCurrency = uiState.selectedFiatCurrency,
                        fxRates = uiState.fxRates,
                        estimateFee = viewModel::estimateFee,
                        onSelectAsset = viewModel::selectSendAsset,
                        onValidateDraft = viewModel::validateAndBuildTransactionDraft,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.RECEIVE) {
                    ReceiveScreen(
                        assets = uiState.assets,
                        selectedAssetId = uiState.selectedReceiveAssetId,
                        onSelectAsset = viewModel::selectReceiveAsset,
                        onOpenHistory = { navController.navigate(Routes.RECEIVE_HISTORY) },
                        onOpenWalletSetup = { navController.navigate(Routes.WALLET_SETUP) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.RECEIVE_HISTORY) {
                    ReceiveHistoryScreen(
                        uiState = uiState,
                        onSelectNetworkFilter = viewModel::setReceiveHistoryFilter,
                        onRefresh = { viewModel.refreshReceiveHistory(reset = true) },
                        onLoadMore = { viewModel.refreshReceiveHistory(reset = false) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.COIN_DETAIL,
                    arguments = listOf(navArgument("assetId") { type = NavType.StringType })
                ) { entry ->
                    val assetId = entry.arguments?.getString("assetId")
                    val asset = uiState.assets.firstOrNull { it.id == assetId }
                    CoinDetailScreen(
                        asset = asset,
                        selectedTimeframe = uiState.selectedChartTimeframe,
                        selectedCurrency = uiState.selectedChartCurrency,
                        fxRates = uiState.fxRates,
                        chartState = uiState.chartState,
                        onLoadChart = { coinGeckoId, forceRefresh ->
                            viewModel.loadChartForAsset(coinGeckoId, forceRefresh = forceRefresh)
                        },
                        onSelectTimeframe = viewModel::setChartTimeframe,
                        onSelectCurrency = viewModel::setChartCurrency,
                        onSend = { id ->
                            viewModel.selectSendAsset(id)
                            navController.navigate(Routes.SEND)
                        },
                        onReceive = { id ->
                            viewModel.selectReceiveAsset(id)
                            navController.navigate(Routes.RECEIVE)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showNavigationChrome && !isExpandedScreen) {
                    NexBottomNavBar(
                        currentRoute = currentRoute,
                        onNavigate = navigateTopLevel
                    )
                }
            }
        ) { innerPadding ->
            if (showNavigationChrome && isExpandedScreen) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    NexNavigationRail(
                        currentRoute = currentRoute,
                        onNavigate = navigateTopLevel,
                        modifier = Modifier.fillMaxHeight()
                    )
                    navContent(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                val mod = if (showNavigationChrome) {
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                } else {
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                }
                navContent(mod)
            }
        }

        if (uiState.isAppLocked) {
            BiometricLockScreen(
                errorMessage = uiState.lockAuthError,
                onUnlockClick = onUnlockBiometrics,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (infoSheetTitle != null && infoSheetBody != null) {
        ModalBottomSheet(
            onDismissRequest = {
                infoSheetTitle = null
                infoSheetBody = null
            },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = infoSheetTitle.orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = infoSheetBody.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GradientPrimaryButton(
                    text = "Understood",
                    onClick = {
                        infoSheetTitle = null
                        infoSheetBody = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
