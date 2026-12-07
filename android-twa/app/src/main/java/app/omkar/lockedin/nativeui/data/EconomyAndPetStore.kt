package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class AppThemeId(
    val id: String,
    val displayName: String,
    val priceCoins: Int,
    val subtitle: String
) {
    MIDNIGHT_OBSIDIAN("midnight_obsidian", "Midnight Obsidian", 0, "Default deep indigo & slate"),
    OBSIDIAN_TACTICAL("obsidian_tactical", "Obsidian Tactical", 0, "Deep tactical OLED (#090B10) & indigo"),
    E_INK_PAPER("e_ink_paper", "E-Ink Paper / Daylight", 0, "Warm paper (#F6F4EE) for bright daylight"),
    NORDIC_SLATE("nordic_slate", "Nordic Slate", 0, "Cool slate (#0D1520) & glacier cyan"),
    AMBER_TERMINAL("amber_terminal", "Amber Terminal (2 AM)", 0, "Low-blue-light #0C0907 & #FFB74D"),
    CYBER_OBSIDIAN("cyber_obsidian", "Cyber Obsidian", 0, "Electric cyan (#00F5D4) on deep obsidian"),
    MIDNIGHT_GOLD("midnight_gold", "Midnight Gold", 0, "Solar gold (#FACC15) on midnight black"),
    EMERALD_STEALTH("emerald_stealth", "Emerald Stealth", 0, "Tactical emerald (#10B981) on stealth dark"),
    AMOLED_BLACK("amoled_black", "AMOLED Pitch Black", 0, "True #000000 battery saver"),
    CYBER_EMERALD("cyber_emerald", "Cyber Emerald", 150, "Neon matrix green & dark carbon"),
    SOLAR_AMBER("solar_amber", "Solar Amber", 250, "Warm gold & obsidian bronze"),
    SAKURA_DUSK("sakura_dusk", "Sakura Dusk", 400, "Rose-violet twilight glow");

    companion object {
        fun fromId(id: String?): AppThemeId = entries.firstOrNull { it.id == id } ?: MIDNIGHT_OBSIDIAN
    }
}

enum class StudyPetId(
    val id: String,
    val displayName: String,
    val priceCoins: Int,
    val tagline: String
) {
    EMBER_FOX("ember_fox", "Ember Fox", 0, "Starter flame companion"),
    ASTRO_AXOLOTL("astro_axolotl", "Astro Axolotl", 200, "Bubbly zero-G cosmic scholar"),
    ZEN_OWL("zen_owl", "Astro Owl", 350, "Celestial night-owl guardian"),
    MECHA_CUBE("mecha_cube", "Mecha Cube", 450, "Beveled alloy focus core"),
    SPROUT_DRAGON("sprout_dragon", "Sprout Dragon", 600, "Emerald botanical guardian"),
    CYBER_CAT("cyber_cat", "Cyber Cat", 500, "Neon circuit focus partner");

    companion object {
        fun fromId(id: String?): StudyPetId = entries.firstOrNull { it.id == id } ?: EMBER_FOX
    }
}

enum class PetMood(val label: String) {
    IDLE("Chilling"),
    STUDYING("Locked In"),
    CELEBRATING("Hyped!"),
    SLEEPING("Resting")
}

enum class PetEvolutionTier(
    val minLevel: Int,
    val title: String,
    val badgeLabel: String
) {
    SPARK(1, "Spark", "Tier I"),
    FLAME(5, "Adept", "Tier II"),
    NOVA(15, "Ascended", "Tier III"),
    CELESTIAL(30, "Celestial", "MAX • Lv.30+");

    companion object {
        fun forLevel(level: Int): PetEvolutionTier = when {
            level >= 30 -> CELESTIAL
            level >= 15 -> NOVA
            level >= 5 -> FLAME
            else -> SPARK
        }
    }
}

