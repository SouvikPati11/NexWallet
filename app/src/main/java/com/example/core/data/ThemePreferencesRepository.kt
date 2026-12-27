package com.example.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nexwallet_preferences"
)

interface UserPreferencesStore {
    val themeMode: Flow<ThemeMode>
    val onboardingCompleted: Flow<Boolean>
    val walletInitialized: Flow<Boolean>
    val balanceVisible: Flow<Boolean>
    val walletLabel: Flow<String>
    val biometricLockEnabled: Flow<Boolean>
    val encryptedVaultPayload: Flow<String?>
    val cachedMarketJson: Flow<String?>
    val cachedMarketTimestampMs: Flow<Long>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setWalletInitialized(initialized: Boolean, label: String? = null)
    suspend fun setBalanceVisible(visible: Boolean)
    suspend fun setBiometricLockEnabled(enabled: Boolean)
    suspend fun saveEncryptedVaultPayload(payload: String?)
    suspend fun saveMarketCache(json: String, timestampMs: Long)
}

/**
 * DataStore-backed local preferences.
 * Strictly stores non-sensitive UI preferences, cached public market prices, and AES-256-GCM vault ciphertext.
 * First launch ALWAYS defaults to ThemeMode.LIGHT.
 */
class ThemePreferencesRepository(private val context: Context) : UserPreferencesStore {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val WALLET_INITIALIZED = booleanPreferencesKey("wallet_initialized")
        val BALANCE_VISIBLE = booleanPreferencesKey("balance_visible")
        val WALLET_LABEL = stringPreferencesKey("wallet_label")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock_enabled")
        val ENCRYPTED_VAULT = stringPreferencesKey("encrypted_vault_ciphertext")
        val CACHED_MARKET_JSON = stringPreferencesKey("cached_market_json")
        val CACHED_MARKET_TS = longPreferencesKey("cached_market_timestamp_ms")
    }

    override val themeMode: Flow<ThemeMode> = context.nexPreferencesDataStore.data.map { prefs ->
        when (prefs[Keys.THEME_MODE]) {
            ThemeMode.DARK.name -> ThemeMode.DARK
            ThemeMode.SYSTEM.name -> ThemeMode.SYSTEM
            else -> ThemeMode.LIGHT // First launch MUST use Light Theme
        }
    }

    override val onboardingCompleted: Flow<Boolean> = context.nexPreferencesDataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }

    override val walletInitialized: Flow<Boolean> = context.nexPreferencesDataStore.data.map { prefs ->
        prefs[Keys.WALLET_INITIALIZED] ?: false
    }

    override val balanceVisible: Flow<Boolean> = context.nexPreferencesDataStore.data.map { prefs ->
        prefs[Keys.BALANCE_VISIBLE] ?: true
    }

    override val walletLabel: Flow<String> = context.nexPreferencesDataStore.data.map { prefs ->
        prefs[Keys.WALLET_LABEL] ?: "Main Wallet"
    }

    override val biometricLockEnabled: Flow<Boolean> = context.nexPreferencesDataStore.data.map { prefs ->
        prefs[Keys.BIOMETRIC_LOCK] ?: false
    }

    override val encryptedVaultPayload: Flow<String?> = context.nexPreferencesDataStore.data.map { prefs ->
        prefs[Keys.ENCRYPTED_VAULT]
    }

    override val cachedMarketJson: Flow<String?> = context.nexPreferencesDataStore.data.map { prefs ->
        prefs[Keys.CACHED_MARKET_JSON]
    }

    override val cachedMarketTimestampMs: Flow<Long> = context.nexPreferencesDataStore.data.map { prefs ->
        prefs[Keys.CACHED_MARKET_TS] ?: 0L
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.nexPreferencesDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        context.nexPreferencesDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    override suspend fun setWalletInitialized(initialized: Boolean, label: String?) {
        context.nexPreferencesDataStore.edit {
            it[Keys.WALLET_INITIALIZED] = initialized
            if (label != null) it[Keys.WALLET_LABEL] = label
        }
    }

    override suspend fun setBalanceVisible(visible: Boolean) {
        context.nexPreferencesDataStore.edit { it[Keys.BALANCE_VISIBLE] = visible }
    }

    override suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.nexPreferencesDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    override suspend fun saveEncryptedVaultPayload(payload: String?) {
        context.nexPreferencesDataStore.edit {
            if (payload == null) {
                it.remove(Keys.ENCRYPTED_VAULT)
            } else {
                it[Keys.ENCRYPTED_VAULT] = payload
            }
        }
    }

    override suspend fun saveMarketCache(json: String, timestampMs: Long) {
        context.nexPreferencesDataStore.edit {
            it[Keys.CACHED_MARKET_JSON] = json
            it[Keys.CACHED_MARKET_TS] = timestampMs
        }
    }
}
