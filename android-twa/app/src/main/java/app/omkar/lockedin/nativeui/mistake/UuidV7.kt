package app.omkar.lockedin.nativeui.mistake

import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicLong

/**
 * v3.5.39 G3: RFC 9562 monotonic UUIDv7 generator.
 *
 * Layout:
 * - Bits 0..47:   48-bit Unix timestamp in milliseconds
 * - Bits 48..51:  4-bit version (0b0111 = 7)
 * - Bits 52..63:  12-bit monotonic sequence counter within the same millisecond
 * - Bits 64..65:  2-bit variant (0b10)
 * - Bits 66..127: 62-bit cryptographic random payload
 *
 * Guarantees strict lexicographical sort order by generation time (including bursts
 * within a single millisecond) and zero collisions across threads.
 */
object UuidV7 {
    private val rng = SecureRandom()
    // Packs (lastTimestampMs shl 12) | (seq12 and 0x0FFF)
    private val state = AtomicLong(0L)

    private const val SEQ_MASK = 0x0FFFL
    private const val MS_MASK = 0x0000_FFFF_FFFF_FFFFL

    fun generate(nowMs: Long = System.currentTimeMillis()): String {
        val clampedNow = nowMs and MS_MASK
        val packed = nextPacked(clampedNow)
        val ts = (packed ushr 12) and MS_MASK
        val seq = packed and SEQ_MASK

        val msb = (ts shl 16) or (0x7L shl 12) or seq
        val randLow = rng.nextLong()
        val lsb = (randLow and 0x3FFF_FFFF_FFFF_FFFFL) or Long.MIN_VALUE // variant 10

        return formatUuid(msb, lsb)
    }

    private fun nextPacked(nowMs: Long): Long {
        while (true) {
            val prev = state.get()
            val prevTs = (prev ushr 12) and MS_MASK
            val prevSeq = prev and SEQ_MASK
            val next = if (nowMs > prevTs) {
                (nowMs shl 12)
            } else {
                val nextSeq = prevSeq + 1L
                if (nextSeq <= SEQ_MASK) {
                    (prevTs shl 12) or nextSeq
                } else {
                    // Counter overflow within the same ms: advance virtual ms by 1 to preserve monotonicity.
                    ((prevTs + 1L) and MS_MASK) shl 12
                }
            }
            if (state.compareAndSet(prev, next)) return next
        }
    }

    private fun formatUuid(msb: Long, lsb: Long): String {
        val hex = CharArray(36)
        writeHex(hex, 0, msb ushr 32, 8)
        hex[8] = '-'
        writeHex(hex, 9, msb ushr 16, 4)
        hex[13] = '-'
        writeHex(hex, 14, msb, 4)
        hex[18] = '-'
        writeHex(hex, 19, lsb ushr 48, 4)
        hex[23] = '-'
        writeHex(hex, 24, lsb, 12)
        return String(hex)
    }

    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    private fun writeHex(out: CharArray, offset: Int, value: Long, digits: Int) {
        var v = value
        for (i in digits - 1 downTo 0) {
            out[offset + i] = HEX_CHARS[(v and 0xFL).toInt()]
            v = v ushr 4
        }
    }
}
