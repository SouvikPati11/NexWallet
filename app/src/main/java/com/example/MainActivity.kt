package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.data.ThemePreferencesRepository
import com.example.core.security.BiometricAuthManager
import com.example.core.security.BiometricAuthResult
import com.example.core.security.BiometricAvailability
import com.example.core.security.SecureWalletGenerator
import com.example.ui.navigation.NexWalletApp
import com.example.ui.theme.NexWalletTheme
import com.example.viewmodel.NexWalletViewModel

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val preferencesRepository = ThemePreferencesRepository(applicationContext)
        val biometricManager = BiometricAuthManager(applicationContext)

        setContent {
            val viewModel: NexWalletViewModel = viewModel(
                factory = NexWalletViewModel.Factory(
                    preferencesStore = preferencesRepository,
                    biometricStatusProvider = biometricManager,
                    bip39WordListProvider = { SecureWalletGenerator.loadWordList(applicationContext) }
                )
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            var autoPromptedForCurrentLock by remember { mutableStateOf(false) }

            DisposableEffect(lifecycleOwner, viewModel) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> {
                            viewModel.onAppForegrounded()
                        }
                        Lifecycle.Event.ON_STOP -> {
                            autoPromptedForCurrentLock = false
                            viewModel.onAppBackgrounded()
                        }
                        Lifecycle.Event.ON_RESUME -> {
                            viewModel.refreshBiometricAvailability()
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val launchUnlockPrompt: () -> Unit = {
                biometricManager.authenticate(
                    activity = this@MainActivity,
                    title = "Unlock NexWallet",
                    subtitle = "Verify your identity to access protected wallet screens",
                    onResult = { result -> viewModel.onBiometricAuthResult(result) }
                )
            }

            // Trigger prompt at most once automatically per lock transition (no cancellation loop).
            LaunchedEffect(uiState.isAppLocked) {
                if (uiState.isAppLocked && !autoPromptedForCurrentLock) {
                    autoPromptedForCurrentLock = true
                    if (biometricManager.checkAvailability() is BiometricAvailability.Available) {
                        launchUnlockPrompt()
                    }
                } else if (!uiState.isAppLocked) {
                    autoPromptedForCurrentLock = false
                }
            }

            val requestToggleBiometric: (Boolean) -> Unit = { enable ->
                if (enable) {
                    val availability = biometricManager.checkAvailability()
                    if (availability is BiometricAvailability.Unavailable) {
                        viewModel.setBiometricLockEnabled(true)
                    } else {
                        biometricManager.authenticate(
                            activity = this@MainActivity,
                            title = "Enable Biometric Lock",
                            subtitle = "Confirm your fingerprint, face, or screen lock",
                            onResult = { result ->
                                if (result is BiometricAuthResult.Success) {
                                    viewModel.setBiometricLockEnabled(true)
                                } else {
                                    viewModel.onBiometricAuthResult(result)
                                }
                            }
                        )
                    }
                } else {
                    val availability = biometricManager.checkAvailability()
                    if (availability is BiometricAvailability.Available) {
                        biometricManager.authenticate(
                            activity = this@MainActivity,
                            title = "Disable Biometric Lock",
                            subtitle = "Confirm your identity to turn off app lock",
                            onResult = { result ->
                                if (result is BiometricAuthResult.Success) {
                                    viewModel.setBiometricLockEnabled(false)
                                } else {
                                    viewModel.onBiometricAuthResult(result)
                                }
                            }
                        )
                    } else {
                        // Device no longer has biometrics enrolled; allow disabling lock safely.
                        viewModel.setBiometricLockEnabled(false)
                    }
                }
            }

            NexWalletTheme(themeMode = uiState.themeMode) {
                NexWalletApp(
                    viewModel = viewModel,
                    onUnlockBiometrics = launchUnlockPrompt,
                    onRequestToggleBiometric = requestToggleBiometric
                )
            }
        }
    }
}
