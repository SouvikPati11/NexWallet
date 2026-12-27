package com.example.core.security

import com.example.core.model.BlockchainNetwork

/**
 * Format validator for recipient addresses across supported blockchains.
 * Performs network-specific structural checks before allowing transaction review.
 */
object AddressValidator {

    private val BTC_BECH32_REGEX = Regex("^(bc1|tb1)[a-zA-HJ-NP-Z0-9]{25,87}$")
    private val BTC_LEGACY_REGEX = Regex("^[13mn2][a-km-zA-HJ-NP-Z1-9]{25,34}$")
    private val EVM_HEX_REGEX = Regex("^0x[a-fA-F0-9]{40}$")
    private val TRON_BASE58_REGEX = Regex("^T[a-km-zA-HJ-NP-Z1-9]{33}$")

    fun isValid(address: String, network: BlockchainNetwork): Boolean {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return false
        return when (network) {
            BlockchainNetwork.BITCOIN ->
                BTC_BECH32_REGEX.matches(trimmed) || BTC_LEGACY_REGEX.matches(trimmed)
            BlockchainNetwork.ETHEREUM,
            BlockchainNetwork.BNB_SMART_CHAIN ->
                EVM_HEX_REGEX.matches(trimmed)
            BlockchainNetwork.TRON ->
                TRON_BASE58_REGEX.matches(trimmed)
        }
    }

    fun formatHint(network: BlockchainNetwork): String = when (network) {
        BlockchainNetwork.BITCOIN -> "bc1... or tb1... (Bitcoin)"
        BlockchainNetwork.ETHEREUM -> "0x... (42 chars, ERC20)"
        BlockchainNetwork.BNB_SMART_CHAIN -> "0x... (42 chars, BEP20)"
        BlockchainNetwork.TRON -> "T... (34 chars, TRC20)"
    }
}
