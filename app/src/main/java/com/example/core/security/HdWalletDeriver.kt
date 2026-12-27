package com.example.core.security

import com.example.core.model.BlockchainNetwork
import org.bouncycastle.asn1.x9.X9ECParameters
import org.bouncycastle.crypto.ec.CustomNamedCurves
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.math.ec.FixedPointCombMultiplier
import java.math.BigInteger
import java.nio.ByteBuffer

/**
 * Real on-device HD wallet key derivation across Bitcoin, Ethereum, BNB Smart Chain, TRON, and Solana.
 *
 * Derivation paths (standard ecosystem conventions):
 * - Bitcoin (Native SegWit BIP-84): m/84'/0'/0'/0/0 -> Bech32 bc1q...
 * - Ethereum (BIP-44 secp256k1):    m/44'/60'/0'/0/0 -> EIP-55 0x...
 * - BNB Smart Chain (BIP-44 EVM):   m/44'/60'/0'/0/0 -> EIP-55 0x...
 * - TRON (BIP-44 secp256k1):        m/44'/195'/0'/0/0 -> Base58Check T... (0x41 prefix)
 * - Solana (SLIP-0010 Ed25519):     m/44'/501'/0'/0' -> Base58 32-byte Ed25519 pubkey
 *
 * Security:
 * - Strictly offline/on-device. Never logs or transmits seeds, private keys, or mnemonics.
 * - Intermediate private keys are wiped from memory arrays when derivation finishes.
 */
object HdWalletDeriver {

    private const val HARDENED = 0x80000000.toInt()
    private val SECP256K1_PARAMS: X9ECParameters = CustomNamedCurves.getByName("secp256k1")
    private val SECP256K1_N: BigInteger = SECP256K1_PARAMS.n

    fun deriveAllPublicAddresses(bip39Seed: ByteArray): Map<BlockchainNetwork, String> {
        require(bip39Seed.size == 64) { "BIP-39 seed must be 64 bytes." }
        return mapOf(
            BlockchainNetwork.BITCOIN to deriveBitcoinSegwitAddress(bip39Seed),
            BlockchainNetwork.ETHEREUM to deriveEvmAddress(bip39Seed),
            BlockchainNetwork.BNB_SMART_CHAIN to deriveEvmAddress(bip39Seed),
            BlockchainNetwork.TRON to deriveTronAddress(bip39Seed),
            BlockchainNetwork.SOLANA to deriveSolanaAddress(bip39Seed)
        )
    }

    fun deriveBitcoinSegwitAddress(seed: ByteArray): String {
        val key = deriveBip32Secp256k1(
            seed,
            intArrayOf(84 or HARDENED, 0 or HARDENED, 0 or HARDENED, 0, 0)
        )
        return try {
            val compressedPub = secp256k1PublicKey(key, compressed = true)
            val witnessProgram = CryptoEncoding.hash160(compressedPub)
            CryptoEncoding.encodeSegwitBech32("bc", 0, witnessProgram)
        } finally {
            key.fill(0)
        }
    }

    fun deriveEvmAddress(seed: ByteArray): String {
        val key = deriveBip32Secp256k1(
            seed,
            intArrayOf(44 or HARDENED, 60 or HARDENED, 0 or HARDENED, 0, 0)
        )
        return try {
            val uncompressedPub = secp256k1PublicKey(key, compressed = false)
            val pubBody = uncompressedPub.copyOfRange(1, uncompressedPub.size) // drop 0x04
            val digest = CryptoEncoding.keccak256(pubBody)
            CryptoEncoding.toEip55Address(digest.copyOfRange(12, 32))
        } finally {
            key.fill(0)
        }
    }

    fun deriveTronAddress(seed: ByteArray): String {
        val key = deriveBip32Secp256k1(
            seed,
            intArrayOf(44 or HARDENED, 195 or HARDENED, 0 or HARDENED, 0, 0)
        )
        return try {
            val uncompressedPub = secp256k1PublicKey(key, compressed = false)
            val pubBody = uncompressedPub.copyOfRange(1, uncompressedPub.size)
            val digest = CryptoEncoding.keccak256(pubBody)
            val tronPayload = ByteArray(21)
            tronPayload[0] = 0x41.toByte()
            System.arraycopy(digest, 12, tronPayload, 1, 20)
            CryptoEncoding.encodeBase58Check(tronPayload)
        } finally {
            key.fill(0)
        }
    }

