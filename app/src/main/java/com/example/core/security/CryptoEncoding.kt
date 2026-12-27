package com.example.core.security

import org.bouncycastle.crypto.digests.KeccakDigest
import org.bouncycastle.crypto.digests.RIPEMD160Digest
import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.digests.SHA512Digest
import org.bouncycastle.crypto.macs.HMac
import org.bouncycastle.crypto.params.KeyParameter
import java.math.BigInteger

/**
 * Pure cryptographic encoding & hashing helpers backed by BouncyCastle.
 * Supports Base58, Base58Check (TRON / BTC legacy), Bech32 BIP-173 (BTC SegWit),
 * EIP-55 mixed-case checksum (ETH / BSC), SHA-256, RIPEMD-160, Keccak-256, HMAC-SHA512.
 */
object CryptoEncoding {
    private const val BASE58_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
    private val BASE58_INDEX = IntArray(128) { -1 }.apply {
        BASE58_ALPHABET.forEachIndexed { idx, ch -> this[ch.code] = idx }
    }

    private const val BECH32_CHARSET = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"
    private val BECH32_GENERATORS = intArrayOf(0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3)

    fun sha256(data: ByteArray): ByteArray {
        val d = SHA256Digest()
        d.update(data, 0, data.size)
        return ByteArray(d.digestSize).also { d.doFinal(it, 0) }
    }

    fun doubleSha256(data: ByteArray): ByteArray = sha256(sha256(data))

    fun ripemd160(data: ByteArray): ByteArray {
        val d = RIPEMD160Digest()
        d.update(data, 0, data.size)
        return ByteArray(d.digestSize).also { d.doFinal(it, 0) }
    }

    fun hash160(data: ByteArray): ByteArray = ripemd160(sha256(data))

    fun keccak256(data: ByteArray): ByteArray {
        val d = KeccakDigest(256)
        d.update(data, 0, data.size)
        return ByteArray(d.digestSize).also { d.doFinal(it, 0) }
    }

    fun hmacSha512(key: ByteArray, data: ByteArray): ByteArray {
        val hmac = HMac(SHA512Digest())
        hmac.init(KeyParameter(key))
        hmac.update(data, 0, data.size)
        return ByteArray(hmac.macSize).also { hmac.doFinal(it, 0) }
    }

    fun bytesToHex(bytes: ByteArray): String {
        val chars = CharArray(bytes.size * 2)
        val hex = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }

    fun toEip55Address(raw20Bytes: ByteArray): String {
        require(raw20Bytes.size == 20) { "EVM address must be 20 bytes." }
        val lower = bytesToHex(raw20Bytes)
        val hash = bytesToHex(keccak256(lower.toByteArray(Charsets.US_ASCII)))
        val out = StringBuilder(42).append("0x")
        for (i in lower.indices) {
            val c = lower[i]
            if (c in 'a'..'f' && hash[i].digitToInt(16) >= 8) {
                out.append(c.uppercaseChar())
            } else {
                out.append(c)
            }
        }
        return out.toString()
    }

    fun encodeBase58(input: ByteArray): String {
        if (input.isEmpty()) return ""
        var zeros = 0
        while (zeros < input.size && input[zeros].toInt() == 0) zeros++
        val sb = StringBuilder()
        var value = BigInteger(1, input)
        val base = BigInteger.valueOf(58)
        while (value > BigInteger.ZERO) {
            val divRem = value.divideAndRemainder(base)
            sb.append(BASE58_ALPHABET[divRem[1].toInt()])
            value = divRem[0]
        }
        repeat(zeros) { sb.append('1') }
        return sb.reverse().toString()
    }

    fun decodeBase58(input: String): ByteArray? {
        if (input.isEmpty()) return null
        var zeros = 0
        while (zeros < input.length && input[zeros] == '1') zeros++
        var value = BigInteger.ZERO
        val base = BigInteger.valueOf(58)
        for (ch in input) {
            val idx = if (ch.code < 128) BASE58_INDEX[ch.code] else -1
            if (idx < 0) return null
            value = value.multiply(base).add(BigInteger.valueOf(idx.toLong()))
        }
        val raw = if (value == BigInteger.ZERO) ByteArray(0) else value.toByteArray()
        val trimmed = if (raw.isNotEmpty() && raw[0].toInt() == 0) raw.copyOfRange(1, raw.size) else raw
        return ByteArray(zeros) + trimmed
    }