data class EconomyState(
    val coins: Int = 50,
    val totalXp: Int = 0,
    val streakFreezes: Int = 0,
    val unlockedThemes: Set<AppThemeId> = setOf(
        AppThemeId.MIDNIGHT_OBSIDIAN,
        AppThemeId.OBSIDIAN_TACTICAL,
        AppThemeId.E_INK_PAPER,
        AppThemeId.NORDIC_SLATE,
        AppThemeId.AMBER_TERMINAL,
        AppThemeId.CYBER_OBSIDIAN,
        AppThemeId.MIDNIGHT_GOLD,
        AppThemeId.EMERALD_STEALTH,
        AppThemeId.AMOLED_BLACK
    ),
    val activeTheme: AppThemeId = AppThemeId.MIDNIGHT_OBSIDIAN,
    val unlockedPets: Set<StudyPetId> = setOf(StudyPetId.EMBER_FOX),
    val activePet: StudyPetId = StudyPetId.EMBER_FOX,
    val petXp: Int = 0,
    val petMood: PetMood = PetMood.IDLE,
    val lastFedMs: Long = 0L,
    val petCustomName: String = ""
) {
    val petLevel: Int
        get() = (1 + petXp / 100).coerceAtLeast(1)

    val petLevelProgress: Float
        get() = (petXp % 100) / 100f

    val effectivePetName: String
        get() = petCustomName.trim().ifEmpty { activePet.displayName }

    val petEvolutionTier: PetEvolutionTier
        get() = PetEvolutionTier.forLevel(petLevel)

    val hasMaxTierBadge: Boolean
        get() = petLevel >= PetEvolutionTier.CELESTIAL.minLevel
}

object EconomyAndPetStore {

    private const val PREFS_NAME = "lockedin_economy_store"
    private const val KEY_COINS = "coins"
    private const val KEY_TOTAL_XP = "total_xp"
    private const val KEY_STREAK_FREEZES = "streak_freezes"
    private const val KEY_UNLOCKED_THEMES = "unlocked_themes"
    private const val KEY_ACTIVE_THEME = "active_theme"
    private const val KEY_UNLOCKED_PETS = "unlocked_pets"
    private const val KEY_ACTIVE_PET = "active_pet"
    private const val KEY_PET_XP = "pet_xp"
    private const val KEY_LAST_FED_MS = "last_fed_ms"
    private const val KEY_PET_CUSTOM_NAME = "pet_custom_name"

    const val STREAK_FREEZE_PRICE = 100
    const val PET_TREAT_PRICE = 15

