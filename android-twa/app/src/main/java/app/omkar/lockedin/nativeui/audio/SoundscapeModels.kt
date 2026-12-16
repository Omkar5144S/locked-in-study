package app.omkar.lockedin.nativeui.audio

enum class SoundscapeCategory(val label: String) {
    NOISE("Noise"),
    NATURE("Nature"),
    AMBIENT("Ambient"),
    BINAURAL("Binaural")
}

enum class SoundscapeTrack(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: SoundscapeCategory,
    val durationSeconds: Int = 8
) {
    DEEP_BROWN_NOISE(
        id = "deep_brown_noise",
        title = "Deep Brown Noise",
        subtitle = "Warm low-pass focus & sleep blanket",
        category = SoundscapeCategory.NOISE
    ),
    PINK_NOISE(
        id = "pink_noise",
        title = "Pink Noise",
        subtitle = "Balanced 1/f noise with equal energy per octave",
        category = SoundscapeCategory.NOISE
    ),
    WHITE_NOISE(
        id = "white_noise",
        title = "White Noise",
        subtitle = "Flat broadband hiss for masking sudden sounds",
        category = SoundscapeCategory.NOISE
    ),
    MONSOON_RAIN(
        id = "monsoon_rain",
        title = "Monsoon Rain",
        subtitle = "Layered rain patter & soft distant rumble",
        category = SoundscapeCategory.NATURE
    ),
    DISTANT_THUNDER(
        id = "distant_thunder",
        title = "Distant Thunder",
        subtitle = "Low rolling storm rumble several km away",
        category = SoundscapeCategory.NATURE
    ),
    CRACKLING_FIREPLACE(
        id = "crackling_fireplace",
        title = "Crackling Fireplace",
        subtitle = "Warm low-end hearth & crisp crackle bursts",
        category = SoundscapeCategory.NATURE
    ),
    FOREST_WIND(
        id = "forest_wind",
        title = "Forest Wind",
        subtitle = "Breeze through leaves with soft distant birds",
        category = SoundscapeCategory.NATURE
    ),
    OCEAN_WAVES(
        id = "ocean_waves",
        title = "Ocean Waves",
        subtitle = "Slow swells of surf rolling in and receding",
        category = SoundscapeCategory.NATURE
    ),
    NIGHT_CRICKETS(
        id = "night_crickets",
        title = "Night Crickets",
        subtitle = "Rhythmic cricket chirps on a warm study night",
        category = SoundscapeCategory.NATURE
    ),
    LOFI_STUDY_WARMTH(
        id = "lofi_study_warmth",
        title = "Lo-Fi Study Warmth",
        subtitle = "Soft ambient chord loop & subtle vinyl crackle",
        category = SoundscapeCategory.AMBIENT
    ),
    DEEP_SPACE_DRONE(
        id = "deep_space_drone",
        title = "Deep Space Drone",
        subtitle = "Detuned sub-bass drones with slow filter sweep",
        category = SoundscapeCategory.AMBIENT
    ),
    LIBRARY_AMBIENCE(
        id = "library_ambience",
        title = "Library Ambience",
        subtitle = "Quiet reading-room hush with soft page turns",
        category = SoundscapeCategory.AMBIENT
    ),
    TIBETAN_SINGING_BOWL(
        id = "tibetan_singing_bowl",
        title = "Tibetan Singing Bowl",
        subtitle = "Beating harmonic overtones from a brass bowl",
        category = SoundscapeCategory.AMBIENT
    ),
    COFFEE_SHOP_MURMUR(
        id = "coffee_shop_murmur",
        title = "Coffee Shop Murmur",
        subtitle = "Soft café chatter & gentle cup clinks",
        category = SoundscapeCategory.AMBIENT
    ),
    GAMMA_40HZ_BINAURAL(
        id = "gamma_40hz_binaural",
        title = "40Hz Gamma Binaural Focus",
        subtitle = "Clean stereo 200Hz / 240Hz carrier tone",
        category = SoundscapeCategory.BINAURAL
    );

    companion object {
        fun fromId(id: String?): SoundscapeTrack =
            entries.firstOrNull { it.id == id } ?: DEEP_BROWN_NOISE

        fun fromIndex(index: Int): SoundscapeTrack =
            entries.getOrElse(index.coerceIn(0, entries.lastIndex)) { DEEP_BROWN_NOISE }
    }
}

