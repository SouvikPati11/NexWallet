package com.example.core.security

import com.example.core.model.BlockchainNetwork

/**
 * Cryptographic address validator for Bitcoin, Ethereum, BNB Smart Chain, TRON, and Solana.
 * Performs real Bech32, Base58Check, EVM hex, and Solana 32-byte Ed25519 checks to prevent
 * invalid or cross-network transfers.
 */
object AddressValidator {

    private val EVM_HEX_REGEX = Regex("^0x[a-fA-F0-9]{40}$")
    private val BASE58_REGEX = Regex("^[1-9A-HJ-NP-Za-km-z]{32,44}$")

    fun isValid(address: String, network: BlockchainNetwork): Boolean {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return false
        return when (network) {
            BlockchainNetwork.BITCOIN -> isValidBitcoinAddress(trimmed)
            BlockchainNetwork.ETHEREUM,
            BlockchainNetwork.BNB_SMART_CHAIN -> EVM_HEX_REGEX.matches(trimmed)
            BlockchainNetwork.TRON -> isValidTronAddress(trimmed)
            BlockchainNetwork.SOLANA -> isValidSolanaAddress(trimmed)
        }
    }

    fun isValidBitcoinAddress(address: String): Boolean {
        if (address.lowercase().startsWith("bc1")) {
            return CryptoEncoding.isValidBech32(address, "bc")
        }
        if (address.lowercase().startsWith("tb1")) {
            return CryptoEncoding.isValidBech32(address, "tb")
        }
        val decoded = CryptoEncoding.decodeBase58Check(address) ?: return false
        if (decoded.size != 21) return false
        val version = decoded[0].toInt() and 0xFF
        // Mainnet P2PKH (0x00), P2SH (0x05), Testnet (0x6F, 0xC4)
        return version == 0x00 || version == 0x05 || version == 0x6F || version == 0xC4
    }

    fun isValidTronAddress(address: String): Boolean {
        if (!address.startsWith("T") || address.length != 34) return false
        val decoded = CryptoEncoding.decodeBase58Check(address) ?: return false
        return decoded.size == 21 && (decoded[0].toInt() and 0xFF) == 0x41
    }

    fun isValidSolanaAddress(address: String): Boolean {
        if (!BASE58_REGEX.matches(address)) return false
        val decoded = CryptoEncoding.decodeBase58(address) ?: return false
        return decoded.size == 32
    }

    /**
     * Identifies which network(s) an address looks like for helpful cross-network warnings.
     */
    fun detectLikelyNetwork(address: String): BlockchainNetwork? {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return null
        return when {
            isValidBitcoinAddress(trimmed) -> BlockchainNetwork.BITCOIN
            isValidTronAddress(trimmed) -> BlockchainNetwork.TRON
            EVM_HEX_REGEX.matches(trimmed) -> BlockchainNetwork.ETHEREUM
            isValidSolanaAddress(trimmed) -> BlockchainNetwork.SOLANA
            else -> null
        }
    }

    fun formatHint(network: BlockchainNetwork): String = when (network) {
        BlockchainNetwork.BITCOIN -> "bc1..., 1..., or 3... (Bitcoin Mainnet)"
        BlockchainNetwork.ETHEREUM -> "0x... (42 chars, ERC20)"
        BlockchainNetwork.BNB_SMART_CHAIN -> "0x... (42 chars, BEP20)"
        BlockchainNetwork.TRON -> "T... (34 chars, TRC20)"
        BlockchainNetwork.SOLANA -> "Base58 public key (32–44 chars, SPL)"
    }
}
