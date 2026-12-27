package com.example.core.blockchain

import com.example.core.model.BlockchainNetwork
import com.example.core.model.CryptoAsset

data class NetworkFeeEstimate(
    val feeAmount: Double,
    val feeSymbol: String,
    val feeUsd: Double?,
    val feeInr: Double?,
    val estimatedConfirmation: String,
    val serviceFeeUsd: Double = 0.0 // NexWallet always charges zero service fee on sends
)

/**
 * Modular chain adapter interface.
 * Implement this interface when adding Solana, Polygon, or other future networks.
 */
interface ChainAdapter {
    val network: BlockchainNetwork
    fun estimateNetworkFee(asset: CryptoAsset, nativeAssetPriceUsd: Double?, nativeAssetPriceInr: Double?): NetworkFeeEstimate
    fun explorerUrl(address: String): String
    fun isMainnetBroadcastingEnabled(): Boolean = false
}

class BitcoinChainAdapter : ChainAdapter {
    override val network = BlockchainNetwork.BITCOIN
    override fun estimateNetworkFee(asset: CryptoAsset, nativeAssetPriceUsd: Double?, nativeAssetPriceInr: Double?) =
        NetworkFeeEstimate(
            feeAmount = asset.networkFeeAssetAmount,
            feeSymbol = asset.networkFeeSymbol,
            feeUsd = nativeAssetPriceUsd?.let { asset.networkFeeAssetAmount * it },
            feeInr = nativeAssetPriceInr?.let { asset.networkFeeAssetAmount * it },
            estimatedConfirmation = "~10–20 min"
        )
    override fun explorerUrl(address: String) = "https://mempool.space/testnet4/address/$address"
}

class EthereumChainAdapter : ChainAdapter {
    override val network = BlockchainNetwork.ETHEREUM
    override fun estimateNetworkFee(asset: CryptoAsset, nativeAssetPriceUsd: Double?, nativeAssetPriceInr: Double?) =
        NetworkFeeEstimate(
            feeAmount = asset.networkFeeAssetAmount,
            feeSymbol = asset.networkFeeSymbol,
            feeUsd = nativeAssetPriceUsd?.let { asset.networkFeeAssetAmount * it },
            feeInr = nativeAssetPriceInr?.let { asset.networkFeeAssetAmount * it },
            estimatedConfirmation = "~15–45 sec"
        )
    override fun explorerUrl(address: String) = "https://sepolia.etherscan.io/address/$address"
}

class BscChainAdapter : ChainAdapter {
    override val network = BlockchainNetwork.BNB_SMART_CHAIN
    override fun estimateNetworkFee(asset: CryptoAsset, nativeAssetPriceUsd: Double?, nativeAssetPriceInr: Double?) =
        NetworkFeeEstimate(
            feeAmount = asset.networkFeeAssetAmount,
            feeSymbol = asset.networkFeeSymbol,
            feeUsd = nativeAssetPriceUsd?.let { asset.networkFeeAssetAmount * it },
            feeInr = nativeAssetPriceInr?.let { asset.networkFeeAssetAmount * it },
            estimatedConfirmation = "~3–6 sec"
        )
    override fun explorerUrl(address: String) = "https://testnet.bscscan.com/address/$address"
}

class TronChainAdapter : ChainAdapter {
    override val network = BlockchainNetwork.TRON
    override fun estimateNetworkFee(asset: CryptoAsset, nativeAssetPriceUsd: Double?, nativeAssetPriceInr: Double?) =
        NetworkFeeEstimate(
            feeAmount = asset.networkFeeAssetAmount,
            feeSymbol = asset.networkFeeSymbol,
            feeUsd = nativeAssetPriceUsd?.let { asset.networkFeeAssetAmount * it },
            feeInr = nativeAssetPriceInr?.let { asset.networkFeeAssetAmount * it },
            estimatedConfirmation = "~3 sec"
        )
    override fun explorerUrl(address: String) = "https://shasta.tronscan.org/#/address/$address"
}

class BlockchainAdapterRegistry(
    private val adapters: Map<BlockchainNetwork, ChainAdapter> = mapOf(
        BlockchainNetwork.BITCOIN to BitcoinChainAdapter(),
        BlockchainNetwork.ETHEREUM to EthereumChainAdapter(),
        BlockchainNetwork.BNB_SMART_CHAIN to BscChainAdapter(),
        BlockchainNetwork.TRON to TronChainAdapter()
    )
) {
    fun adapterFor(network: BlockchainNetwork): ChainAdapter =
        adapters[network] ?: error("No ChainAdapter registered for ${network.displayName}")

    fun supportedNetworks(): List<BlockchainNetwork> = adapters.keys.toList()
}
