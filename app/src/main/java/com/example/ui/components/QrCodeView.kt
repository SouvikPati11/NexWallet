package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, ECC Level L, Versions 1..6)
 * producing real scannable QR codes with zero external dependencies.
 */
object QrCodeEncoder {

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val eccCodewordsPerBlock: Int,
        val numBlocks: Int,
        val alignCenters: IntArray
    )

    private val versions = listOf(
        VersionSpec(1, 21, 19, 7, 1, intArrayOf()),
        VersionSpec(2, 25, 34, 10, 1, intArrayOf(6, 18)),
        VersionSpec(3, 29, 55, 15, 1, intArrayOf(6, 22)),
        VersionSpec(4, 33, 80, 20, 1, intArrayOf(6, 26)),
        VersionSpec(5, 37, 108, 26, 1, intArrayOf(6, 30)),
        VersionSpec(6, 41, 136, 18, 2, intArrayOf(6, 34))
    )

    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) gfExp[i] = gfExp[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return gfExp[gfLog[a] + gfLog[b]]
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = gfExp[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun rsComputeEcc(data: ByteArray, eccLen: Int): ByteArray {
        val gen = rsGeneratorPoly(eccLen)
        val buffer = IntArray(data.size + eccLen)
        for (i in data.indices) buffer[i] = data[i].toInt() and 0xFF
        for (i in data.indices) {
            val coef = buffer[i]
            if (coef != 0) {
                for (j in 1 until gen.size) {
                    buffer[i + j] = buffer[i + j] xor gfMul(gen[j], coef)
                }
            }
        }
        return ByteArray(eccLen) { idx -> buffer[data.size + idx].toByte() }
    }

    fun encode(content: String): Array<BooleanArray> {
        val bytes = content.toByteArray(Charsets.UTF_8)
        val spec = versions.firstOrNull { bytes.size + 2 <= it.dataCodewords } ?: versions.last()
        val maxBytes = (spec.dataCodewords - 2).coerceAtLeast(1)
        val payload = if (bytes.size > maxBytes) bytes.copyOf(maxBytes) else bytes

        // Build bit stream: Byte mode (0100) + 8-bit length + bytes + terminator + padding
        val bits = ArrayList<Boolean>(spec.dataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add(((value shr i) and 1) == 1)
        }
        appendBits(0b0100, 4)
        appendBits(payload.size, 8)
        payload.forEach { b -> appendBits(b.toInt() and 0xFF, 8) }
        val maxBits = spec.dataCodewords * 8
        for (i in 0 until 4) if (bits.size < maxBits) bits.add(false)
        while (bits.size % 8 != 0) bits.add(false)

        val dataBytes = ByteArray(spec.dataCodewords)
        val writtenBytes = bits.size / 8
        for (i in 0 until writtenBytes) {
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or if (bits[i * 8 + b]) 1 else 0
            }
            dataBytes[i] = v.toByte()
        }
        var padToggle = true
        for (i in writtenBytes until spec.dataCodewords) {
            dataBytes[i] = (if (padToggle) 0xEC else 0x11).toByte()
            padToggle = !padToggle
        }

        // Split blocks & compute Reed-Solomon ECC
        val blockDataLen = spec.dataCodewords / spec.numBlocks
        val dataBlocks = Array(spec.numBlocks) { i ->
            dataBytes.copyOfRange(i * blockDataLen, (i + 1) * blockDataLen)
        }
        val eccBlocks = Array(spec.numBlocks) { i ->
            rsComputeEcc(dataBlocks[i], spec.eccCodewordsPerBlock)
        }

        val allCodewords = ArrayList<Byte>()
        for (i in 0 until blockDataLen) {
            for (b in 0 until spec.numBlocks) allCodewords.add(dataBlocks[b][i])
        }
        for (i in 0 until spec.eccCodewordsPerBlock) {
            for (b in 0 until spec.numBlocks) allCodewords.add(eccBlocks[b][i])
        }

        val n = spec.size
        val modules = Array(n) { BooleanArray(n) }
        val isFunction = Array(n) { BooleanArray(n) }

        fun setFunction(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until n && c in 0 until n) {
                modules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    if (r !in 0 until n || c !in 0 until n) continue
                    val inBox = dr in 0..6 && dc in 0..6
                    val dark = inBox && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 ||
                            (dr in 2..4 && dc in 2..4)
                        )
                    setFunction(r, c, dark)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, n - 7)
        drawFinder(n - 7, 0)

        // Timing patterns
        for (i in 8 until n - 8) {
            val dark = (i % 2 == 0)
            setFunction(6, i, dark)
            setFunction(i, 6, dark)
        }

        // Alignment patterns
        for (r in spec.alignCenters) {
            for (c in spec.alignCenters) {
                if ((r == 6 && c == 6) || (r == 6 && c == n - 7) || (r == n - 7 && c == 6)) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                        setFunction(r + dr, c + dc, dist != 1)
                    }
                }
            }
        }

        // Reserve format info cells
        for (i in 0..8) {
            if (!isFunction[8][i]) setFunction(8, i, false)
            if (!isFunction[i][8]) setFunction(i, 8, false)
        }
        for (i in n - 8 until n) {
            setFunction(8, i, false)
            setFunction(i, 8, false)
        }
        setFunction(n - 8, 8, true) // Dark module

        // Place data bits in zig-zag columns
        var bitIdx = 0
        val totalDataBits = allCodewords.size * 8
        var upward = true
        var col = n - 1
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until n) {
                val r = if (upward) n - 1 - step else step
                for (dc in 0..1) {
                    val c = col - dc
                    if (!isFunction[r][c]) {
                        var dark = false
                        if (bitIdx < totalDataBits) {
                            val cw = allCodewords[bitIdx / 8].toInt() and 0xFF
                            dark = ((cw shr (7 - (bitIdx % 8))) and 1) == 1
                            bitIdx++
                        }
                        // Mask pattern 0: (r + c) % 2 == 0
                        if ((r + c) % 2 == 0) dark = !dark
                        modules[r][c] = dark
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Write format info for ECC Level L (01) + Mask 0 (000) -> BCH masked value: 0x77C4
        val formatBits = 0x77C4
        for (i in 0..5) setFunction(8, i, ((formatBits shr (14 - i)) and 1) == 1)
        setFunction(8, 7, ((formatBits shr 8) and 1) == 1)
        setFunction(8, 8, ((formatBits shr 7) and 1) == 1)
        setFunction(7, 8, ((formatBits shr 6) and 1) == 1)
        for (i in 9..14) setFunction(14 - i, 8, ((formatBits shr (14 - i)) and 1) == 1)

        for (i in 0..7) setFunction(n - 1 - i, 8, ((formatBits shr (14 - i)) and 1) == 1)
        for (i in 8..14) setFunction(8, n - 15 + i, ((formatBits shr (14 - i)) and 1) == 1)

        return modules
    }
}

@Composable
fun QrCodeCard(
    data: String,
    modifier: Modifier = Modifier,
    size: Dp = 216.dp
) {
    val matrix = remember(data) { QrCodeEncoder.encode(data) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .padding(16.dp)
            .semantics { contentDescription = "Wallet address QR code" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size - 32.dp)) {
            val count = matrix.size
            if (count == 0) return@Canvas
            val cellW = this.size.width / count
            val cellH = this.size.height / count
            for (r in 0 until count) {
                for (c in 0 until count) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = Color(0xFF151827),
                            topLeft = Offset(c * cellW, r * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                    }
                }
            }
        }
    }
}