data class SoundscapeState(
    val activeTrack: SoundscapeTrack = SoundscapeTrack.DEEP_BROWN_NOISE,
    val isPlaying: Boolean = false,
    val volume: Float = 0.75f,
    val autoStopWithTimer: Boolean = false,
    val primaryVolume: Float = 0.85f,
    val secondaryTrack: SoundscapeTrack = SoundscapeTrack.MONSOON_RAIN,
    val secondaryEnabled: Boolean = false,
    val secondaryVolume: Float = 0.45f
)

/**
 * Pure JVM-testable dual-layer mix math, balance, clamping, and persistence snapshot helpers.
 */
object SoundscapeMixLogic {
    fun clampVolume(volume: Float): Float =
        if (volume.isFinite()) volume.coerceIn(0f, 1f) else 0f

    fun effectivePrimaryGain(state: SoundscapeState): Float =
        clampVolume(clampVolume(state.volume) * clampVolume(state.primaryVolume))

    fun effectiveSecondaryGain(state: SoundscapeState): Float =
        if (state.secondaryEnabled) {
            clampVolume(clampVolume(state.volume) * clampVolume(state.secondaryVolume))
        } else {
            0f
        }

    fun shouldSecondaryPlay(state: SoundscapeState): Boolean =
        state.isPlaying && state.secondaryEnabled

    /**
     * Crossfades primary vs secondary layer where 0f = primary only, 0.5f = both at 100%,
     * and 1f = secondary only.
     */
    fun applyBalance(state: SoundscapeState, balance: Float): SoundscapeState {
        val b = clampVolume(balance)
        val primary = clampVolume((1f - b) * 2f)
        val secondary = clampVolume(b * 2f)
        return state.copy(
            primaryVolume = primary,
            secondaryVolume = secondary,
            secondaryEnabled = true
        )
    }

    fun balanceFromState(state: SoundscapeState): Float {
        val p = clampVolume(state.primaryVolume)
        val s = clampVolume(state.secondaryVolume)
        val sum = p + s
        return if (sum <= 0.001f) 0.5f else (s / sum).coerceIn(0f, 1f)
    }

    fun formatMixSummary(state: SoundscapeState): String =
        if (state.secondaryEnabled) {
            "${state.activeTrack.title} + ${state.secondaryTrack.title}"
        } else {
            state.activeTrack.title
        }

    fun toPrefsMap(state: SoundscapeState): Map<String, Any> = mapOf(
        "activeTrack" to state.activeTrack.id,
        "volume" to clampVolume(state.volume),
        "autoStopWithTimer" to state.autoStopWithTimer,
        "primaryVolume" to clampVolume(state.primaryVolume),
        "secondaryTrack" to state.secondaryTrack.id,
        "secondaryEnabled" to state.secondaryEnabled,
        "secondaryVolume" to clampVolume(state.secondaryVolume)
    )

    fun fromPrefsMap(map: Map<String, Any?>): SoundscapeState {
        val active = SoundscapeTrack.fromId(map["activeTrack"] as? String)
        val vol = clampVolume((map["volume"] as? Number)?.toFloat() ?: 0.75f)
        val autoStop = (map["autoStopWithTimer"] as? Boolean) ?: false
        val primaryVol = clampVolume((map["primaryVolume"] as? Number)?.toFloat() ?: 0.85f)
        val secondary = SoundscapeTrack.fromId(
            (map["secondaryTrack"] as? String) ?: SoundscapeTrack.MONSOON_RAIN.id
        )
        val secondaryEnabled = (map["secondaryEnabled"] as? Boolean) ?: false
        val secondaryVol = clampVolume((map["secondaryVolume"] as? Number)?.toFloat() ?: 0.45f)
        return SoundscapeState(
            activeTrack = active,
            isPlaying = false,
            volume = vol,
            autoStopWithTimer = autoStop,
            primaryVolume = primaryVol,
            secondaryTrack = secondary,
            secondaryEnabled = secondaryEnabled,
            secondaryVolume = secondaryVol
        )
    }
}
