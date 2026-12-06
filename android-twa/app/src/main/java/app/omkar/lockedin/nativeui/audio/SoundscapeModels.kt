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
