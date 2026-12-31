package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.core.content.edit
import android.content.SharedPreferences
import app.omkar.lockedin.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import app.omkar.lockedin.Application
import app.omkar.lockedin.data.db.EconomyLedgerEntryEntity
import app.omkar.lockedin.nativeui.sync.EconomyLedgerEntry
import app.omkar.lockedin.nativeui.sync.EconomyLedgerLogic
import app.omkar.lockedin.nativeui.sync.HlcNodeIdProvider
import app.omkar.lockedin.nativeui.sync.HybridLogicalClock
import org.json.JSONArray
import org.json.JSONObject

enum class AppThemeId(
    val id: String,
    val displayName: String,
    val priceCoins: Int,
    val subtitle: String
) {
    OBSIDIAN_TEAL("obsidian_teal", "Obsidian Teal", 0, "Default dark obsidian, teal & warm amber"),
    WARM_EMBER("warm_ember", "Warm Ember", 0, "Deep espresso, ember orange & gold"),
    VIOLET_FOCUS("violet_focus", "Violet Focus", 0, "Deep plum, violet & magenta"),
    DAYBREAK_PAPER("daybreak_paper", "Daybreak Paper", 0, "Warm ivory paper, indigo & forest"),
    CLEAN_SLATE("clean_slate", "Clean Slate", 0, "Crisp minimal white, blue & orange"),
    MIDNIGHT_OBSIDIAN("midnight_obsidian", "Midnight Obsidian", 0, "Default deep indigo & slate"),
    OBSIDIAN_TACTICAL("obsidian_tactical", "Obsidian Tactical", 0, "Deep tactical OLED (#090B10) & indigo"),
    E_INK_PAPER("e_ink_paper", "E-Ink Paper / Daylight", 0, "Warm paper (#F6F4EE) for bright daylight"),
    NORDIC_SLATE("nordic_slate", "Nordic Slate", 0, "Slate blue (#0F172A), sky & violet"),
    AMBER_TERMINAL("amber_terminal", "Amber Terminal (2 AM)", 0, "Low-blue-light #0C0907 & #FFB74D"),
    CYBER_OBSIDIAN("cyber_obsidian", "Cyber Obsidian", 0, "Electric cyan (#00F5D4) on deep obsidian"),
    MIDNIGHT_GOLD("midnight_gold", "Midnight Gold", 0, "Solar gold (#FACC15) on midnight black"),
    EMERALD_STEALTH("emerald_stealth", "Emerald Stealth", 0, "Tactical emerald (#10B981) on stealth dark"),
    AMOLED_BLACK("amoled_black", "AMOLED Pitch Black", 0, "True #000000 battery saver"),
    CYBER_EMERALD("cyber_emerald", "Cyber Emerald", 150, "Neon matrix green & dark carbon"),
    SOLAR_AMBER("solar_amber", "Solar Amber", 250, "Warm gold & obsidian bronze"),
    SAKURA_DUSK("sakura_dusk", "Sakura Dusk", 400, "Rose-violet twilight glow"),
    AURORA_PRISM("aurora_prism", "Aurora Prism (v3)", 0, "Electric aurora cyan & violet on deep space"),
    PRISM_DAYLIGHT("prism_daylight", "Prism Daylight (v3)", 0, "Crisp daylight paper with cobalt & teal"),
    DEEP_NEBULA("deep_nebula", "Deep Nebula (v3)", 0, "Nebula violet & rose on midnight slate");

    companion object {
        /** W2 curated 6-theme palette shown in Settings → Appearance. */
        val PREMIUM_THEMES: List<AppThemeId> = listOf(
            OBSIDIAN_TEAL,
            WARM_EMBER,
            NORDIC_SLATE,
            VIOLET_FOCUS,
            DAYBREAK_PAPER,
            CLEAN_SLATE
        )

        fun fromId(id: String?): AppThemeId = entries.firstOrNull { it.id == id } ?: OBSIDIAN_TEAL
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
    SLEEPING("Resting"),
    SAD("Down"),
    EXCITED("Excited!"),
    THINKING("Thinking…"),
    PROUD("Proud")
}

enum class PetEvolutionTier(
    val id: String,
    val minLevel: Int,
    val title: String,
    val badgeLabel: String
) {
    SPARK("spark", 1, "Common", "Tier I"),
    FLAME("flame", 5, "Adept", "Tier II"),
    NOVA("nova", 15, "Epic", "Tier III"),
    CELESTIAL("celestial", 30, "Celestial", "MAX • Lv.30+");

    companion object {
        fun forLevel(level: Int): PetEvolutionTier = when {
            level >= 30 -> CELESTIAL
            level >= 15 -> NOVA
            level >= 5 -> FLAME
            else -> SPARK
        }

        fun fromId(id: String?): PetEvolutionTier = entries.firstOrNull { it.id == id } ?: SPARK
    }
}

enum class PetAccessoryCategory { HAT, GLASSES, SCARF, BOW, COLLAR }

/**
 * Equippable companion wardrobe items. Unlock by coins or tier; persist the equipped set so the
 * pet keeps its look across launches. Rendered as simple procedural shapes in the Canvas draw
 * pass — no sprites or image assets.
 */
enum class PetAccessory(
    val id: String,
    val displayName: String,
    val priceCoins: Int,
    val minLevel: Int,
    val category: PetAccessoryCategory,
    val accent: Int
) {
    CAT_EYES("cat_eyes", "Cat-Eye Glasses", 40, 1, PetAccessoryCategory.GLASSES, 0xFFF59E0B.toInt()),
    BERET("beret", "Artist Beret", 60, 3, PetAccessoryCategory.HAT, 0xFFEF4444.toInt()),
    BOWTIE("bowtie", "Bow Tie", 30, 1, PetAccessoryCategory.BOW, 0xFF10B981.toInt()),
    SCARF("scarf", "Winter Scarf", 50, 5, PetAccessoryCategory.SCARF, 0xFF3B82F6.toInt()),
    CROWN("crown", "Petite Crown", 120, 15, PetAccessoryCategory.HAT, 0xFFFACC15.toInt()),
    HEADPHONES("headphones", "Studio Headphones", 90, 5, PetAccessoryCategory.COLLAR, 0xFF6366F1.toInt());

    companion object {
        fun fromId(id: String?): PetAccessory = entries.firstOrNull { it.id == id } ?: CAT_EYES
    }
}

data class EconomyState(
    val coins: Int = 50,
    val totalXp: Int = 0,
    val streakFreezes: Int = 0,
    val unlockedThemes: Set<AppThemeId> = setOf(
        AppThemeId.OBSIDIAN_TEAL,
        AppThemeId.WARM_EMBER,
        AppThemeId.VIOLET_FOCUS,
        AppThemeId.DAYBREAK_PAPER,
        AppThemeId.CLEAN_SLATE,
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
    val activeTheme: AppThemeId = AppThemeId.OBSIDIAN_TEAL,
    val unlockedPets: Set<StudyPetId> = setOf(StudyPetId.EMBER_FOX),
    val activePet: StudyPetId = StudyPetId.EMBER_FOX,
    val unlockedAccessories: Set<PetAccessory> = emptySet(),
    val equippedAccessories: Set<PetAccessory> = emptySet(),
    val lastEvolvedTier: PetEvolutionTier = PetEvolutionTier.SPARK,
    val petXp: Int = 0,
    val petMoodRaw: PetMood = PetMood.IDLE,
    val petCelebratingSinceMs: Long = 0L,
    val lastFedMs: Long = 0L,
    val petCustomName: String = "",
    val isAdminUnlimited: Boolean = false,
    val updatedAtMs: Long = 0L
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

    /** CELEBRATING mood times out to IDLE so a single award doesn't leave the pet "Hyped!" forever. */
    val petMood: PetMood
        get() = if (
            petMoodRaw == PetMood.CELEBRATING &&
            System.currentTimeMillis() - petCelebratingSinceMs > EconomyAndPetStore.PET_CELEBRATE_RESET_MS
        ) {
            PetMood.IDLE
        } else {
            petMoodRaw
        }
}

/**
 * Atomic, observable balance owner. Every economy mutation goes through this single ledger so the
 * header pill, store sheet, pet card and JSON backup all read the same [StateFlow] snapshot.
 *
 * Persistence is synchronous: [onPersist] runs inside the same lock right after the value is
 * published, before the award/purchase call returns, so coins cannot be lost if the process is
 * killed immediately afterwards.
 */
class EconomyLedger(
    initialState: EconomyState,
    private val onPersist: (EconomyState) -> Unit = {}
) {
    private val lock = Any()
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<EconomyState> = _state.asStateFlow()
    private var mutationEpoch: Long = 0L

    /** Monotonic epoch incremented on every committed mutation; guards async cold-start hydration. */
    fun currentMutationEpoch(): Long = synchronized(lock) { mutationEpoch }

    @Volatile
    private var hlcClock: HybridLogicalClock = HybridLogicalClock("economy0")

    @Volatile
    private var onLedgerEntry: ((EconomyLedgerEntry) -> Unit)? = null

    fun attachLedgerSink(
        clock: HybridLogicalClock = hlcClock,
        sink: ((EconomyLedgerEntry) -> Unit)?
    ) {
        synchronized(lock) {
            hlcClock = clock
            onLedgerEntry = sink
        }
    }

    val value: EconomyState
        get() = _state.value

    private fun emitDeltaIfChanged(previous: EconomyState, next: EconomyState, reason: String) {
        val callback = onLedgerEntry ?: return
        val entry = EconomyLedgerLogic.createDeltaEntry(
            deltaCoins = next.coins - previous.coins,
            deltaTotalXp = next.totalXp - previous.totalXp,
            deltaPetXp = next.petXp - previous.petXp,
            deltaStreakFreezes = next.streakFreezes - previous.streakFreezes,
            reason = reason,
            clock = hlcClock
        ) ?: return
        callback(entry)
    }

    /** Replace the ledger contents during cold start/import without re-persisting stale data. */
    fun replace(initialState: EconomyState) {
        synchronized(lock) {
            _state.value = initialState
        }
    }

    /**
     * Atomically applies a cold-start hydration result only if no mutation occurred since
     * [expectedEpoch] was captured. Returns `false` when discarded due to a concurrent mutation.
     */
    fun replaceIfEpochUnchanged(
        expectedEpoch: Long,
        transform: (EconomyState) -> EconomyState
    ): Boolean = synchronized(lock) {
        if (mutationEpoch != expectedEpoch) return false
        val next = transform(_state.value)
        _state.value = next
        onPersist(next)
        true
    }

    /** Resets the epoch counter (tests only). */
    internal fun resetEpochForTest() {
        synchronized(lock) {
            mutationEpoch = 0L
        }
    }

    /** Cloud restore: persist + emit WITHOUT restamping, so [EconomyState.updatedAtMs] stays the cloud value. */
    fun replaceFromSync(nextState: EconomyState) {
        synchronized(lock) {
            if (nextState != _state.value) {
                mutationEpoch++
                _state.value = nextState
                onPersist(nextState)
            }
        }
    }

    /**
     * True when [rawNext] differs from [current] in any progress-relevant field. Mood-only
     * changes (pet mood / celebrating-since, plus the stamp itself) are excluded: they persist
     * and emit, but must NOT bump [EconomyState.updatedAtMs] — on a fresh device a mere
     * app-open mood flip would otherwise look newer than cloud progress and block restore
     * (v2.0.8 follow-up FIX A). Everything else, including the admin-unlimited toggle, counts
     * as progress-relevant and stamps (harmless: the flag is excluded from the sync payload).
     */
    private fun isProgressRelevantChange(current: EconomyState, rawNext: EconomyState): Boolean {
        if (rawNext == current) return false
        fun normalized(s: EconomyState): EconomyState = s.copy(
            petMoodRaw = PetMood.IDLE,
            petCelebratingSinceMs = 0L,
            updatedAtMs = 0L
        )
        return normalized(current) != normalized(rawNext)
    }

    private fun stampedIfProgressRelevant(current: EconomyState, rawNext: EconomyState): EconomyState =
        if (isProgressRelevantChange(current, rawNext)) {
            rawNext.copy(updatedAtMs = maxOf(System.currentTimeMillis(), rawNext.updatedAtMs))
        } else {
            rawNext
        }

    fun update(transform: (EconomyState) -> EconomyState): EconomyState =
        synchronized(lock) {
            val previous = _state.value
            val rawNext = transform(previous)
            val next = stampedIfProgressRelevant(previous, rawNext)
            if (next != previous) {
                mutationEpoch++
                _state.value = next
                onPersist(next)
                emitDeltaIfChanged(previous, next, "ECONOMY_UPDATE")
            }
            next
        }

    fun <R> updateWithResult(transform: (EconomyState) -> Pair<EconomyState, R>): R =
        synchronized(lock) {
            val previous = _state.value
            val (rawNext, result) = transform(previous)
            // Local progress-relevant mutations stamp updatedAtMs so progress sync can do
            // last-write-wins by time; mood-only changes persist/emit without stamping.
            val next = stampedIfProgressRelevant(previous, rawNext)
            if (next != previous) {
                mutationEpoch++
                _state.value = next
                onPersist(next)
                emitDeltaIfChanged(previous, next, "ECONOMY_UPDATE")
            }
            // Callers that captured `rawNext` in their result keep their field values; the
            // stamped copy only differs in updatedAtMs, which results do not depend on.
            result
        }
}

data class FocusCoinAward(
    val coins: Int,
    val totalXp: Int,
    val petXp: Int
) {
    companion object {
        val NONE = FocusCoinAward(coins = 0, totalXp = 0, petXp = 0)
    }
}

/**
 * Pure economy rules shared by the runtime store, focus-session awards and unit tests.
 */
object EconomyLogic {
    const val MIN_PARTIAL_SESSION_MINUTES = 5
    const val COMPLETION_BONUS_COINS = 10
    const val COMPLETION_BONUS_XP = 20
    const val COMPLETION_BONUS_PET_XP = 10

    fun focusCoinAward(focusMinutes: Int, streakDays: Int): FocusCoinAward {
        if (focusMinutes <= 0) return FocusCoinAward.NONE
        val multiplier = 1.0 + (streakDays.coerceIn(0, 10) * 0.05)
        val coins = Math.round(focusMinutes * multiplier).toInt().coerceAtLeast(focusMinutes)
        return FocusCoinAward(
            coins = coins,
            totalXp = focusMinutes * 2,
            petXp = focusMinutes
        )
    }

    fun applyFocusAward(state: EconomyState, award: FocusCoinAward, nowMs: Long = System.currentTimeMillis()): EconomyState =
        if (award.coins <= 0 && award.totalXp <= 0 && award.petXp <= 0) {
            state
        } else {
            state.copy(
                coins = state.coins + award.coins,
                totalXp = state.totalXp + award.totalXp,
                petXp = state.petXp + award.petXp,
                petMoodRaw = PetMood.CELEBRATING,
                petCelebratingSinceMs = nowMs
            )
        }

    fun applyCompletionBonus(state: EconomyState, nowMs: Long = System.currentTimeMillis()): EconomyState = state.copy(
        coins = state.coins + COMPLETION_BONUS_COINS,
        totalXp = state.totalXp + COMPLETION_BONUS_XP,
        petXp = state.petXp + COMPLETION_BONUS_PET_XP,
        petMoodRaw = PetMood.CELEBRATING,
        petCelebratingSinceMs = nowMs
    )

    fun applyReviewProgress(state: EconomyState, cardsReviewed: Int, nowMs: Long = System.currentTimeMillis()): EconomyState {
        if (cardsReviewed <= 0) return state
        val petGain = (cardsReviewed * 2).coerceIn(2, 40)
        val coinGain = cardsReviewed.coerceIn(1, 20)
        return state.copy(
            coins = state.coins + coinGain,
            totalXp = state.totalXp + (cardsReviewed * 3),
            petXp = state.petXp + petGain,
            petMoodRaw = PetMood.CELEBRATING,
            petCelebratingSinceMs = nowMs
        )
    }

    fun applyPyqProgress(state: EconomyState, answeredCount: Int, accuracyPercent: Int, nowMs: Long = System.currentTimeMillis()): EconomyState {
        if (answeredCount <= 0) return state
        val bonus = if (accuracyPercent >= 70) 10 else 0
        val petGain = (answeredCount * 2 + bonus).coerceIn(2, 60)
        val coinGain = (answeredCount + if (accuracyPercent >= 70) 5 else 0).coerceIn(1, 30)
        val mood = if (accuracyPercent >= 50) PetMood.CELEBRATING else PetMood.STUDYING
        return state.copy(
            coins = state.coins + coinGain,
            totalXp = state.totalXp + (answeredCount * 4),
            petXp = state.petXp + petGain,
            petMoodRaw = mood,
            petCelebratingSinceMs = if (mood == PetMood.CELEBRATING) nowMs else state.petCelebratingSinceMs
        )
    }

    fun applyQuestReward(state: EconomyState, quest: DailyQuestId, nowMs: Long = System.currentTimeMillis()): EconomyState =
        state.copy(
            coins = state.coins + quest.rewardCoins,
            totalXp = state.totalXp + (quest.rewardPetXp * 2),
            petXp = state.petXp + quest.rewardPetXp,
            petMoodRaw = PetMood.CELEBRATING,
            petCelebratingSinceMs = nowMs
        )

    fun applyStreakMilestoneReward(state: EconomyState, milestoneDays: Int, nowMs: Long = System.currentTimeMillis()): EconomyState {
        val coins = DailyQuestEngine.streakMilestoneCoins(milestoneDays)
        val petXp = DailyQuestEngine.streakMilestonePetXp(milestoneDays)
        return state.copy(
            coins = state.coins + coins,
            totalXp = state.totalXp + (petXp * 2),
            petXp = state.petXp + petXp,
            petMoodRaw = PetMood.CELEBRATING,
            petCelebratingSinceMs = nowMs
        )
    }

    fun isPartialSessionEligible(minutes: Int): Boolean = minutes >= MIN_PARTIAL_SESSION_MINUTES

    fun spendCoins(state: EconomyState, priceCoins: Int): EconomyState? = when {
        priceCoins < 0 -> null
        state.isAdminUnlimited -> state
        state.coins < priceCoins -> null
        else -> state.copy(coins = state.coins - priceCoins)
    }

    fun purchaseTheme(state: EconomyState, themeId: AppThemeId): EconomyState? {
        if (themeId in state.unlockedThemes) return state.copy(activeTheme = themeId)
        return spendCoins(state, themeId.priceCoins)?.copy(
            unlockedThemes = state.unlockedThemes + themeId,
            activeTheme = themeId
        )
    }

    fun purchasePet(state: EconomyState, petId: StudyPetId, nowMs: Long = System.currentTimeMillis()): EconomyState? {
        if (petId in state.unlockedPets) {
            return state.copy(activePet = petId, petMoodRaw = PetMood.CELEBRATING, petCelebratingSinceMs = nowMs)
        }
        return spendCoins(state, petId.priceCoins)?.copy(
            unlockedPets = state.unlockedPets + petId,
            activePet = petId,
            petMoodRaw = PetMood.CELEBRATING,
            petCelebratingSinceMs = nowMs
        )
    }

    fun buyStreakFreeze(state: EconomyState, priceCoins: Int = EconomyAndPetStore.STREAK_FREEZE_PRICE): EconomyState? =
        spendCoins(state, priceCoins)?.copy(streakFreezes = state.streakFreezes + 1)

    fun purchaseAccessory(state: EconomyState, accessory: PetAccessory): EconomyState? {
        if (accessory in state.unlockedAccessories) {
            return state.copy(equippedAccessories = state.equippedAccessories + accessory)
        }
        val petLevel = state.petLevel
        if (!state.isAdminUnlimited && petLevel < accessory.minLevel) return null
        return spendCoins(state, accessory.priceCoins)?.copy(
            unlockedAccessories = state.unlockedAccessories + accessory,
            equippedAccessories = state.equippedAccessories + accessory
        )
    }

    fun equipAccessory(state: EconomyState, accessory: PetAccessory): EconomyState? {
        if (accessory !in state.unlockedAccessories) return null
        return state.copy(equippedAccessories = state.equippedAccessories + accessory)
    }

    fun unequipAccessory(state: EconomyState, accessory: PetAccessory): EconomyState =
        state.copy(equippedAccessories = state.equippedAccessories - accessory)

    /** True when the pet just reached a new evolution tier (used for the once-per-tier ceremony). */
    fun tierJustUpgraded(previous: EconomyState, current: EconomyState): Boolean =
        PetEvolutionTier.forLevel(current.petLevel) != PetEvolutionTier.forLevel(previous.petLevel)

    /** The newly reached tier, or null if no tier changed. */
    fun newTier(current: EconomyState): PetEvolutionTier = PetEvolutionTier.forLevel(current.petLevel)

    fun feedPet(state: EconomyState, nowMs: Long, priceCoins: Int = EconomyAndPetStore.PET_TREAT_PRICE): EconomyState? =
        spendCoins(state, priceCoins)?.copy(
            petXp = state.petXp + 25,
            totalXp = state.totalXp + 10,
            petMoodRaw = PetMood.CELEBRATING,
            petCelebratingSinceMs = nowMs,
            lastFedMs = nowMs
        )

    /** Admin "Unlock everything": every theme/pet/accessory unlocked; active selection untouched. */
    fun withEverythingUnlocked(state: EconomyState): EconomyState = state.copy(
        unlockedThemes = AppThemeId.entries.toSet(),
        unlockedPets = StudyPetId.entries.toSet(),
        unlockedAccessories = PetAccessory.entries.toSet()
    )

    /** Admin "Reset to default": starting set, preserving only the admin-unlimited toggle. */
    fun resetToDefaults(state: EconomyState): EconomyState =
        EconomyState(isAdminUnlimited = state.isAdminUnlimited)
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
    private const val KEY_UNLOCKED_ACCESSORIES = "unlocked_accessories"
    private const val KEY_EQUIPPED_ACCESSORIES = "equipped_accessories"
    private const val KEY_LAST_EVOLVED_TIER = "last_evolved_tier"
    private const val KEY_IS_ADMIN_UNLIMITED = "is_admin_unlimited"
    private const val KEY_UPDATED_AT_MS = "updated_at_ms"

    const val STREAK_FREEZE_PRICE = 100
    const val PET_TREAT_PRICE = 15

    /** How long the pet stays CELEBRATING before returning to IDLE. */
    const val PET_CELEBRATE_RESET_MS = 4_000L

    @Volatile
    private var appContext: Context? = null

    private val ledgerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val ledger = EconomyLedger(
        initialState = EconomyState(),
        onPersist = ::persistSnapshot
    ).also {
        it.attachLedgerSink(sink = ::appendLedgerEntryAsync)
    }

    private val pendingWrites = java.util.concurrent.CopyOnWriteArrayList<kotlinx.coroutines.Job>()

    private fun appendLedgerEntryAsync(entry: EconomyLedgerEntry) {
        val ctx = appContext ?: return
        val resolvedNodeId = runCatching { HlcNodeIdProvider.getOrCreate(ctx) }.getOrDefault(entry.nodeId)
        val entity = EconomyLedgerEntryEntity(
            id = entry.id,
            deltaCoins = entry.deltaCoins,
            deltaTotalXp = entry.deltaTotalXp,
            deltaPetXp = entry.deltaPetXp,
            deltaStreakFreezes = entry.deltaStreakFreezes,
            reason = entry.reason,
            hlc = entry.hlc,
            nodeId = resolvedNodeId,
            createdAtMs = entry.createdAtMs
        )
        val job = ledgerScope.launch {
            runCatching {
                val db = (ctx as? Application)?.container?.database ?: return@runCatching
                db.economyLedgerDao().append(entity)
            }
        }
        pendingWrites.add(job)
        job.invokeOnCompletion { pendingWrites.remove(job) }
    }

    /** Awaits all queued append-only Room ledger inserts (used by shutdown/tests). */
    suspend fun awaitPendingLedgerWrites() {
        for (job in pendingWrites.toList()) {
            job.join()
        }
    }

    /**
     * v3.6.6 G3 + v3.6.12 G2: Recomputes coin/XP/petXP/freeze balances strictly from `SUM(delta*)`
     * in `economy_ledger` (never trusting stale cached prefs when ledger entries exist).
     *
     * Guards against cold-start hydration races using [expectedEpoch]: if any user or sync
     * mutation advances the ledger's mutation epoch while Room aggregation is in flight, the
     * stale hydration snapshot is discarded so fresh in-memory balances are never overwritten.
     */
    suspend fun hydrateFromLedger(
        db: app.omkar.lockedin.data.db.AppDatabase,
        expectedEpoch: Long = ledger.currentMutationEpoch()
    ): Boolean {
        val dao = db.economyLedgerDao()
        val activeCount = dao.countActive()
        if (activeCount <= 0) return false
        val coins = dao.sumCoins().coerceAtLeast(0)
        val totalXp = dao.sumTotalXp().coerceAtLeast(0)
        val petXp = dao.sumPetXp().coerceAtLeast(0)
        val freezes = dao.sumStreakFreezes().coerceAtLeast(0)
        return ledger.replaceIfEpochUnchanged(expectedEpoch) { current ->
            current.copy(
                coins = coins,
                totalXp = totalXp,
                petXp = petXp,
                streakFreezes = freezes
            )
        }
    }

    /** Current mutation epoch snapshot (for cold-start hydration race checks & tests). */
    internal fun currentMutationEpochForTest(): Long = ledger.currentMutationEpoch()

    /** Single reactive source of truth for every coin/XP/theme/pet surface. */
    val state: StateFlow<EconomyState> = ledger.state

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    val app = context.applicationContext
                    appContext = app
                    // Load non-balance cosmetics/preferences from prefs; balances are authoritatively
                    // hydrated from SUM(deltaCoins) in economy_ledger on cold start.
                    val baseState = readFromPrefs(prefs(app))
                    ledger.replace(baseState)
                    val hydrationEpoch = ledger.currentMutationEpoch()
                    initialized = true
                    ledgerScope.launch {
                        runCatching {
                            val db = (app as? Application)?.container?.database ?: return@runCatching
                            hydrateFromLedger(db, expectedEpoch = hydrationEpoch)
                        }
                    }
                }
            }
        }
    }

    internal fun resetForTest() {
        synchronized(this) {
            initialized = false
            appContext = null
            ledger.resetEpochForTest()
            ledger.replace(EconomyState())
        }
    }

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun readFromPrefs(p: SharedPreferences): EconomyState {
        val defaultThemes = setOf(
            AppThemeId.OBSIDIAN_TEAL.id,
            AppThemeId.WARM_EMBER.id,
            AppThemeId.VIOLET_FOCUS.id,
            AppThemeId.DAYBREAK_PAPER.id,
            AppThemeId.CLEAN_SLATE.id,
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
            add(AppThemeId.OBSIDIAN_TEAL)
            add(AppThemeId.WARM_EMBER)
            add(AppThemeId.VIOLET_FOCUS)
            add(AppThemeId.DAYBREAK_PAPER)
            add(AppThemeId.CLEAN_SLATE)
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

        val activeTheme = AppThemeId.fromId(p.getString(KEY_ACTIVE_THEME, AppThemeId.OBSIDIAN_TEAL.id))
            .let { if (it in unlockedThemes) it else AppThemeId.OBSIDIAN_TEAL }

        val activePet = StudyPetId.fromId(p.getString(KEY_ACTIVE_PET, StudyPetId.EMBER_FOX.id))
            .let { if (it in unlockedPets) it else StudyPetId.EMBER_FOX }

        val rawAccessories = p.getStringSet(KEY_UNLOCKED_ACCESSORIES, emptySet()) ?: emptySet()
        val unlockedAccessories = buildSet {
            p.getStringSet(KEY_UNLOCKED_ACCESSORIES, emptySet())
                ?.map { PetAccessory.fromId(it) }
                ?.forEach { add(it) }
        }
        val equippedAccessories = buildSet {
            p.getStringSet(KEY_EQUIPPED_ACCESSORIES, emptySet())
                ?.map { PetAccessory.fromId(it) }
                ?.filter { it in unlockedAccessories }
                ?.forEach { add(it) }
        }
        val lastEvolvedTier = PetEvolutionTier.fromId(p.getString(KEY_LAST_EVOLVED_TIER, PetEvolutionTier.SPARK.id))

        // A persisted admin flag must not survive a sign-out to guest/other user: only an
        // admin-signed-in session at load may restore it.
        val persistedUnlimited = p.getBoolean(KEY_IS_ADMIN_UNLIMITED, false)
        val effectiveUnlimited = persistedUnlimited && appContext?.let { ctx ->
            AdminGate.isAdmin(
                AccountMigrationManager.getSignedInEmail(ctx),
                BuildConfig.ADMIN_EMAIL
            )
        } == true

        return EconomyState(
            coins = p.getInt(KEY_COINS, 50).coerceAtLeast(0),
            totalXp = p.getInt(KEY_TOTAL_XP, 0).coerceAtLeast(0),
            streakFreezes = p.getInt(KEY_STREAK_FREEZES, 0).coerceAtLeast(0),
            unlockedThemes = unlockedThemes,
            activeTheme = activeTheme,
            unlockedPets = unlockedPets,
            activePet = activePet,
            unlockedAccessories = unlockedAccessories,
            equippedAccessories = equippedAccessories,
            lastEvolvedTier = lastEvolvedTier,
            petXp = p.getInt(KEY_PET_XP, 0).coerceAtLeast(0),
            petMoodRaw = PetMood.IDLE,
            petCelebratingSinceMs = 0L,
            lastFedMs = p.getLong(KEY_LAST_FED_MS, 0L),
            petCustomName = p.getString(KEY_PET_CUSTOM_NAME, "") ?: "",
            isAdminUnlimited = effectiveUnlimited,
            updatedAtMs = p.getLong(KEY_UPDATED_AT_MS, 0L).coerceAtLeast(0L)
        )
    }

    /**
     * Synchronous commit keeps the on-disk snapshot aligned with the in-memory ledger before the
     * award/purchase call returns, so a process death immediately after spending or earning coins
     * cannot roll the balance back.
     */
    private fun persistSnapshot(next: EconomyState) {
        val ctx = appContext ?: return
        prefs(ctx).edit(commit = true) {
            putInt(KEY_COINS, next.coins)
            putInt(KEY_TOTAL_XP, next.totalXp)
            putInt(KEY_STREAK_FREEZES, next.streakFreezes)
            putStringSet(KEY_UNLOCKED_THEMES, next.unlockedThemes.map { it.id }.toSet())
            putString(KEY_ACTIVE_THEME, next.activeTheme.id)
            putStringSet(KEY_UNLOCKED_PETS, next.unlockedPets.map { it.id }.toSet())
            putString(KEY_ACTIVE_PET, next.activePet.id)
            putStringSet(KEY_UNLOCKED_ACCESSORIES, next.unlockedAccessories.map { it.id }.toSet())
            putStringSet(KEY_EQUIPPED_ACCESSORIES, next.equippedAccessories.map { it.id }.toSet())
            putString(KEY_LAST_EVOLVED_TIER, next.lastEvolvedTier.id)
            putInt(KEY_PET_XP, next.petXp)
            putLong(KEY_LAST_FED_MS, next.lastFedMs)
            putString(KEY_PET_CUSTOM_NAME, next.petCustomName.trim().take(24))
            putBoolean(KEY_IS_ADMIN_UNLIMITED, next.isAdminUnlimited)
            putLong(KEY_UPDATED_AT_MS, next.updatedAtMs)
        }
    }

    fun awardFocusCoins(context: Context, focusMinutes: Int, streakDays: Int): Int {
        init(context)
        if (focusMinutes <= 0) return 0
        val award = EconomyLogic.focusCoinAward(focusMinutes, streakDays)
        val awarded = ledger.updateWithResult { cur ->
            EconomyLogic.applyFocusAward(cur, award) to award.coins
        }
        DailyQuestStore.recordFocusMinutes(context, focusMinutes)
        if (awarded > 0) {
            setPetMood(PetMood.EXCITED)
            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playCoinAward(context)
        }
        return awarded
    }

    fun awardReviewProgress(context: Context, cardsReviewed: Int): Int {
        init(context)
        if (cardsReviewed <= 0) return 0
        val coins = ledger.updateWithResult { cur ->
            val next = EconomyLogic.applyReviewProgress(cur, cardsReviewed)
            next to (next.coins - cur.coins)
        }
        DailyQuestStore.recordReviewCards(context, cardsReviewed)
        if (coins > 0) {
            setPetMood(PetMood.EXCITED)
            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playCoinAward(context)
        }
        return coins
    }

    fun awardPyqProgress(context: Context, answeredCount: Int, accuracyPercent: Int): Int {
        init(context)
        if (answeredCount <= 0) return 0
        val coins = ledger.updateWithResult { cur ->
            val next = EconomyLogic.applyPyqProgress(cur, answeredCount, accuracyPercent)
            next to (next.coins - cur.coins)
        }
        DailyQuestStore.recordPyqSolved(context, answeredCount)
        if (coins > 0) {
            setPetMood(PetMood.EXCITED)
            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playCoinAward(context)
        }
        return coins
    }

    fun claimDailyQuestReward(context: Context, questId: DailyQuestId): Boolean {
        init(context)
        if (!DailyQuestStore.markQuestClaimed(context, questId)) return false
        ledger.update { EconomyLogic.applyQuestReward(it, questId) }
        app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playSuccess(context)
        return true
    }

    fun checkAndAwardStreakMilestone(context: Context, streakDays: Int): Int? {
        init(context)
        val claimed = DailyQuestStore.getClaimedMilestones(context)
        val milestone = DailyQuestEngine.newlyReachedMilestone(streakDays, claimed) ?: return null
        if (!DailyQuestStore.markMilestoneClaimed(context, milestone)) return null
        ledger.update { EconomyLogic.applyStreakMilestoneReward(it, milestone) }
        setPetMood(PetMood.PROUD)
        app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playStreakMilestone(context)
        return milestone
    }

    fun awardSessionCompletionBonus(context: Context) {
        init(context)
        ledger.update { EconomyLogic.applyCompletionBonus(it) }
        setPetMood(PetMood.PROUD)
        app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playCoinAward(context)
    }

    fun awardDoubtSolved(context: Context): Int {
        init(context)
        val earnedCoins = 10
        ledger.updateWithResult { cur ->
            cur.copy(
                coins = cur.coins + earnedCoins,
                totalXp = cur.totalXp + 15,
                petXp = cur.petXp + 10,
                petMoodRaw = PetMood.EXCITED
            ) to earnedCoins
        }
        app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playCoinAward(context)
        return earnedCoins
    }

    fun awardReferralCoins(context: Context, coins: Int): Int {
        init(context)
        if (coins <= 0) return 0
        val awarded = ledger.updateWithResult { cur ->
            cur.copy(coins = cur.coins + coins) to coins
        }
        if (awarded > 0) {
            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playCoinAward(context)
        }
        return awarded
    }

    fun setPetMood(mood: PetMood) {
        ledger.update { it.copy(petMoodRaw = mood, petCelebratingSinceMs = if (mood == PetMood.CELEBRATING) System.currentTimeMillis() else 0L) }
    }

    /**
     * v3.3.0.4: Applies a signed XP delta (may be negative on same-day edit to prevent farming).
     * Clamps totalXp and petXp at >= 0 and nudges PetMood when positive.
     */
    fun addXp(delta: Int, context: Context? = null) {
        if (context != null) init(context)
        if (delta == 0) return
        ledger.update { cur ->
            val nextMood = if (delta > 0) PetMood.EXCITED else cur.petMoodRaw
            cur.copy(
                totalXp = (cur.totalXp + delta).coerceAtLeast(0),
                petXp = (cur.petXp + delta).coerceAtLeast(0),
                petMoodRaw = nextMood,
                updatedAtMs = System.currentTimeMillis()
            )
        }
    }

    fun feedOrCheerPet(context: Context): Pair<Boolean, String> {
        init(context)
        return ledger.updateWithResult { cur ->
            val fed = EconomyLogic.feedPet(cur, System.currentTimeMillis())
            if (fed == null) {
                // Free cheer still boosts mood without spending coins
                cur.copy(petMoodRaw = PetMood.CELEBRATING, petCelebratingSinceMs = System.currentTimeMillis()) to
                    (true to "${cur.activePet.displayName} cheered you on! (Need $PET_TREAT_PRICE coins for a treat)")
            } else {
                fed to (true to "Fed ${cur.activePet.displayName}! +25 Pet XP")
            }
        }
    }

    fun purchaseOrSelectTheme(context: Context, themeId: AppThemeId): Pair<Boolean, String> {
        init(context)
        return ledger.updateWithResult { cur ->
            val alreadyUnlocked = themeId in cur.unlockedThemes
            val next = EconomyLogic.purchaseTheme(cur, themeId)
            when {
                next == null -> cur to
                    (false to "Need ${themeId.priceCoins - cur.coins} more coins to unlock ${themeId.displayName}")
                alreadyUnlocked -> next to (true to "Theme set to ${themeId.displayName}")
                else -> next to (true to "Unlocked & applied ${themeId.displayName}!")
            }
        }
    }

    fun purchaseOrSelectPet(context: Context, petId: StudyPetId): Pair<Boolean, String> {
        init(context)
        return ledger.updateWithResult { cur ->
            val alreadyUnlocked = petId in cur.unlockedPets
            val next = EconomyLogic.purchasePet(cur, petId)
            when {
                next == null -> cur to
                    (false to "Need ${petId.priceCoins - cur.coins} more coins to adopt ${petId.displayName}")
                alreadyUnlocked -> next to (true to "${petId.displayName} is now your companion!")
                else -> next to (true to "Adopted ${petId.displayName}!")
            }
        }
    }

    fun purchaseOrSelectAccessory(context: Context, accessory: PetAccessory): Pair<Boolean, String> {
        init(context)
        return ledger.updateWithResult { cur ->
            val alreadyUnlocked = accessory in cur.unlockedAccessories
            val petLevel = cur.petLevel
            when {
                !cur.isAdminUnlimited && petLevel < accessory.minLevel -> cur to
                    (false to "Reach level ${accessory.minLevel} to equip ${accessory.displayName}")
                accessory in cur.equippedAccessories -> {
                    val next = EconomyLogic.unequipAccessory(cur, accessory)
                    next to (true to "Unequipped ${accessory.displayName}")
                }
                else -> {
                    val next = EconomyLogic.purchaseAccessory(cur, accessory)
                    if (next == null) {
                        cur to (false to "Need ${accessory.priceCoins - cur.coins} more coins for ${accessory.displayName}")
                    } else if (alreadyUnlocked) {
                        next to (true to "Equipped ${accessory.displayName}!")
                    } else {
                        next to (true to "Unlocked & equipped ${accessory.displayName}!")
                    }
                }
            }
        }
    }

    fun setAccessoryEquipped(context: Context, accessory: PetAccessory, equipped: Boolean): Pair<Boolean, String> {
        init(context)
        return ledger.updateWithResult { cur ->
            if (equipped) {
                val next = EconomyLogic.equipAccessory(cur, accessory)
                if (next == null) cur to (false to "${accessory.displayName} is not unlocked")
                else next to (true to "Equipped ${accessory.displayName}!")
            } else {
                val next = EconomyLogic.unequipAccessory(cur, accessory)
                next to (true to "Unequipped ${accessory.displayName}")
            }
        }
    }

    /** Call once when the pet reaches a new tier; returns the new tier if a ceremony should play. */
    fun noteTierReached(context: Context): PetEvolutionTier? {
        init(context)
        val cur = ledger.value
        val tier = EconomyLogic.newTier(cur)
        if (tier == cur.lastEvolvedTier) return null
        ledger.update { it.copy(lastEvolvedTier = tier) }
        return tier
    }

    fun buyStreakFreeze(context: Context): Pair<Boolean, String> {
        init(context)
        return ledger.updateWithResult { cur ->
            val next = EconomyLogic.buyStreakFreeze(cur)
            if (next == null) {
                cur to (false to "Need ${STREAK_FREEZE_PRICE - cur.coins} more coins for a Streak Freeze")
            } else {
                next to (true to "Streak Freeze equipped! (${next.streakFreezes} active)")
            }
        }
    }

    fun renamePet(context: Context, newName: String): Pair<Boolean, String> {
        init(context)
        val clean = newName.trim().replace(Regex("\\s+"), " ").take(24)
        return ledger.updateWithResult { cur ->
            val next = cur.copy(petCustomName = clean)
            val display = clean.ifEmpty { cur.activePet.displayName }
            next to (true to "Companion renamed to $display!")
        }
    }

    /**
     * Admin unlimited-coins toggle. Enabling requires the signed-in email to be the admin;
     * disabling is always allowed. Enabling as a non-admin forces the flag off.
     */
    fun setAdminUnlimitedEnabled(context: Context, enabled: Boolean) {
        init(context)
        val effective = if (enabled) {
            AdminGate.isAdmin(
                AccountMigrationManager.getSignedInEmail(context.applicationContext),
                BuildConfig.ADMIN_EMAIL
            )
        } else {
            false
        }
        ledger.update { it.copy(isAdminUnlimited = effective) }
    }

    /** Admin "Unlock everything" (cosmetic only; does not touch history/streaks/active selection). */
    fun unlockEverything(context: Context) {
        init(context)
        ledger.update { EconomyLogic.withEverythingUnlocked(it) }
    }

    /** Admin "Reset to default" (preserves the separate unlimited toggle). */
    fun resetToDefaults(context: Context) {
        init(context)
        ledger.update { EconomyLogic.resetToDefaults(it) }
    }

    /** Cloud restore entry point: persists + emits without restamping [EconomyState.updatedAtMs]. */
    fun updateFromSync(state: EconomyState) {
        ledger.replaceFromSync(state)
    }

    /** Full account-deletion reset: defaults with the admin flag cleared, no restamping. */
    fun resetAccountEconomyDefaults() {
        ledger.replaceFromSync(EconomyState())
    }

    fun exportBackupJson(context: Context): String {
        init(context)
        val cur = ledger.value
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
            // Full study data snapshot (H-F7)
            runCatching {
                val dailyMap = StudyHistoryStore.getDailyMinutesMap(context)
                val dailyObj = JSONObject()
                dailyMap.forEach { (k, v) -> dailyObj.put(k, v) }
                put("dailyMinutes", dailyObj)
            }
            runCatching {
                val histPrefs = context.applicationContext.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                val sessionsRaw = histPrefs.getString(StudyHistoryStore.KEY_SESSIONS_JSON, null)
                if (!sessionsRaw.isNullOrBlank()) {
                    put("sessions", JSONObject(sessionsRaw))
                }
            }
            runCatching {
                put("decks", app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.exportAllDecksJson(context))
            }
            runCatching {
                val appPrefs = context.applicationContext.getSharedPreferences("lockedin_native_focus", Context.MODE_PRIVATE)
                val studyMeta = JSONObject().apply {
                    put("examDateKey", appPrefs.getString("exam_date_key", "") ?: "")
                    put("studentExamTarget", appPrefs.getString("student_exam_target", "") ?: "")
                }
                put("studyMeta", studyMeta)
            }
            put("includesSections", JSONArray(listOf(
                "sessions", "dailyMinutes", "decks", "profile", "appearance", "studyMeta"
            )))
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
            val next = ledger.update { cur ->
                cur.copy(
                    coins = obj.optInt("coins", cur.coins).coerceAtLeast(0),
                    totalXp = obj.optInt("totalXp", cur.totalXp).coerceAtLeast(0),
                    streakFreezes = obj.optInt("streakFreezes", cur.streakFreezes).coerceAtLeast(0),
                    unlockedThemes = themes,
                    activeTheme = AppThemeId.fromId(obj.optString("activeTheme")).let {
                        if (it in themes) it else AppThemeId.MIDNIGHT_OBSIDIAN
                    },
                    unlockedPets = pets,
                    activePet = StudyPetId.fromId(obj.optString("activePet")).let {
                        if (it in pets) it else StudyPetId.EMBER_FOX
                    },
                    petXp = obj.optInt("petXp", cur.petXp).coerceAtLeast(0),
                    petCustomName = obj.optString("petCustomName", cur.petCustomName).trim().take(24)
                )
            }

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