    /**
     * Solana strictly uses SLIP-0010 hardened Ed25519 derivation (NOT secp256k1 / Ethereum!).
     */
    fun deriveSolanaAddress(seed: ByteArray): String {
        val privateKey32 = deriveSlip0010Ed25519(
            seed,
            intArrayOf(44 or HARDENED, 501 or HARDENED, 0 or HARDENED, 0 or HARDENED)
        )
        return try {
            val edPriv = Ed25519PrivateKeyParameters(privateKey32, 0)
            val pubBytes = edPriv.generatePublicKey().encoded // 32 bytes
            CryptoEncoding.encodeBase58(pubBytes)
        } finally {
            privateKey32.fill(0)
        }
    }

    private fun deriveBip32Secp256k1(seed: ByteArray, path: IntArray): ByteArray {
        var iBytes = CryptoEncoding.hmacSha512("Bitcoin seed".toByteArray(Charsets.US_ASCII), seed)
        var k = iBytes.copyOfRange(0, 32)
        var c = iBytes.copyOfRange(32, 64)
        iBytes.fill(0)

        for (index in path) {
            val isHardened = (index and HARDENED) != 0
            val data = if (isHardened) {
                ByteBuffer.allocate(37)
                    .put(0.toByte())
                    .put(k)
                    .putInt(index)
                    .array()
            } else {
                val compressedPub = secp256k1PublicKey(k, compressed = true)
                ByteBuffer.allocate(37)
                    .put(compressedPub)
                    .putInt(index)
                    .array()
            }
            val next = CryptoEncoding.hmacSha512(c, data)
            data.fill(0)
            val il = BigInteger(1, next.copyOfRange(0, 32))
            val kPar = BigInteger(1, k)
            require(il > BigInteger.ZERO && il < SECP256K1_N) { "Invalid BIP-32 derived key." }
            val childKey = il.add(kPar).mod(SECP256K1_N)
            require(childKey != BigInteger.ZERO) { "Zero BIP-32 child key." }

            k.fill(0)
            c.fill(0)
            k = bigIntTo32Bytes(childKey)
            c = next.copyOfRange(32, 64)
            next.fill(0)
        }
        c.fill(0)
        return k
    }

    private fun deriveSlip0010Ed25519(seed: ByteArray, path: IntArray): ByteArray {
        var iBytes = CryptoEncoding.hmacSha512("ed25519 seed".toByteArray(Charsets.US_ASCII), seed)
        var k = iBytes.copyOfRange(0, 32)
        var c = iBytes.copyOfRange(32, 64)
        iBytes.fill(0)

        for (index in path) {
            require((index and HARDENED) != 0) { "SLIP-0010 Ed25519 requires hardened indices." }
            val data = ByteBuffer.allocate(37)
                .put(0.toByte())
                .put(k)
                .putInt(index)
                .array()
            val next = CryptoEncoding.hmacSha512(c, data)
            data.fill(0)
            k.fill(0)
            c.fill(0)
            k = next.copyOfRange(0, 32)
            c = next.copyOfRange(32, 64)
            next.fill(0)
        }
        c.fill(0)
        return k
    }

    private fun secp256k1PublicKey(privateKey32: ByteArray, compressed: Boolean): ByteArray {
        val d = BigInteger(1, privateKey32)
        val point = FixedPointCombMultiplier().multiply(SECP256K1_PARAMS.g, d)
        return point.getEncoded(compressed)
    }

    private fun bigIntTo32Bytes(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        return when {
            raw.size == 32 -> raw
            raw.size > 32 -> raw.copyOfRange(raw.size - 32, raw.size)
            else -> ByteArray(32 - raw.size) + raw
        }
    }
}