    fun encodeBase58Check(payload: ByteArray): String {
        val checksum = doubleSha256(payload).copyOfRange(0, 4)
        return encodeBase58(payload + checksum)
    }

    fun decodeBase58Check(address: String): ByteArray? {
        val decoded = decodeBase58(address) ?: return null
        if (decoded.size < 5) return null
        val payload = decoded.copyOfRange(0, decoded.size - 4)
        val checksum = decoded.copyOfRange(decoded.size - 4, decoded.size)
        val expected = doubleSha256(payload).copyOfRange(0, 4)
        return if (checksum.contentEquals(expected)) payload else null
    }

    private fun bech32Polymod(values: IntArray): Int {
        var chk = 1
        for (v in values) {
            val b = chk ushr 25
            chk = ((chk and 0x1ffffff) shl 5) xor v
            for (i in 0..4) {
                if (((b ushr i) and 1) != 0) {
                    chk = chk xor BECH32_GENERATORS[i]
                }
            }
        }
        return chk
    }

    private fun bech32HrpExpand(hrp: String): IntArray {
        val out = IntArray(hrp.length * 2 + 1)
        for (i in hrp.indices) out[i] = hrp[i].code ushr 5
        out[hrp.length] = 0
        for (i in hrp.indices) out[hrp.length + 1 + i] = hrp[i].code and 31
        return out
    }

    private fun convertBits(data: ByteArray, fromBits: Int, toBits: Int, pad: Boolean): IntArray? {
        var acc = 0
        var bits = 0
        val out = mutableListOf<Int>()
        val maxv = (1 shl toBits) - 1
        for (b in data) {
            val value = b.toInt() and 0xFF
            if ((value ushr fromBits) != 0) return null
            acc = (acc shl fromBits) or value
            bits += fromBits
            while (bits >= toBits) {
                bits -= toBits
                out.add((acc ushr bits) and maxv)
            }
        }
        if (pad) {
            if (bits > 0) out.add((acc shl (toBits - bits)) and maxv)
        } else if (bits >= fromBits || ((acc shl (toBits - bits)) and maxv) != 0) {
            return null
        }
        return out.toIntArray()
    }

    fun encodeSegwitBech32(hrp: String, witnessVersion: Int, witnessProgram: ByteArray): String {
        val conv = convertBits(witnessProgram, 8, 5, pad = true)
            ?: error("Invalid witness program")
        val data = IntArray(conv.size + 1)
        data[0] = witnessVersion
        System.arraycopy(conv, 0, data, 1, conv.size)

        val hrpExpanded = bech32HrpExpand(hrp)
        val checksumInput = IntArray(hrpExpanded.size + data.size + 6)
        System.arraycopy(hrpExpanded, 0, checksumInput, 0, hrpExpanded.size)
        System.arraycopy(data, 0, checksumInput, hrpExpanded.size, data.size)
        val polymod = bech32Polymod(checksumInput) xor 1

        val sb = StringBuilder(hrp.length + 1 + data.size + 6)
        sb.append(hrp).append('1')
        for (v in data) sb.append(BECH32_CHARSET[v])
        for (i in 0..5) {
            sb.append(BECH32_CHARSET[(polymod ushr (5 * (5 - i))) and 31])
        }
        return sb.toString()
    }

    fun isValidBech32(input: String, expectedHrp: String): Boolean {
        val lower = input.lowercase()
        if (input != lower && input != input.uppercase()) return false
        val sep = lower.lastIndexOf('1')
        if (sep < 1 || sep + 7 > lower.length || lower.length > 90) return false
        val hrp = lower.substring(0, sep)
        if (hrp != expectedHrp) return false
        val dataPart = lower.substring(sep + 1)
        val data = IntArray(dataPart.length)
        for (i in dataPart.indices) {
            val idx = BECH32_CHARSET.indexOf(dataPart[i])
            if (idx < 0) return false
            data[i] = idx
        }
        val hrpExpanded = bech32HrpExpand(hrp)
        val combined = IntArray(hrpExpanded.size + data.size)
        System.arraycopy(hrpExpanded, 0, combined, 0, hrpExpanded.size)
        System.arraycopy(data, 0, combined, hrpExpanded.size, data.size)
        val polymod = bech32Polymod(combined)
        // Accept both Bech32 (v0 = 1) and Bech32m (v1+ = 0x2bc830a3)
        return polymod == 1 || polymod == 0x2bc830a3
    }
}
