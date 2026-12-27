package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.data.ThemePreferencesRepository
import com.example.ui.navigation.NexWalletApp
import com.example.ui.theme.NexWalletTheme
import com.example.viewmodel.NexWalletViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val preferencesRepository = ThemePreferencesRepository(applicationContext)

        setContent {
            val viewModel: NexWalletViewModel = viewModel(
                factory = NexWalletViewModel.Factory(preferencesRepository)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            NexWalletTheme(themeMode = uiState.themeMode) {
                NexWalletApp(viewModel = viewModel)
            }
        }
    }
}
