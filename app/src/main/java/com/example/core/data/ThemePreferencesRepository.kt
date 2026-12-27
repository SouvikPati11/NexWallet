package com.example.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.BlockchainNetwork
import com.example.core.model.FiatCurrency
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.nexPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nexwallet_preferences"
)

data class PersistedAppPreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val fiatCurrency: FiatCurrency = FiatCurrency.DEFAULT,
    val onboardingCompleted: Boolean = false,
    val walletInitialized: Boolean = false,
    val walletLabel: String = "Main Wallet",
    val walletAddresses: Map<BlockchainNetwork, String> = emptyMap(),
    val balanceVisible: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val encryptedVaultPayload: String? = null,
    val favoriteCoinIds: Set<String> = emptySet(),
    val cachedMarketJson: String? = null,
    val cachedMarketTimestampMs: Long = 0L,
    val cachedFxJson: String? = null,
    val cachedFxTimestampMs: Long = 0L,
    val cachedChartsJson: String? = null
)

interface UserPreferencesStore {
    val preferencesFlow: Flow<PersistedAppPreferences>
    val themeMode: Flow<ThemeMode>
    val fiatCurrency: Flow<FiatCurrency>
    val onboardingCompleted: Flow<Boolean>
    val walletInitialized: Flow<Boolean>
    val balanceVisible: Flow<Boolean>
    val walletLabel: Flow<String>
    val walletAddresses: Flow<Map<BlockchainNetwork, String>>
    val biometricLockEnabled: Flow<Boolean>
    val encryptedVaultPayload: Flow<String?>
    val favoriteCoinIds: Flow<Set<String>>
    val cachedMarketJson: Flow<String?>
    val cachedMarketTimestampMs: Flow<Long>
    val cachedFxJson: Flow<String?>
    val cachedFxTimestampMs: Flow<Long>
    val cachedChartsJson: Flow<String?>

    suspend fun readInitialSnapshot(): PersistedAppPreferences = preferencesFlow.first()
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setFiatCurrency(currency: FiatCurrency)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setWalletInitialized(initialized: Boolean, label: String? = null)
    suspend fun saveWalletAddresses(addresses: Map<BlockchainNetwork, String>)
    suspend fun setBalanceVisible(visible: Boolean)
    suspend fun setBiometricLockEnabled(enabled: Boolean)
    suspend fun saveEncryptedVaultPayload(payload: String?)
    suspend fun setFavoriteCoinIds(ids: Set<String>)
    suspend fun saveMarketCache(json: String, timestampMs: Long)
    suspend fun saveFxCache(json: String, timestampMs: Long)
    suspend fun saveChartCache(json: String)
    suspend fun clearWalletSession()
}

/**
 * DataStore-backed local persistence.
 *
 * Security boundary:
 * - Stores ONLY non-secret preferences, public wallet addresses, cached public market/chart data,
 *   and the AES-256-GCM encrypted vault ciphertext produced by Android Keystore.
 * - Never stores plaintext recovery phrases or private keys.
 * - Defaults: ThemeMode.LIGHT, FiatCurrency.USD.
 */
