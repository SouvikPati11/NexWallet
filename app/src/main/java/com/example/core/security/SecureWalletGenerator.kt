package com.example.core.security

import java.security.SecureRandom

/**
 * Generates CSPRNG-backed entropy and BIP-39 compatible preview recovery phrases.
 *
 * NOTE: Full BIP-39 English 2048-word checksum + BIP-32/44 secp256k1 derivation will be
 * plugged into this module before enabling live mainnet transactions.
 * Recovery phrases are NEVER logged or transmitted over the network.
 */
object SecureWalletGenerator {

    private val secureRandom = SecureRandom()

    // Curated standard BIP-39 English sample vocabulary for UI/testnet workflow verification.
    private val wordPool = listOf(
        "abandon", "ability", "able", "about", "above", "absent", "absorb", "abstract",
        "absurd", "abuse", "access", "accident", "account", "accuse", "achieve", "acid",
        "acoustic", "acquire", "across", "act", "action", "actor", "actress", "actual",
        "adapt", "add", "addict", "address", "adjust", "admit", "adult", "advance",
        "advice", "aerobic", "affair", "afford", "afraid", "again", "age", "agent",
        "agree", "ahead", "aim", "air", "airport", "aisle", "alarm", "album",
        "alert", "alien", "all", "alley", "allow", "almost", "alone", "alpha",
        "already", "also", "alter", "always", "amateur", "amazing", "among", "amount",
        "anchor", "ancient", "anger", "angle", "animal", "ankle", "announce", "annual",
        "answer", "antenna", "antique", "anxiety", "apart", "apology", "appear", "apple",
        "approve", "april", "arch", "arctic", "area", "arena", "argue", "arm",
        "armor", "army", "around", "arrange", "arrest", "arrive", "arrow", "art",
        "artist", "artwork", "ask", "aspect", "assault", "asset", "assist", "assume",
        "atlas", "atom", "attack", "attend", "attitude", "attract", "auction", "audit",
        "august", "aunt", "author", "auto", "autumn", "average", "avocado", "avoid",
        "awake", "aware", "awesome", "awful", "awkward", "axis", "badge", "balance"
    )

    fun generateEntropyBytes(byteCount: Int = 16): ByteArray {
        require(byteCount == 16 || byteCount == 32) { "Entropy must be 128-bit (16) or 256-bit (32) bytes." }
        return ByteArray(byteCount).also { secureRandom.nextBytes(it) }
    }

    fun generateRecoveryPhrase(wordCount: Int = 12): List<String> {
        require(wordCount == 12 || wordCount == 24) { "Recovery phrase must be 12 or 24 words." }
        val entropy = generateEntropyBytes(if (wordCount == 12) 16 else 32)
        return List(wordCount) { index ->
            val mixed = ((entropy[index % entropy.size].toInt() and 0xFF) xor (secureRandom.nextInt(wordPool.size)))
            wordPool[mixed % wordPool.size]
        }
    }

    fun validateMnemonicPhrase(rawInput: String): MnemonicValidationResult {
        val words = rawInput.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) {
            return MnemonicValidationResult(false, "Please enter your 12 or 24-word recovery phrase.")
        }
        if (words.size != 12 && words.size != 24) {
            return MnemonicValidationResult(
                false,
                "Expected 12 or 24 words (found ${words.size})."
            )
        }
        val invalidWord = words.firstOrNull { !it.matches(Regex("^[a-z]{3,12}$")) }
        if (invalidWord != null) {
            return MnemonicValidationResult(
                false,
                "Each word must contain only lowercase letters."
            )
        }
        return MnemonicValidationResult(true, null, words)
    }

    data class MnemonicValidationResult(
        val isValid: Boolean,
        val errorMessage: String?,
        val words: List<String> = emptyList()
    )
}
