package com.example.core.blockchain

import com.example.core.model.BlockchainNetwork
import com.example.core.model.CryptoAsset

data class NetworkFeeEstimate(
    val feeAmount: Double?,
    val feeSymbol: String,
    val feeFiat: Double?,
    val estimatedConfirmation: String,
    val feeBasisLabel: String,
    val serviceFeeFiat: Double = 0.0 // NexWallet ALWAYS charges zero service fee on sends
)

/**
 * Modular chain adapter interface for all supported networks (BTC, ETH, BSC, TRON, SOL).
 * Mainnet broadcasting stays gated until signing & security integration tests pass.
 */
interface ChainAdapter {
    val network: BlockchainNetwork
    fun estimateNetworkFee(
        asset: CryptoAsset,
        nativeAssetPriceFiat: Double?
    ): NetworkFeeEstimate
    fun addressExplorerUrl(address: String): String
    fun txExplorerUrl(txHash: String): String
    fun isMainnetBroadcastingEnabled(): Boolean = network.mainnetBroadcastingEnabled
}

class BitcoinChainAdapter : ChainAdapter {
    override val network = BlockchainNetwork.BITCOIN
    override fun estimateNetworkFee(asset: CryptoAsset, nativeAssetPriceFiat: Double?) =
        NetworkFeeEstimate(
            feeAmount = asset.networkFeeAssetAmount,
            feeSymbol = asset.networkFeeSymbol,
            feeFiat = asset.networkFeeAssetAmount?.let { fee -> nativeAssetPriceFiat?.let { fee * it } },
            estimatedConfirmation = "~10–30 min",
            feeBasisLabel = asset.networkFeeLabel ?: "Mempool estimate pending"
        )
    override fun addressExplorerUrl(address: String) = "${network.addressExplorerBase}$address"
    override fun txExplorerUrl(txHash: String) = "${network.txExplorerBase}$txHash"
}

class EthereumChainAdapter : ChainAdapter {
    override val network = BlockchainNetwork.ETHEREUM
    override fun estimateNetworkFee(asset: CryptoAsset, nativeAssetPriceFiat: Double?) =
        NetworkFeeEstimate(
            feeAmount = asset.networkFeeAssetAmount,
            feeSymbol = asset.networkFeeSymbol,
            feeFiat = asset.networkFeeAssetAmount?.let { fee -> nativeAssetPriceFiat?.let { fee * it } },
            estimatedConfirmation = "~15–45 sec",
            feeBasisLabel = asset.networkFeeLabel ?: "Live gas estimate pending"
        )
    override fun addressExplorerUrl(address: String) = "${network.addressExplorerBase}$address"
    override fun txExplorerUrl(txHash: String) = "${network.txExplorerBase}$txHash"
}

class BscChainAdapter : ChainAdapter {
    override val network = BlockchainNetwork.BNB_SMART_CHAIN
    override fun estimateNetworkFee(asset: CryptoAsset, nativeAssetPriceFiat: Double?) =
        NetworkFeeEstimate(
            feeAmount = asset.networkFeeAssetAmount,
            feeSymbol = asset.networkFeeSymbol,
            feeFiat = asset.networkFeeAssetAmount?.let { fee -> nativeAssetPriceFiat?.let { fee * it } },
            estimatedConfirmation = "~3–6 sec",
            feeBasisLabel = asset.networkFeeLabel ?: "Live gas estimate pending"
        )
    override fun addressExplorerUrl(address: String) = "${network.addressExplorerBase}$address"
    override fun txExplorerUrl(txHash: String) = "${network.txExplorerBase}$txHash"
}

class TronChainAdapter : ChainAdapter {
    override val network = BlockchainNetwork.TRON
    override fun estimateNetworkFee(asset: CryptoAsset, nativeAssetPriceFiat: Double?) =
        NetworkFeeEstimate(
            feeAmount = asset.networkFeeAssetAmount,
            feeSymbol = asset.networkFeeSymbol,
            feeFiat = asset.networkFeeAssetAmount?.let { fee -> nativeAssetPriceFiat?.let { fee * it } },
            estimatedConfirmation = "~3 sec",
            feeBasisLabel = asset.networkFeeLabel ?: "Bandwidth / energy estimate"
        )
    override fun addressExplorerUrl(address: String) = "${network.addressExplorerBase}$address"
    override fun txExplorerUrl(txHash: String) = "${network.txExplorerBase}$txHash"
}

class SolanaChainAdapter : ChainAdapter {
    override val network = BlockchainNetwork.SOLANA
    override fun estimateNetworkFee(asset: CryptoAsset, nativeAssetPriceFiat: Double?) =
        NetworkFeeEstimate(
            feeAmount = asset.networkFeeAssetAmount,
            feeSymbol = asset.networkFeeSymbol,
            feeFiat = asset.networkFeeAssetAmount?.let { fee -> nativeAssetPriceFiat?.let { fee * it } },
            estimatedConfirmation = "~1–3 sec",
            feeBasisLabel = asset.networkFeeLabel ?: "Base 5,000 lamports signature fee"
        )
    override fun addressExplorerUrl(address: String) = "${network.addressExplorerBase}$address"
    override fun txExplorerUrl(txHash: String) = "${network.txExplorerBase}$txHash"
}

class BlockchainAdapterRegistry(
    private val adapters: Map<BlockchainNetwork, ChainAdapter> = mapOf(
        BlockchainNetwork.BITCOIN to BitcoinChainAdapter(),
        BlockchainNetwork.ETHEREUM to EthereumChainAdapter(),
        BlockchainNetwork.BNB_SMART_CHAIN to BscChainAdapter(),
        BlockchainNetwork.TRON to TronChainAdapter(),
        BlockchainNetwork.SOLANA to SolanaChainAdapter()
    )
) {
    fun adapterFor(network: BlockchainNetwork): ChainAdapter =
        adapters[network] ?: error("No ChainAdapter registered for ${network.displayName}")

    fun supportedNetworks(): List<BlockchainNetwork> = adapters.keys.toList()
}
