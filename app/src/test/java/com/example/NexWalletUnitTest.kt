package com.example

import com.example.core.blockchain.BlockchainAdapterRegistry
import com.example.core.data.CurrencyFormatter
import com.example.core.data.DemoTestnetWalletRepository
import com.example.core.model.BlockchainNetwork
import com.example.core.model.TransactionDraft
import com.example.core.security.AddressValidator
import com.example.core.security.SecureWalletGenerator
import com.example.ui.components.QrCodeEncoder
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexWalletUnitTest {

    @Test
    fun `address validator validates all supported networks`() {
        // Bitcoin
        assertTrue(AddressValidator.isValid("bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh", BlockchainNetwork.BITCOIN))
        assertTrue(AddressValidator.isValid("tb1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh", BlockchainNetwork.BITCOIN))
        assertFalse(AddressValidator.isValid("0x71C7656EC7ab88b098defB751B7401B5f6d8976F", BlockchainNetwork.BITCOIN))

        // Ethereum & BSC
        assertTrue(AddressValidator.isValid("0x71C7656EC7ab88b098defB751B7401B5f6d8976F", BlockchainNetwork.ETHEREUM))
        assertTrue(AddressValidator.isValid("0x71C7656EC7ab88b098defB751B7401B5f6d8976F", BlockchainNetwork.BNB_SMART_CHAIN))
        assertFalse(AddressValidator.isValid("0x1234", BlockchainNetwork.ETHEREUM))

        // TRON
        assertTrue(AddressValidator.isValid("TNPeeaaFB7K9cmo4uQpcU32zGK8G1NYqeL", BlockchainNetwork.TRON))
        assertFalse(AddressValidator.isValid("bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh", BlockchainNetwork.TRON))
    }

    @Test
    fun `currency formatter applies indian numbering for inr`() {
        assertEquals("₹1,05,872.32", CurrencyFormatter.formatInr(105872.32))
        assertEquals("₹85.10", CurrencyFormatter.formatInr(85.10))
        assertEquals("\$1,248.75", CurrencyFormatter.formatUsd(1248.75))
    }

    @Test
    fun `currency formatter handles compact market metrics`() {
        assertEquals("\$1.90T", CurrencyFormatter.formatCompactUsd(1_900_000_000_000.0))
        assertEquals("\$42.50B", CurrencyFormatter.formatCompactUsd(42_500_000_000.0))
        assertEquals("19.80M BTC", CurrencyFormatter.formatCompactSupply(19_800_000.0, "BTC"))
        assertEquals("—", CurrencyFormatter.formatCompactUsd(null))
        assertEquals("—", CurrencyFormatter.formatCompactSupply(null, "BTC"))
    }

    @Test
    fun `wallet generator produces valid entropy and mnemonic phrase`() {
        val entropy16 = SecureWalletGenerator.generateEntropyBytes(16)
        assertEquals(16, entropy16.size)
        val phrase12 = SecureWalletGenerator.generateRecoveryPhrase(12)
        assertEquals(12, phrase12.size)
        assertTrue(SecureWalletGenerator.validateMnemonicPhrase(phrase12.joinToString(" ")).isValid)
        assertFalse(SecureWalletGenerator.validateMnemonicPhrase("only three words").isValid)
    }

    @Test
    fun `transaction draft never charges nexwallet service fee`() = runTest {
        val repo = DemoTestnetWalletRepository()
        val assets = repo.loadDemoWalletAssets()
        val btc = assets.first { it.id == "btc" }
        val fee = BlockchainAdapterRegistry().adapterFor(btc.network).estimateNetworkFee(
            asset = btc,
            nativeAssetPriceUsd = 90_000.0,
            nativeAssetPriceInr = 7_600_000.0
        )
        val draft = TransactionDraft(
            asset = btc,
            recipientAddress = btc.receiveAddress,
            amount = 0.01,
            networkFeeAmount = fee.feeAmount,
            networkFeeUsd = fee.feeUsd,
            networkFeeInr = fee.feeInr
        )
        assertEquals(0.0, draft.serviceFeeAmount, 0.0)
        assertEquals(0.01 + fee.feeAmount, draft.totalSendAmount, 0.0000001)
    }

    @Test
    fun `network fee fiat values stay null when live price is unavailable`() = runTest {
        val assets = DemoTestnetWalletRepository().loadDemoWalletAssets()
        val btc = assets.first { it.id == "btc" }
        val fee = BlockchainAdapterRegistry().adapterFor(btc.network).estimateNetworkFee(
            asset = btc,
            nativeAssetPriceUsd = null,
            nativeAssetPriceInr = null
        )
        assertNull(fee.feeUsd)
        assertNull(fee.feeInr)
        assertTrue(fee.feeAmount > 0.0)
    }

    @Test
    fun `repository exposes all seven required initial assets without fake prices`() = runTest {
        val assets = DemoTestnetWalletRepository().loadDemoWalletAssets()
        val ids = assets.map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf("btc", "eth", "bnb", "trx", "usdt_erc20", "usdt_bep20", "usdt_trc20")))
        assertTrue(assets.all { it.priceUsd == null && it.priceInr == null && it.change24hPercent == null })
        assertTrue(assets.all { it.sparkline7d.isEmpty() })
    }

    @Test
    fun `qr encoder creates square matrix with valid finder patterns`() {
        val matrix = QrCodeEncoder.encode("tb1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh")
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size, matrix[0].size)
        // Top-left finder corner must be dark
        assertTrue(matrix[0][0])
        assertTrue(matrix[6][6])
        assertTrue(matrix[3][3])
    }
}
