package app.omkar.lockedin.nativeui.audio

enum class SoundscapeTrack(
    val id: String,
    val title: String,
    val subtitle: String,
    val durationSeconds: Int = 8
) {
    DEEP_BROWN_NOISE(
        id = "deep_brown_noise",
        title = "Deep Brown Noise",
        subtitle = "Warm low-pass focus & sleep blanket"
    ),
    MONSOON_RAIN(
        id = "monsoon_rain",
        title = "Monsoon Rain",
        subtitle = "Layered rain patter & soft distant rumble"
    ),
    LOFI_STUDY_WARMTH(
        id = "lofi_study_warmth",
        title = "Lo-Fi Study Warmth",
        subtitle = "Soft ambient chord loop & subtle vinyl crackle"
    ),
    CRACKLING_FIREPLACE(
        id = "crackling_fireplace",
        title = "Crackling Fireplace",
        subtitle = "Warm low-end hearth & crisp crackle bursts"
    ),
    GAMMA_40HZ_BINAURAL(
        id = "gamma_40hz_binaural",
        title = "40Hz Gamma Binaural Focus",
        subtitle = "Clean stereo 200Hz / 240Hz carrier tone"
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
    val autoStopWithTimer: Boolean = false
)
