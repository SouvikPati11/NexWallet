package com.example

import com.example.core.blockchain.BlockchainAdapterRegistry
import com.example.core.blockchain.BlockchainParsers
import com.example.core.data.CurrencyFormatter
import com.example.core.data.RealWalletAssetCatalog
import com.example.core.model.BlockchainNetwork
import com.example.core.model.FiatCurrency
import com.example.core.model.IncomingTransaction
import com.example.core.model.TransactionDraft
import com.example.core.model.TransactionStatus
import com.example.core.security.AddressValidator
import com.example.core.security.HdWalletDeriver
import com.example.core.security.SecureWalletGenerator
import com.example.ui.components.QrCodeEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NexWalletUnitTest {

    private fun loadBip39Words(): List<String> {
        val candidates = listOf(
            File("src/main/assets/bip39_english.txt"),
            File("app/src/main/assets/bip39_english.txt")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("bip39_english.txt not found from ${File(".").absolutePath}")
        return file.readLines().map { it.trim() }.filter { it.isNotEmpty() }
    }

    @Test
    fun `address validator validates all five supported networks and detects mismatches`() {
        // Bitcoin (valid Bech32)
        assertTrue(AddressValidator.isValid("bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh", BlockchainNetwork.BITCOIN))
        assertFalse(AddressValidator.isValid("0x71C7656EC7ab88b098defB751B7401B5f6d8976F", BlockchainNetwork.BITCOIN))

        // Ethereum & BSC
        assertTrue(AddressValidator.isValid("0x71C7656EC7ab88b098defB751B7401B5f6d8976F", BlockchainNetwork.ETHEREUM))
        assertTrue(AddressValidator.isValid("0x71C7656EC7ab88b098defB751B7401B5f6d8976F", BlockchainNetwork.BNB_SMART_CHAIN))
        assertFalse(AddressValidator.isValid("0x1234", BlockchainNetwork.ETHEREUM))

        // TRON (Base58Check 0x41)
        assertTrue(AddressValidator.isValid("TNPeeaaFB7K9cmo4uQpcU32zGK8G1NYqeL", BlockchainNetwork.TRON))
        assertFalse(AddressValidator.isValid("bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh", BlockchainNetwork.TRON))

        // Solana (32-byte Base58 Ed25519 public key)
        assertTrue(AddressValidator.isValid("11111111111111111111111111111111", BlockchainNetwork.SOLANA))
        assertFalse(AddressValidator.isValid("0x71C7656EC7ab88b098defB751B7401B5f6d8976F", BlockchainNetwork.SOLANA))
        assertFalse(AddressValidator.isValid("TNPeeaaFB7K9cmo4uQpcU32zGK8G1NYqeL", BlockchainNetwork.SOLANA))

        // Cross-network detection
        assertEquals(BlockchainNetwork.BITCOIN, AddressValidator.detectLikelyNetwork("bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh"))
        assertEquals(BlockchainNetwork.TRON, AddressValidator.detectLikelyNetwork("TNPeeaaFB7K9cmo4uQpcU32zGK8G1NYqeL"))
        assertEquals(BlockchainNetwork.ETHEREUM, AddressValidator.detectLikelyNetwork("0x71C7656EC7ab88b098defB751B7401B5f6d8976F"))
    }

    @Test
    fun `bip39 wordlist checksum and five chain hd derivation work deterministically`() {
        val wordList = loadBip39Words()
        assertEquals(2048, wordList.size)

        // Official BIP-39 test vector (all-zero entropy -> 12 words)
        val mnemonic = "abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon about"
        val validation = SecureWalletGenerator.validateMnemonicPhrase(mnemonic, wordList)
        assertTrue(validation.isValid)
        assertEquals(12, validation.words.size)

        // Bad checksum rejected
        val badChecksum = "abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon"
        assertFalse(SecureWalletGenerator.validateMnemonicPhrase(badChecksum, wordList).isValid)

        // Generate fresh 12-word phrase and validate
        val generated = SecureWalletGenerator.generateRecoveryPhrase(12, wordList)
        assertEquals(12, generated.size)
        assertTrue(SecureWalletGenerator.validateMnemonicPhrase(generated.joinToString(" "), wordList).isValid)

        // Deterministic HD derivation across all 5 networks
        val seed = SecureWalletGenerator.mnemonicToSeed(validation.words)
        val addresses = HdWalletDeriver.deriveAllPublicAddresses(seed)
        assertEquals(5, addresses.size)

        val btc = addresses.getValue(BlockchainNetwork.BITCOIN)
        val eth = addresses.getValue(BlockchainNetwork.ETHEREUM)
        val bsc = addresses.getValue(BlockchainNetwork.BNB_SMART_CHAIN)
        val trx = addresses.getValue(BlockchainNetwork.TRON)
        val sol = addresses.getValue(BlockchainNetwork.SOLANA)

        assertTrue(btc.startsWith("bc1q") && AddressValidator.isValid(btc, BlockchainNetwork.BITCOIN))
        assertTrue(eth.startsWith("0x") && AddressValidator.isValid(eth, BlockchainNetwork.ETHEREUM))
        assertEquals(eth, bsc)
        assertTrue(trx.startsWith("T") && AddressValidator.isValid(trx, BlockchainNetwork.TRON))
        assertTrue(AddressValidator.isValid(sol, BlockchainNetwork.SOLANA))
        assertNotEquals(eth, sol)
        assertNotEquals(trx, sol)
    }

    @Test
    fun `currency formatter supports all ten currencies with proper rounding and grouping`() {
        assertEquals(FiatCurrency.USD, FiatCurrency.DEFAULT)
        assertEquals(10, FiatCurrency.entries.size)
        assertEquals("\$1,248.75", CurrencyFormatter.formatFiat(1248.75, FiatCurrency.USD))
        assertEquals("₹1,05,872.32", CurrencyFormatter.formatFiat(105872.32, FiatCurrency.INR))
        assertEquals("€1,234.56", CurrencyFormatter.formatFiat(1234.56, FiatCurrency.EUR))
        assertEquals("£980.10", CurrencyFormatter.formatFiat(980.10, FiatCurrency.GBP))
        assertEquals("¥15,420", CurrencyFormatter.formatFiat(15420.4, FiatCurrency.JPY))
        assertEquals("AED 367.25", CurrencyFormatter.formatFiat(367.25, FiatCurrency.AED))
        assertEquals("CA\$135.50", CurrencyFormatter.formatFiat(135.50, FiatCurrency.CAD))
        assertEquals("A\$152.00", CurrencyFormatter.formatFiat(152.0, FiatCurrency.AUD))
        assertEquals("CHF 88.45", CurrencyFormatter.formatFiat(88.45, FiatCurrency.CHF))
        assertEquals("S\$134.12", CurrencyFormatter.formatFiat(134.12, FiatCurrency.SGD))

        assertEquals("\$1.90T", CurrencyFormatter.formatCompactUsd(1_900_000_000_000.0))
        assertEquals("19.80M BTC", CurrencyFormatter.formatCompactSupply(19_800_000.0, "BTC"))
        assertEquals("—", CurrencyFormatter.formatCompactUsd(null))
    }

    @Test
    fun `real catalog exposes all nine assets including solana without demo balances or fake prices`() {
        val assets = RealWalletAssetCatalog().buildAssetCatalog(emptyMap())
        val ids = assets.map { it.id }.toSet()
        assertTrue(
            ids.containsAll(
                setOf("btc", "eth", "bnb", "trx", "sol", "usdt_erc20", "usdt_bep20", "usdt_trc20", "usdt_spl")
            )
        )
        assertTrue(assets.all { it.balance == null })
        assertTrue(assets.all { it.receiveAddress.isEmpty() })
        assertTrue(assets.all { it.priceUsd == null && it.change24hPercent == null })
        assertTrue(assets.all { it.sparkline7d.isEmpty() })
    }

    @Test
    fun `chain adapters gate mainnet broadcasting and expose official explorers`() {
        val registry = BlockchainAdapterRegistry()
        val networks = registry.supportedNetworks().toSet()
        assertEquals(BlockchainNetwork.entries.toSet(), networks)
        BlockchainNetwork.entries.forEach { net ->
            val adapter = registry.adapterFor(net)
            assertFalse("${net.displayName} must stay broadcast-locked", adapter.isMainnetBroadcastingEnabled())
            assertTrue(adapter.addressExplorerUrl("sample").startsWith("https://"))
            assertTrue(adapter.txExplorerUrl("hash").startsWith("https://"))
        }
        assertTrue(registry.adapterFor(BlockchainNetwork.SOLANA).txExplorerUrl("abc").contains("solscan.io"))
    }

    @Test
    fun `transaction draft charges zero nexwallet service fee and handles nullable estimates`() {
        val btc = RealWalletAssetCatalog().buildAssetCatalog(emptyMap()).first { it.id == "btc" }
            .copy(networkFeeAssetAmount = 0.00002)
        val fee = BlockchainAdapterRegistry().adapterFor(btc.network).estimateNetworkFee(btc, 90_000.0)
        val draft = TransactionDraft(
            asset = btc,
            recipientAddress = "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
            amount = 0.01,
            currency = FiatCurrency.USD,
            networkFeeAmount = fee.feeAmount,
            networkFeeFiat = fee.feeFiat,
            assetPriceFiat = 90_000.0
        )
        assertEquals(0.0, draft.serviceFeeAmount, 0.0)
        assertEquals(0.01002, draft.totalSendAmount!!, 0.0000001)

        // Null price -> null fiat fee
        val noPriceFee = BlockchainAdapterRegistry().adapterFor(btc.network).estimateNetworkFee(btc, null)
        assertNull(noPriceFee.feeFiat)
    }

    @Test
    fun `blockchain parsers parse btc evm tron solana incoming txs and deduplicate`() {
        // BTC balance & fee
        val btcJson = """{"chain_stats":{"funded_txo_sum":150000,"spent_txo_sum":50000},"mempool_stats":{"funded_txo_sum":0,"spent_txo_sum":0}}"""
        assertEquals(0.001, BlockchainParsers.parseBitcoinBalanceBtc(btcJson)!!, 0.00000001)
        assertEquals(12.5, BlockchainParsers.parseBitcoinFeeRateSatPerVb("""{"6":12.5,"3":18.0}""")!!, 0.01)

        // BTC incoming tx
        val btcTxJson = """
            [
              {
                "txid": "btc_tx_1",
                "vin": [{"prevout": {"scriptpubkey_address": "bc1qsender"}}],
                "vout": [{"scriptpubkey_address": "bc1qwallet", "value": 250000}],
                "status": {"confirmed": true, "block_height": 800000, "block_time": 1700000000}
              }
            ]
        """.trimIndent()
        val (btcTxs, _) = BlockchainParsers.parseBitcoinIncomingTxs(btcTxJson, "bc1qwallet", 800005)
        assertEquals(1, btcTxs.size)
        assertEquals(0.0025, btcTxs[0].amount, 0.00000001)
        assertEquals(6, btcTxs[0].confirmations)
        assertEquals(TransactionStatus.CONFIRMED, btcTxs[0].status)

        // Routescan EVM native incoming tx
        val ethJson = """
            {"result":[
              {"hash":"0xtx1","from":"0xsender","to":"0xwallet","value":"1000000000000000000","timeStamp":"1700000500","isError":"0","confirmations":"12"},
              {"hash":"0xself","from":"0xwallet","to":"0xwallet","value":"500000000000000000","timeStamp":"1700000600","isError":"0","confirmations":"5"}
            ]}
        """.trimIndent()
        val ethTxs = BlockchainParsers.parseRoutescanNativeIncoming(ethJson, "0xwallet", BlockchainNetwork.ETHEREUM)
        assertEquals(1, ethTxs.size)
        assertEquals(1.0, ethTxs[0].amount, 0.000001)

        // TRON balances
        val tronBal = BlockchainParsers.parseTronBalances("""{"data":[{"balance":2500000,"trc20":[{"TR7NHqjeKQxGTCi8q8ZY4pL8otSzgjLj6t":"5000000"}]}]}""")
        assertEquals(2.5, tronBal.first, 0.0001)
        assertEquals(5.0, tronBal.second, 0.0001)

        // Solana balance & incoming tx
        assertEquals(1.5, BlockchainParsers.parseSolanaBalanceSol("""{"result":{"value":1500000000}}""")!!, 0.000001)
        val solTxJson = """
            {"result":{
              "blockTime": 1700001000,
              "meta": {"err": null, "preBalances": [2000000000, 0], "postBalances": [1499995000, 500000000]},
              "transaction": {"message": {"accountKeys": ["SenderPubkey", "MySolWallet"]}}
            }}
        """.trimIndent()
        val solTx = BlockchainParsers.parseSolanaIncomingTx(solTxJson, "sig123", "MySolWallet", 0L, false)
        assertEquals(0.5, solTx!!.amount, 0.000001)
        assertEquals("SenderPubkey", solTx.fromAddress)
        assertTrue(solTx.explorerUrl.contains("solscan.io/tx/sig123"))

        // Deduplication & newest-first sorting
        val dup = ethTxs[0]
        val sorted = BlockchainParsers.deduplicateAndSort(listOf(btcTxs[0], dup, dup, solTx))
        assertEquals(3, sorted.size)
        assertEquals(BlockchainNetwork.SOLANA, sorted[0].network)
    }

    @Test
    fun `qr encoder creates square matrix with valid finder patterns`() {
        val matrix = QrCodeEncoder.encode("bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh")
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size, matrix[0].size)
        assertTrue(matrix[0][0])
        assertTrue(matrix[6][6])
        assertTrue(matrix[3][3])
    }
}
