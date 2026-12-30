package app.omkar.lockedin.nativeui.mistake

/**
 * v3.5.39 G2: 16-bit cognitive failure mode bitmask.
 *
 * Bits 0..5 are assigned to initial JEE Main cognitive failure modes; bits 6..15
 * are reserved for future domain-specific failure modes.
 */
enum class FailureMode(
    val bit: Int,
    val wireName: String,
    val tripwireCue: String
) {
    SIGN_FLIP(
        bit = 0,
        wireName = "SIGN_FLIP",
        tripwireCue = "Check: +/- sign convention before submitting"
    ),
    UNIT_MISMATCH_CGS_SI(
        bit = 1,
        wireName = "UNIT_MISMATCH_CGS_SI",
        tripwireCue = "Check: SI vs cm/mm before plugging in"
    ),
    INVERSE_RATIO_TRAP(
        bit = 2,
        wireName = "INVERSE_RATIO_TRAP",
        tripwireCue = "Verify numerator/denominator ratio order"
    ),
    NEGATION_MISREAD(
        bit = 3,
        wireName = "NEGATION_MISREAD",
        tripwireCue = "Stem contains 'NOT'\u2014circle it first"
    ),
    BOUNDARY_CONDITION_SKIP(
        bit = 4,
        wireName = "BOUNDARY_CONDITION_SKIP",
        tripwireCue = "Test endpoint & limiting values first"
    ),
    CONCEPTUAL_GAP(
        bit = 5,
        wireName = "CONCEPTUAL_GAP",
        tripwireCue = "Recall core law & assumptions before solving"
    );

    val mask: Int get() = 1 shl bit

    init {
        require(bit in 0..15) { "FailureMode bit out of 16-bit range: $bit" }
        require(tripwireCue.length <= 48) {
            "Tripwire cue for $wireName exceeds 48 chars (${tripwireCue.length})"
        }
    }

    companion object {
        const val MAX_TRIPWIRE_CUE_LENGTH = 48
        const val MASK_16BIT = 0xFFFF

        private val byBit: Array<FailureMode?> = Array(16) { bit ->
            entries.firstOrNull { it.bit == bit }
        }

        fun fromBit(bit: Int): FailureMode? =
            if (bit in 0..15) byBit[bit] else null

        fun fromWireName(name: String): FailureMode? =
            entries.firstOrNull { it.wireName.equals(name, ignoreCase = true) }
    }
}

/**
 * Compact 16-bit mask helpers for MCQ distractors and expected question traps.
 */
object FailureModeMask {
    const val EMPTY: Int = 0
    const val ALL_16BIT: Int = FailureMode.MASK_16BIT

    fun sanitize(rawMask: Int): Int = rawMask and ALL_16BIT

    fun of(vararg modes: FailureMode): Int {
        var mask = 0
        for (mode in modes) {
            mask = mask or mode.mask
        }
        return mask and ALL_16BIT
    }

    fun contains(mask: Int, mode: FailureMode): Boolean =
        (sanitize(mask) and mode.mask) != 0

    fun containsBit(mask: Int, bit: Int): Boolean =
        bit in 0..15 && (sanitize(mask) and (1 shl bit)) != 0

    fun intersect(maskA: Int, maskB: Int): Int =
        sanitize(maskA) and sanitize(maskB)

    fun union(maskA: Int, maskB: Int): Int =
        sanitize(maskA) or sanitize(maskB)

    fun activeModes(mask: Int): List<FailureMode> {
        val clean = sanitize(mask)
        if (clean == 0) return emptyList()
        val out = ArrayList<FailureMode>(6)
        for (mode in FailureMode.entries) {
            if ((clean and mode.mask) != 0) {
                out.add(mode)
            }
        }
        return out
    }

    fun toShort(mask: Int): Short = sanitize(mask).toShort()

    fun fromShort(mask: Short): Int = mask.toInt() and ALL_16BIT
}
