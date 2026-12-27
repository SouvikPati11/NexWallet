package com.example.core.security

import android.content.Context
import org.bouncycastle.crypto.digests.SHA512Digest
import org.bouncycastle.crypto.generators.PKCS5S2ParametersGenerator
import org.bouncycastle.crypto.params.KeyParameter
import java.security.SecureRandom
import java.text.Normalizer

/**
 * Authentic BIP-39 mnemonic generator, checksum validator, and PBKDF2-HMAC-SHA512 seed deriver.
 *
 * Uses the official 2048-word BIP-39 English wordlist bundled in `assets/bip39_english.txt`.
 * Recovery phrases and derived seeds are NEVER logged or transmitted over the network.
 */
object SecureWalletGenerator {

    private val secureRandom = SecureRandom()
    @Volatile
    private var cachedWordList: List<String>? = null

    fun loadWordList(context: Context): List<String> {
        cachedWordList?.let { return it }
        synchronized(this) {
            cachedWordList?.let { return it }
            val loaded = context.assets.open("bip39_english.txt").bufferedReader().useLines { lines ->
                lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
            }
            require(loaded.size == 2048) { "Invalid BIP-39 wordlist size: ${loaded.size}" }
            cachedWordList = loaded
            return loaded
        }
    }

    fun setWordListForTest(words: List<String>) {
        require(words.size == 2048) { "BIP-39 wordlist must contain exactly 2048 words." }
        cachedWordList = words
    }

    fun wordListOrNull(): List<String>? = cachedWordList

    fun generateEntropyBytes(byteCount: Int = 16): ByteArray {
        require(byteCount == 16 || byteCount == 32) { "Entropy must be 128-bit (16) or 256-bit (32) bytes." }
        return ByteArray(byteCount).also { secureRandom.nextBytes(it) }
    }

    /**
     * Generates a valid BIP-39 recovery phrase with SHA-256 checksum bits.
     */
    fun generateRecoveryPhrase(wordCount: Int = 12, wordList: List<String>? = cachedWordList): List<String> {
        require(wordCount == 12 || wordCount == 24) { "Recovery phrase must be 12 or 24 words." }
        val words = wordList ?: error("BIP-39 wordlist must be loaded before generating a recovery phrase.")
        require(words.size == 2048) { "BIP-39 wordlist must contain exactly 2048 words." }
        val entropyBytes = if (wordCount == 12) 16 else 32
        val entropy = generateEntropyBytes(entropyBytes)
        return try {
            entropyToMnemonic(entropy, words)
        } finally {
            entropy.fill(0)
        }
    }

    fun entropyToMnemonic(entropy: ByteArray, wordList: List<String>): List<String> {
        require(entropy.size == 16 || entropy.size == 32) { "Entropy must be 16 or 32 bytes." }
        require(wordList.size == 2048) { "BIP-39 wordlist must contain 2048 words." }
        val hash = CryptoEncoding.sha256(entropy)
        val entBits = entropy.size * 8
        val checksumBits = entBits / 32
        val totalBits = entBits + checksumBits

        val bitStream = BooleanArray(totalBits)
        for (i in 0 until entBits) {
            val b = entropy[i / 8].toInt() and 0xFF
            bitStream[i] = ((b ushr (7 - (i % 8))) and 1) == 1
        }
        for (i in 0 until checksumBits) {
            val b = hash[i / 8].toInt() and 0xFF
            bitStream[entBits + i] = ((b ushr (7 - (i % 8))) and 1) == 1
        }

        val wordCount = totalBits / 11
        return List(wordCount) { wIdx ->
            var value = 0
            for (b in 0 until 11) {
                value = (value shl 1) or if (bitStream[wIdx * 11 + b]) 1 else 0
            }
            wordList[value]
        }
    }

    /**
     * Validates word count, English BIP-39 dictionary membership (when loaded), and SHA-256 checksum.
     */
    fun validateMnemonicPhrase(
        rawInput: String,
        wordList: List<String>? = cachedWordList
    ): MnemonicValidationResult {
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
        val invalidSyntax = words.firstOrNull { !it.matches(Regex("^[a-z]{3,12}$")) }
        if (invalidSyntax != null) {
            return MnemonicValidationResult(
                false,
                "Each recovery word must contain only lowercase English letters."
            )
        }

        if (wordList != null && wordList.size == 2048) {
            val indexMap = wordList.withIndex().associate { it.value to it.index }
            val unknownWord = words.firstOrNull { !indexMap.containsKey(it) }
            if (unknownWord != null) {
                return MnemonicValidationResult(
                    false,
                    "One or more words are not in the standard BIP-39 English wordlist."
                )
            }

            // Verify SHA-256 checksum
            val totalBits = words.size * 11
            val checksumBits = totalBits / 33
            val entBits = totalBits - checksumBits
            val bits = BooleanArray(totalBits)
            words.forEachIndexed { wIdx, w ->
                val idx = indexMap[w]!!
                for (b in 0 until 11) {
                    bits[wIdx * 11 + b] = ((idx ushr (10 - b)) and 1) == 1
                }
            }
            val entropy = ByteArray(entBits / 8)
            for (i in 0 until entBits) {
                if (bits[i]) {
                    entropy[i / 8] = (entropy[i / 8].toInt() or (1 shl (7 - (i % 8)))).toByte()
                }
            }
            val hash = CryptoEncoding.sha256(entropy)
            entropy.fill(0)
            for (i in 0 until checksumBits) {
                val expectedBit = (((hash[i / 8].toInt() and 0xFF) ushr (7 - (i % 8))) and 1) == 1
                if (bits[entBits + i] != expectedBit) {
                    return MnemonicValidationResult(
                        false,
                        "Recovery phrase checksum is invalid. Please double-check word order and spelling."
                    )
                }
            }
        }

        return MnemonicValidationResult(true, null, words)
    }

    /**
     * Derives the 64-byte BIP-39 seed via PBKDF2-HMAC-SHA512 (2048 iterations).
     */
    fun mnemonicToSeed(words: List<String>, passphrase: String = ""): ByteArray {
        val mnemonicNormalized = Normalizer.normalize(words.joinToString(" "), Normalizer.Form.NFKD)
        val saltNormalized = Normalizer.normalize("mnemonic$passphrase", Normalizer.Form.NFKD)
        val generator = PKCS5S2ParametersGenerator(SHA512Digest())
        generator.init(
            mnemonicNormalized.toByteArray(Charsets.UTF_8),
            saltNormalized.toByteArray(Charsets.UTF_8),
            2048
        )
        return (generator.generateDerivedMacParameters(512) as KeyParameter).key
    }

    data class MnemonicValidationResult(
        val isValid: Boolean,
        val errorMessage: String?,
        val words: List<String> = emptyList()
    )
}