    private val _state = MutableStateFlow(EconomyState())
    val state: StateFlow<EconomyState> = _state.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    _state.value = readFromPrefs(prefs(context))
                    initialized = true
                }
            }
        }
    }

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun readFromPrefs(p: SharedPreferences): EconomyState {
        val defaultThemes = setOf(
            AppThemeId.MIDNIGHT_OBSIDIAN.id,
            AppThemeId.OBSIDIAN_TACTICAL.id,
            AppThemeId.E_INK_PAPER.id,
            AppThemeId.NORDIC_SLATE.id,
            AppThemeId.AMBER_TERMINAL.id,
            AppThemeId.CYBER_OBSIDIAN.id,
            AppThemeId.MIDNIGHT_GOLD.id,
            AppThemeId.EMERALD_STEALTH.id,
            AppThemeId.AMOLED_BLACK.id
        )
        val rawThemes = p.getStringSet(KEY_UNLOCKED_THEMES, defaultThemes) ?: defaultThemes
        val unlockedThemes = rawThemes.map { AppThemeId.fromId(it) }.toMutableSet().apply {
            add(AppThemeId.MIDNIGHT_OBSIDIAN)
            add(AppThemeId.OBSIDIAN_TACTICAL)
            add(AppThemeId.E_INK_PAPER)
            add(AppThemeId.NORDIC_SLATE)
            add(AppThemeId.AMBER_TERMINAL)
            add(AppThemeId.CYBER_OBSIDIAN)
            add(AppThemeId.MIDNIGHT_GOLD)
            add(AppThemeId.EMERALD_STEALTH)
            add(AppThemeId.AMOLED_BLACK)
        }

        val defaultPets = setOf(StudyPetId.EMBER_FOX.id)
        val rawPets = p.getStringSet(KEY_UNLOCKED_PETS, defaultPets) ?: defaultPets
        val unlockedPets = rawPets.map { StudyPetId.fromId(it) }.toMutableSet().apply {
            add(StudyPetId.EMBER_FOX)
        }

        val activeTheme = AppThemeId.fromId(p.getString(KEY_ACTIVE_THEME, AppThemeId.MIDNIGHT_OBSIDIAN.id))
            .let { if (it in unlockedThemes) it else AppThemeId.MIDNIGHT_OBSIDIAN }

        val activePet = StudyPetId.fromId(p.getString(KEY_ACTIVE_PET, StudyPetId.EMBER_FOX.id))
            .let { if (it in unlockedPets) it else StudyPetId.EMBER_FOX }

        return EconomyState(
            coins = p.getInt(KEY_COINS, 50).coerceAtLeast(0),
            totalXp = p.getInt(KEY_TOTAL_XP, 0).coerceAtLeast(0),
            streakFreezes = p.getInt(KEY_STREAK_FREEZES, 0).coerceAtLeast(0),
            unlockedThemes = unlockedThemes,
            activeTheme = activeTheme,
            unlockedPets = unlockedPets,
            activePet = activePet,
            petXp = p.getInt(KEY_PET_XP, 0).coerceAtLeast(0),
            petMood = _state.value.petMood,
            lastFedMs = p.getLong(KEY_LAST_FED_MS, 0L),
            petCustomName = p.getString(KEY_PET_CUSTOM_NAME, "") ?: ""
        )
    }

    private fun persist(context: Context, next: EconomyState) {
        _state.value = next
        prefs(context).edit()
            .putInt(KEY_COINS, next.coins)
            .putInt(KEY_TOTAL_XP, next.totalXp)
            .putInt(KEY_STREAK_FREEZES, next.streakFreezes)
            .putStringSet(KEY_UNLOCKED_THEMES, next.unlockedThemes.map { it.id }.toSet())
            .putString(KEY_ACTIVE_THEME, next.activeTheme.id)
            .putStringSet(KEY_UNLOCKED_PETS, next.unlockedPets.map { it.id }.toSet())
            .putString(KEY_ACTIVE_PET, next.activePet.id)
            .putInt(KEY_PET_XP, next.petXp)
            .putLong(KEY_LAST_FED_MS, next.lastFedMs)
            .putString(KEY_PET_CUSTOM_NAME, next.petCustomName.trim().take(24))
            .apply()
    }

    fun awardFocusCoins(context: Context, focusMinutes: Int, streakDays: Int): Int {
        init(context)
        if (focusMinutes <= 0) return 0
        val multiplier = 1.0 + (streakDays.coerceIn(0, 10) * 0.05)
        val earnedCoins = Math.round(focusMinutes * multiplier).toInt().coerceAtLeast(focusMinutes)
        val earnedXp = focusMinutes * 2
        val cur = _state.value
        val next = cur.copy(
            coins = cur.coins + earnedCoins,
            totalXp = cur.totalXp + earnedXp,
            petXp = cur.petXp + focusMinutes,
            petMood = PetMood.CELEBRATING
        )
        persist(context, next)
        return earnedCoins
    }

    fun awardSessionCompletionBonus(context: Context) {
        init(context)
        val cur = _state.value
        persist(context, cur.copy(coins = cur.coins + 10, totalXp = cur.totalXp + 20, petXp = cur.petXp + 10, petMood = PetMood.CELEBRATING))
    }

    fun awardDoubtSolved(context: Context): Int {
        init(context)
        val earnedCoins = 10
        val cur = _state.value
        val next = cur.copy(
            coins = cur.coins + earnedCoins,
            totalXp = cur.totalXp + 15,
            petXp = cur.petXp + 10
        )
        persist(context, next)
        return earnedCoins
    }

    fun setPetMood(mood: PetMood) {
        _state.value = _state.value.copy(petMood = mood)
    }

    fun feedOrCheerPet(context: Context): Pair<Boolean, String> {
        init(context)
        val cur = _state.value
        if (cur.coins < PET_TREAT_PRICE) {
            // Free cheer still boosts mood without spending coins
            _state.value = cur.copy(petMood = PetMood.CELEBRATING)
            return true to "${cur.activePet.displayName} cheered you on! (Need $PET_TREAT_PRICE coins for a treat)"
        }
        val next = cur.copy(
            coins = cur.coins - PET_TREAT_PRICE,
            petXp = cur.petXp + 25,
            totalXp = cur.totalXp + 10,
            petMood = PetMood.CELEBRATING,
            lastFedMs = System.currentTimeMillis()
        )
        persist(context, next)
        return true to "Fed ${cur.activePet.displayName}! +25 Pet XP"
    }

    fun purchaseOrSelectTheme(context: Context, themeId: AppThemeId): Pair<Boolean, String> {
        init(context)
        val cur = _state.value
        if (themeId in cur.unlockedThemes) {
            persist(context, cur.copy(activeTheme = themeId))
            return true to "Theme set to ${themeId.displayName}"
        }
        if (cur.coins < themeId.priceCoins) {
            return false to "Need ${themeId.priceCoins - cur.coins} more coins to unlock ${themeId.displayName}"
        }
        val next = cur.copy(
            coins = cur.coins - themeId.priceCoins,
            unlockedThemes = cur.unlockedThemes + themeId,
            activeTheme = themeId
        )
        persist(context, next)
        return true to "Unlocked & applied ${themeId.displayName}!"
    }

    fun purchaseOrSelectPet(context: Context, petId: StudyPetId): Pair<Boolean, String> {
        init(context)
        val cur = _state.value
        if (petId in cur.unlockedPets) {
            persist(context, cur.copy(activePet = petId, petMood = PetMood.CELEBRATING))
            return true to "${petId.displayName} is now your companion!"
        }
        if (cur.coins < petId.priceCoins) {
            return false to "Need ${petId.priceCoins - cur.coins} more coins to adopt ${petId.displayName}"
        }
        val next = cur.copy(
            coins = cur.coins - petId.priceCoins,
            unlockedPets = cur.unlockedPets + petId,
            activePet = petId,
            petMood = PetMood.CELEBRATING
        )
        persist(context, next)
        return true to "Adopted ${petId.displayName}!"
    }

    fun buyStreakFreeze(context: Context): Pair<Boolean, String> {
        init(context)
        val cur = _state.value
        if (cur.coins < STREAK_FREEZE_PRICE) {
            return false to "Need ${STREAK_FREEZE_PRICE - cur.coins} more coins for a Streak Freeze"
        }
        val next = cur.copy(
            coins = cur.coins - STREAK_FREEZE_PRICE,
            streakFreezes = cur.streakFreezes + 1
        )
        persist(context, next)
        return true to "Streak Freeze equipped! (${next.streakFreezes} active)"
    }

    fun renamePet(context: Context, newName: String): Pair<Boolean, String> {
        init(context)
        val clean = newName.trim().replace(Regex("\\s+"), " ").take(24)
        val cur = _state.value
        persist(context, cur.copy(petCustomName = clean))
        val display = clean.ifEmpty { cur.activePet.displayName }
        return true to "Companion renamed to $display!"
    }

    fun exportBackupJson(context: Context): String {
        init(context)
        val cur = _state.value
        val studyPrefs = context.applicationContext.getSharedPreferences("lockedin_native_focus", Context.MODE_PRIVATE)
        return JSONObject().apply {
            put("schema", "lockedin_backup_v1")
            put("exportedAtMs", System.currentTimeMillis())
            put("coins", cur.coins)
            put("totalXp", cur.totalXp)
            put("streakFreezes", cur.streakFreezes)
            put("activeTheme", cur.activeTheme.id)
            put("unlockedThemes", JSONArray(cur.unlockedThemes.map { it.id }))
            put("activePet", cur.activePet.id)
            put("unlockedPets", JSONArray(cur.unlockedPets.map { it.id }))
            put("petXp", cur.petXp)
            put("petCustomName", cur.petCustomName)
            put("studentName", studyPrefs.getString("student_name", "Scholar") ?: "Scholar")
            put("studentInitials", studyPrefs.getString("student_initials", "OM") ?: "OM")
            put("studentTarget", studyPrefs.getString("student_target", "Class 11 • JEE 2028") ?: "Class 11 • JEE 2028")
            put("dailyGoalHours", studyPrefs.getInt("daily_goal_hours", 4))
        }.toString(2)
    }

    fun importBackupJson(context: Context, rawJson: String): Pair<Boolean, String> {
        init(context)
        return try {
            val obj = JSONObject(rawJson.trim())
            if (obj.optString("schema") != "lockedin_backup_v1") {
                return false to "Unrecognized backup format."
            }
            val themesArr = obj.optJSONArray("unlockedThemes")
            val themes = mutableSetOf(
                AppThemeId.MIDNIGHT_OBSIDIAN,
                AppThemeId.CYBER_OBSIDIAN,
                AppThemeId.MIDNIGHT_GOLD,
                AppThemeId.EMERALD_STEALTH,
                AppThemeId.AMOLED_BLACK
            )
            if (themesArr != null) {
                for (i in 0 until themesArr.length()) {
                    themes.add(AppThemeId.fromId(themesArr.optString(i)))
                }
            }
            val petsArr = obj.optJSONArray("unlockedPets")
            val pets = mutableSetOf(StudyPetId.EMBER_FOX)
            if (petsArr != null) {
                for (i in 0 until petsArr.length()) {
                    pets.add(StudyPetId.fromId(petsArr.optString(i)))
                }
            }
            val next = _state.value.copy(
                coins = obj.optInt("coins", _state.value.coins).coerceAtLeast(0),
                totalXp = obj.optInt("totalXp", _state.value.totalXp).coerceAtLeast(0),
                streakFreezes = obj.optInt("streakFreezes", _state.value.streakFreezes).coerceAtLeast(0),
                unlockedThemes = themes,
                activeTheme = AppThemeId.fromId(obj.optString("activeTheme")).let {
                    if (it in themes) it else AppThemeId.MIDNIGHT_OBSIDIAN
                },
                unlockedPets = pets,
                activePet = StudyPetId.fromId(obj.optString("activePet")).let {
                    if (it in pets) it else StudyPetId.EMBER_FOX
                },
                petXp = obj.optInt("petXp", _state.value.petXp).coerceAtLeast(0),
                petCustomName = obj.optString("petCustomName", _state.value.petCustomName).trim().take(24)
            )
            persist(context, next)

            val studyPrefs = context.applicationContext.getSharedPreferences("lockedin_native_focus", Context.MODE_PRIVATE)
            studyPrefs.edit().apply {
                if (obj.has("studentName")) putString("student_name", obj.optString("studentName", "Scholar"))
                if (obj.has("studentInitials")) putString("student_initials", obj.optString("studentInitials", "OM"))
                if (obj.has("studentTarget")) putString("student_target", obj.optString("studentTarget", "Class 11 • JEE 2028"))
                if (obj.has("dailyGoalHours")) putInt("daily_goal_hours", obj.optInt("dailyGoalHours", 4).coerceIn(1, 16))
            }.apply()

            true to "Backup restored! (${next.coins} coins, ${next.unlockedPets.size} pets)"
        } catch (e: Exception) {
            false to "Invalid backup JSON: ${e.message ?: "Parse error"}"
        }
    }
}