class ThemePreferencesRepository(private val context: Context) : UserPreferencesStore {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FIAT_CURRENCY = stringPreferencesKey("fiat_currency")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val WALLET_INITIALIZED = booleanPreferencesKey("wallet_initialized")
        val BALANCE_VISIBLE = booleanPreferencesKey("balance_visible")
        val WALLET_LABEL = stringPreferencesKey("wallet_label")
        val WALLET_ADDRESSES_JSON = stringPreferencesKey("wallet_addresses_json")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock_enabled")
        val ENCRYPTED_VAULT = stringPreferencesKey("encrypted_vault_ciphertext")
        val FAVORITE_COINS = stringSetPreferencesKey("favorite_coin_ids")
        val CACHED_MARKET_JSON = stringPreferencesKey("cached_market_json")
        val CACHED_MARKET_TS = longPreferencesKey("cached_market_timestamp_ms")
        val CACHED_FX_JSON = stringPreferencesKey("cached_fx_json")
        val CACHED_FX_TS = longPreferencesKey("cached_fx_timestamp_ms")
        val CACHED_CHARTS_JSON = stringPreferencesKey("cached_charts_json")
    }

    override val preferencesFlow: Flow<PersistedAppPreferences> = context.nexPreferencesDataStore.data.map { prefs ->
        PersistedAppPreferences(
            themeMode = parseTheme(prefs[Keys.THEME_MODE]),
            fiatCurrency = FiatCurrency.fromCode(prefs[Keys.FIAT_CURRENCY]),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            walletInitialized = prefs[Keys.WALLET_INITIALIZED] ?: false,
            walletLabel = prefs[Keys.WALLET_LABEL] ?: "Main Wallet",
            walletAddresses = deserializeAddresses(prefs[Keys.WALLET_ADDRESSES_JSON]),
            balanceVisible = prefs[Keys.BALANCE_VISIBLE] ?: true,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            encryptedVaultPayload = prefs[Keys.ENCRYPTED_VAULT],
            favoriteCoinIds = prefs[Keys.FAVORITE_COINS].orEmpty(),
            cachedMarketJson = prefs[Keys.CACHED_MARKET_JSON],
            cachedMarketTimestampMs = prefs[Keys.CACHED_MARKET_TS] ?: 0L,
            cachedFxJson = prefs[Keys.CACHED_FX_JSON],
            cachedFxTimestampMs = prefs[Keys.CACHED_FX_TS] ?: 0L,
            cachedChartsJson = prefs[Keys.CACHED_CHARTS_JSON]
        )
    }

    override val themeMode: Flow<ThemeMode> = preferencesFlow.map { it.themeMode }
    override val fiatCurrency: Flow<FiatCurrency> = preferencesFlow.map { it.fiatCurrency }
    override val onboardingCompleted: Flow<Boolean> = preferencesFlow.map { it.onboardingCompleted }
    override val walletInitialized: Flow<Boolean> = preferencesFlow.map { it.walletInitialized }
    override val balanceVisible: Flow<Boolean> = preferencesFlow.map { it.balanceVisible }
    override val walletLabel: Flow<String> = preferencesFlow.map { it.walletLabel }
    override val walletAddresses: Flow<Map<BlockchainNetwork, String>> = preferencesFlow.map { it.walletAddresses }
    override val biometricLockEnabled: Flow<Boolean> = preferencesFlow.map { it.biometricLockEnabled }
    override val encryptedVaultPayload: Flow<String?> = preferencesFlow.map { it.encryptedVaultPayload }
    override val favoriteCoinIds: Flow<Set<String>> = preferencesFlow.map { it.favoriteCoinIds }
    override val cachedMarketJson: Flow<String?> = preferencesFlow.map { it.cachedMarketJson }
    override val cachedMarketTimestampMs: Flow<Long> = preferencesFlow.map { it.cachedMarketTimestampMs }
    override val cachedFxJson: Flow<String?> = preferencesFlow.map { it.cachedFxJson }
    override val cachedFxTimestampMs: Flow<Long> = preferencesFlow.map { it.cachedFxTimestampMs }
    override val cachedChartsJson: Flow<String?> = preferencesFlow.map { it.cachedChartsJson }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.nexPreferencesDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setFiatCurrency(currency: FiatCurrency) {
        context.nexPreferencesDataStore.edit { it[Keys.FIAT_CURRENCY] = currency.code }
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

    override suspend fun saveWalletAddresses(addresses: Map<BlockchainNetwork, String>) {
        val json = serializeAddresses(addresses)
        context.nexPreferencesDataStore.edit { it[Keys.WALLET_ADDRESSES_JSON] = json }
    }

    override suspend fun setBalanceVisible(visible: Boolean) {
        context.nexPreferencesDataStore.edit { it[Keys.BALANCE_VISIBLE] = visible }
    }

    override suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.nexPreferencesDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    override suspend fun saveEncryptedVaultPayload(payload: String?) {
        context.nexPreferencesDataStore.edit {
            if (payload == null) it.remove(Keys.ENCRYPTED_VAULT) else it[Keys.ENCRYPTED_VAULT] = payload
        }
    }

    override suspend fun setFavoriteCoinIds(ids: Set<String>) {
        context.nexPreferencesDataStore.edit { it[Keys.FAVORITE_COINS] = ids }
    }

    override suspend fun saveMarketCache(json: String, timestampMs: Long) {
        context.nexPreferencesDataStore.edit {
            it[Keys.CACHED_MARKET_JSON] = json
            it[Keys.CACHED_MARKET_TS] = timestampMs
        }
    }

    override suspend fun saveFxCache(json: String, timestampMs: Long) {
        context.nexPreferencesDataStore.edit {
            it[Keys.CACHED_FX_JSON] = json
            it[Keys.CACHED_FX_TS] = timestampMs
        }
    }

    override suspend fun saveChartCache(json: String) {
        context.nexPreferencesDataStore.edit { it[Keys.CACHED_CHARTS_JSON] = json }
    }

    override suspend fun clearWalletSession() {
        context.nexPreferencesDataStore.edit {
            it.remove(Keys.ENCRYPTED_VAULT)
            it.remove(Keys.WALLET_ADDRESSES_JSON)
            it[Keys.WALLET_INITIALIZED] = false
            it[Keys.WALLET_LABEL] = "Main Wallet"
        }
    }

    companion object {
        private fun parseTheme(raw: String?): ThemeMode = when (raw) {
            ThemeMode.DARK.name -> ThemeMode.DARK
            ThemeMode.SYSTEM.name -> ThemeMode.SYSTEM
            else -> ThemeMode.LIGHT
        }

        fun serializeAddresses(addresses: Map<BlockchainNetwork, String>): String {
            val obj = JSONObject()
            addresses.forEach { (network, address) ->
                if (address.isNotBlank()) obj.put(network.id, address.trim())
            }
            return obj.toString()
        }

        fun deserializeAddresses(raw: String?): Map<BlockchainNetwork, String> {
            if (raw.isNullOrBlank()) return emptyMap()
            return try {
                val obj = JSONObject(raw)
                val out = mutableMapOf<BlockchainNetwork, String>()
                BlockchainNetwork.entries.forEach { net ->
                    val addr = obj.optString(net.id, "").trim()
                    if (addr.isNotBlank()) out[net] = addr
                }
                out
            } catch (_: Exception) {
                emptyMap()
            }
        }
    }
}
