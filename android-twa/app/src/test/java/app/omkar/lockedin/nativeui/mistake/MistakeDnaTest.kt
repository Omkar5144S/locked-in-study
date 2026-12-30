package app.omkar.lockedin.nativeui.mistake

import app.omkar.lockedin.data.db.DnaProfileLocalEntity
import app.omkar.lockedin.data.db.StrokeGroupEntity
import app.omkar.lockedin.data.db.StrokeGroupSyllabusXrefEntity
import app.omkar.lockedin.nativeui.data.PyqBankLogic
import app.omkar.lockedin.nativeui.syllabus.LivingSyllabusIndexer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * v3.5.39 G1–G4 pure-JVM test suite:
 * - G1: XRef preservation/remapping and orphan cascade planning for stroke merge/erase.
 * - G2: 16-bit failure mode mask + 50 real JEE Main Physics/Chemistry trap tuples + off-thread dispatch.
 * - G3: RFC 9562 UUIDv7 sortability & uniqueness, 72h half-life EWMA decay, cleanSolveStreak.
 * - G4: Tripwire intersection, 5-question hard cooldown, auto-silence at 2 clean solves, <=48-char cues.
 */
class MistakeDnaTest {

    private sealed class TrapTuple {
        abstract val id: String
        abstract val expectedMode: FailureMode

        data class Mcq(
            override val id: String,
            val conceptId: String,
            val stem: String,
            val selectedIndex: Int,
            val correctIndex: Int,
            val distractorMasks: List<Int>,
            override val expectedMode: FailureMode
        ) : TrapTuple()

        data class SectionB(
            override val id: String,
            val conceptId: String,
            val stem: String,
            val submitted: Double,
            val expected: Double,
            val expectedTrapMask: Int = 0,
            override val expectedMode: FailureMode
        ) : TrapTuple()
    }

    @Test
    fun fiftyRealJeeMainPhysicsChemistryTrapTuplesClassifyDeterministically(): Unit = runBlocking {
        val mSign = FailureMode.SIGN_FLIP.mask
        val mUnit = FailureMode.UNIT_MISMATCH_CGS_SI.mask
        val mInv = FailureMode.INVERSE_RATIO_TRAP.mask
        val mNeg = FailureMode.NEGATION_MISREAD.mask
        val mBnd = FailureMode.BOUNDARY_CONDITION_SKIP.mask
        val mGap = FailureMode.CONCEPTUAL_GAP.mask

        val tuples: List<TrapTuple> = listOf(
            // --- Physics Section B & MCQ (25 tuples) ---
            TrapTuple.SectionB("phy-01", "work-energy", "Work done by friction on block sliding down rough incline (J)", 45.0, -45.0, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("phy-02", "electrostatics", "Potential at center of negative charge shell (V)", 120.0, -120.0, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("phy-03", "optics", "Image distance for virtual erect image in convex lens (cm)", 15.0, -15.0, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("phy-04", "thermodynamics", "Work done on gas during isothermal compression (J)", 600.0, -600.0, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("phy-05", "kinematics", "Vertical displacement below launch cliff after 4 s (m)", 32.0, -32.0, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("phy-06", "emi", "Induced emf magnitude with sign by Lenz law (V)", 8.0, -8.0, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("phy-07", "modern-physics", "Energy change of H-atom dropping n=3 to n=1 (eV)", 12.09, -12.09, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("phy-08", "current-electricity", "Terminal voltage drop coefficient in opposing cell (V)", 3.0, -3.0, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("phy-09", "mechanics", "Density of steel cylinder in SI (kg/m3) given g/cm3", 7.8, 7800.0, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("phy-10", "mechanics", "Spring energy in J when compression given in mm", 2000.0, 2.0, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("phy-11", "fluids", "Pressure difference in Pa converted from kPa", 5.0, 5000.0, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("phy-12", "magnetism", "Magnetic flux in Wb converted from mWb", 4500.0, 4.5, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("phy-13", "capacitance", "Capacitance in uF vs mF trap", 1200.0, 1.2, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("phy-14", "gravitation", "Mass of satellite in kg given tonnes", 2.5, 2500.0, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("phy-15", "waves", "Wavelength of sound wave in m given mm", 340.0, 0.34, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("phy-16", "shm", "Frequency in Hz when period T = 0.25 s", 0.25, 4.0, mInv, FailureMode.INVERSE_RATIO_TRAP),
            TrapTuple.SectionB("phy-17", "current-electricity", "Equivalent parallel resistance Req when 1/Req = 0.5", 0.5, 2.0, mInv, FailureMode.INVERSE_RATIO_TRAP),
            TrapTuple.SectionB("phy-18", "capacitance", "Series equivalent capacitance when 1/Ceq = 0.2", 0.2, 5.0, mInv, FailureMode.INVERSE_RATIO_TRAP),
            TrapTuple.SectionB("phy-19", "optics", "Power of lens (D) when focal length f = 0.2 m", 0.2, 5.0, mInv, FailureMode.INVERSE_RATIO_TRAP),
            TrapTuple.SectionB("phy-20", "mechanics", "Number of standing wave nodes on closed-closed string", 4.0, 5.0, mBnd, FailureMode.BOUNDARY_CONDITION_SKIP),
            TrapTuple.Mcq("phy-21", "rotational", "Which statement about angular momentum is NOT true?", 2, 0, listOf(0, mGap, mNeg, mSign), FailureMode.NEGATION_MISREAD),
            TrapTuple.Mcq("phy-22", "electrostatics", "Electric field inside a conductor in electrostatic equilibrium is:", 1, 0, listOf(0, mGap, mInv, mSign), FailureMode.CONCEPTUAL_GAP),
            TrapTuple.Mcq("phy-23", "ac-circuits", "Ratio of XC to XL at resonance trap:", 3, 1, listOf(mUnit, 0, mSign, mInv), FailureMode.INVERSE_RATIO_TRAP),
            TrapTuple.Mcq("phy-24", "shm", "Which graph does NOT represent simple harmonic motion?", 1, 3, listOf(mGap, 0, mSign, 0), FailureMode.NEGATION_MISREAD),
            TrapTuple.Mcq("phy-25", "optics", "Mirror formula sign convention for concave real focus:", 2, 0, listOf(0, mUnit, mSign, mGap), FailureMode.SIGN_FLIP),

            // --- Chemistry Section B & MCQ (25 tuples) ---
            TrapTuple.SectionB("chem-01", "thermodynamics", "Enthalpy of combustion of methane (kJ/mol)", 890.0, -890.0, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("chem-02", "electrochemistry", "Delta G0 of spontaneous galvanic cell (kJ/mol)", 212.0, -212.0, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("chem-03", "thermodynamics", "Delta S surrounding for exothermic reaction (J/K)", 55.0, -55.0, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("chem-04", "solutions", "Freezing point depression temperature tf (C)", 1.86, -1.86, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("chem-05", "redox", "Oxidation state shift delta for MnO4- to Mn2+", 5.0, -5.0, mSign, FailureMode.SIGN_FLIP),
            TrapTuple.SectionB("chem-06", "thermodynamics", "Entropy in J/K mixed with kJ/mol in dG = dH - TdS", 12000.0, 12.0, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("chem-07", "solutions", "Molarity in mol/L when volume given in mL", 0.5, 500.0, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("chem-08", "electrochemistry", "Conductivity S/m converted from S/cm (x100)", 1.4, 140.0, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("chem-09", "gas-laws", "R value error giving pressure in Pa vs kPa", 101.0, 101000.0, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("chem-10", "kinetics", "Activation energy in kJ/mol given J/mol", 45000.0, 45.0, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("chem-11", "solutions", "Osmotic pressure in kPa vs Pa", 240.0, 0.24, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("chem-12", "atomic-structure", "Wavelength of Lyman alpha in m vs mm", 0.00012, 0.12, mUnit, FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.SectionB("chem-13", "equilibrium", "Backward equilibrium constant 1/Kc when Kc = 4", 0.25, 4.0, mInv, FailureMode.INVERSE_RATIO_TRAP),
            TrapTuple.SectionB("chem-14", "equilibrium", "Ratio Kp/Kc inverse power trap when Kp/Kc = 0.2", 0.2, 5.0, mInv, FailureMode.INVERSE_RATIO_TRAP),
            TrapTuple.SectionB("chem-15", "stoichiometry", "Mole ratio n(O2)/n(H2) inverted", 0.5, 2.0, mInv, FailureMode.INVERSE_RATIO_TRAP),
            TrapTuple.SectionB("chem-16", "atomic-structure", "Radial nodes count off-by-one boundary (n-l-1)", 2.0, 3.0, mBnd, FailureMode.BOUNDARY_CONDITION_SKIP),
            TrapTuple.SectionB("chem-17", "equilibrium", "pH of 10^-8 M HCl neglecting water boundary auto-ionization", 8.0, 6.98, mBnd, FailureMode.CONCEPTUAL_GAP),
            TrapTuple.SectionB("chem-18", "thermodynamics", "Calculate enthalpy sum via Hess law (kJ/mol)", 123.0, 417.0, mSign, FailureMode.CONCEPTUAL_GAP),
            TrapTuple.Mcq("chem-19", "chemical-bonding", "Which molecule is NOT planar?", 1, 2, listOf(mGap, mNeg, 0, mGap), FailureMode.NEGATION_MISREAD),
            TrapTuple.Mcq("chem-20", "coordination", "Which complex is INCORRECTLY named?", 3, 0, listOf(0, mGap, mGap, 0), FailureMode.NEGATION_MISREAD),
            TrapTuple.Mcq("chem-21", "organic-goc", "Which species is NOT aromatic according to Huckel rule?", 0, 1, listOf(mNeg, 0, mBnd, mGap), FailureMode.NEGATION_MISREAD),
            TrapTuple.Mcq("chem-22", "periodic-trends", "All of the following EXCEPT one show inert pair effect:", 2, 0, listOf(0, mGap, mNeg, mGap), FailureMode.NEGATION_MISREAD),
            TrapTuple.Mcq("chem-23", "p-block", "Which oxide is amphoteric?", 3, 1, listOf(mGap, 0, mNeg, mGap), FailureMode.CONCEPTUAL_GAP),
            TrapTuple.Mcq("chem-24", "kinetics", "Unit of rate constant for second-order reaction:", 1, 2, listOf(mInv, mUnit, 0, mSign), FailureMode.UNIT_MISMATCH_CGS_SI),
            TrapTuple.Mcq("chem-25", "ionic-equilibrium", "Boundary buffer ratio outside 0.1..10 validity:", 2, 0, listOf(0, mSign, mBnd, mGap), FailureMode.BOUNDARY_CONDITION_SKIP)
        )

        assertEquals(50, tuples.size)

        val callerThread = Thread.currentThread().name
        var observedWorkerThread: String? = null

        for (tuple in tuples) {
            val outcome = when (tuple) {
                is TrapTuple.Mcq -> MistakeDnaClassifier.classifyMcqAsync(
                    questionId = tuple.id,
                    conceptId = tuple.conceptId,
                    stemText = tuple.stem,
                    selectedOptionIndex = tuple.selectedIndex,
                    correctOptionIndex = tuple.correctIndex,
                    distractorFailureMasks = tuple.distractorMasks,
                    nowMs = 1_700_000_000_000L,
                    dispatcher = Dispatchers.Default,
                    onClassified = { observedWorkerThread = Thread.currentThread().name }
                )
                is TrapTuple.SectionB -> MistakeDnaClassifier.classifySectionBAsync(
                    questionId = tuple.id,
                    conceptId = tuple.conceptId,
                    stemText = tuple.stem,
                    submittedAnswer = tuple.submitted,
                    expectedAnswer = tuple.expected,
                    expectedTrapMask = tuple.expectedTrapMask,
                    nowMs = 1_700_000_000_000L,
                    dispatcher = Dispatchers.Default,
                    onClassified = { observedWorkerThread = Thread.currentThread().name }
                )
            }
            assertTrue("Expected Failure for ${tuple.id}", outcome is ClassificationOutcome.Failure)
            val failure = outcome as ClassificationOutcome.Failure
            assertTrue(
                "Expected ${tuple.expectedMode} for ${tuple.id}, got ${failure.events.map { it.failureMode }}",
                failure.events.any { it.failureMode == tuple.expectedMode }
            )
            assertTrue(
                "Weight must be in (0, 1] for ${tuple.id}",
                failure.events.all { it.weight > 0f && it.weight <= 1f }
            )
            assertTrue(
                "Failure mask must be 16-bit clean for ${tuple.id}",
                failure.failureMask in 1..0xFFFF
            )
        }

        assertNotNull(observedWorkerThread)
        assertNotEquals(
            "Classifier must emit on Dispatchers.Default, not caller thread",
            callerThread,
            observedWorkerThread
        )
    }

    @Test
    fun sectionBCombinedSignAndUnitFlipEmitsBothModes() {
        val outcome = MistakeDnaClassifier.classifySectionB(
            questionId = "phy-combo",
            conceptId = "work-energy",
            stemText = "Work done in J",
            submittedAnswer = -5000.0,
            expectedAnswer = 5.0,
            nowMs = 10_000L
        ) as ClassificationOutcome.Failure

        val modes = outcome.events.map { it.failureMode }.toSet()
        assertEquals(setOf(FailureMode.SIGN_FLIP, FailureMode.UNIT_MISMATCH_CGS_SI), modes)
    }

    @Test
    fun uuidV7IsSortableCollisionFreeAndValidRfc9562() {
        val ids = ArrayList<String>(5_000)
        // Generate 4,500 IDs within the exact same millisecond to stress monotonicity, then advance.
        repeat(4_500) {
            ids.add(UuidV7.generate(1_735_550_000_000L))
        }
        repeat(500) { i ->
            ids.add(UuidV7.generate(1_735_550_000_010L + i))
        }

        assertEquals("All 5,000 UUIDv7 keys must be collision-free", 5_000, ids.toSet().size)
        for (i in 0 until ids.size) {
            val id = ids[i]
            assertEquals(36, id.length)
            assertEquals("Version nibble must be 7", '7', id[14])
            assertTrue("Variant nibble must be RFC 9562", id[19] in setOf('8', '9', 'a', 'b'))
            if (i > 0) {
                assertTrue("UUIDv7 must be strictly increasing at index $i", ids[i - 1] < id)
            }
        }
    }

    @Test
    fun ewmaDecayFollows72HourHalfLifeAndCleanSolveStreakRules() {
        val t0 = 1_000_000_000L
        val halfLife = MistakeDnaEwma.HALF_LIFE_MS

        assertEquals(0.8f, MistakeDnaEwma.projectedScore(0.8f, t0, t0), 0.0001f)
        assertEquals(0.4f, MistakeDnaEwma.projectedScore(0.8f, t0, t0 + halfLife), 0.001f)
        assertEquals(0.2f, MistakeDnaEwma.projectedScore(0.8f, t0, t0 + 2 * halfLife), 0.001f)
        assertEquals(0.8f * 0.70710677f, MistakeDnaEwma.projectedScore(0.8f, t0, t0 + halfLife / 2), 0.001f)

        // Streak increments on clean solves and resets to 0 on error.
        val afterFail = MistakeDnaEwma.applyFailure(null, FailureMode.SIGN_FLIP.bit, 1.0f, t0)
        assertEquals(0, afterFail.cleanSolveStreak)
        assertTrue(afterFail.ewmaScore > 0.25f)

        val clean1 = MistakeDnaEwma.applyCleanSolve(afterFail, FailureMode.SIGN_FLIP.bit, t0 + 10_000L)
        assertEquals(1, clean1.cleanSolveStreak)

        val clean2 = MistakeDnaEwma.applyCleanSolve(clean1, FailureMode.SIGN_FLIP.bit, t0 + 20_000L)
        assertEquals(2, clean2.cleanSolveStreak)

        val afterRelapse = MistakeDnaEwma.applyFailure(clean2, FailureMode.SIGN_FLIP.bit, 1.0f, t0 + 30_000L)
        assertEquals(0, afterRelapse.cleanSolveStreak)
        assertTrue(afterRelapse.ewmaScore > clean2.ewmaScore)
    }

    @Test
    fun tripwireIntersectionCooldownAutoSilenceAndCueLength() {
        // Verify all built-in cues respect the 48-char hard cap.
        for (mode in FailureMode.entries) {
            assertTrue(
                "Cue too long for ${mode.wireName}: ${mode.tripwireCue.length}",
                mode.tripwireCue.length <= 48
            )
        }

        val now = 2_000_000_000L
        val unitProfile = DnaProfileLocalEntity(
            failureMode = FailureMode.UNIT_MISMATCH_CGS_SI.bit,
            ewmaScore = 0.75f,
            cleanSolveStreak = 0,
            lastTriggeredMs = 0L,
            lastUpdatedMs = now
        )
        val negationProfile = DnaProfileLocalEntity(
            failureMode = FailureMode.NEGATION_MISREAD.bit,
            ewmaScore = 0.60f,
            cleanSolveStreak = 0,
            lastTriggeredMs = 0L,
            lastUpdatedMs = now
        )
        val profiles = listOf(unitProfile, negationProfile)

        // (a) No intersection -> suppressed
        val noMatch = MistakeDnaTripwire.evaluate(
            expectedTrapMask = FailureMode.INVERSE_RATIO_TRAP.mask,
            profiles = profiles,
            nowMs = now,
            questionsSinceLastTripwire = 10
        )
        assertFalse(noMatch.shouldShow)
        assertEquals(TripwireBlockReason.NO_INTERSECTION, noMatch.reason)

        // (a) Intersecting but decayed below threshold -> suppressed
        val oldProfiles = listOf(unitProfile.copy(lastUpdatedMs = now - 5 * MistakeDnaEwma.HALF_LIFE_MS))
        val decayed = MistakeDnaTripwire.evaluate(
            expectedTrapMask = FailureMode.UNIT_MISMATCH_CGS_SI.mask,
            profiles = oldProfiles,
            nowMs = now,
            questionsSinceLastTripwire = 10
        )
        assertFalse(decayed.shouldShow)
        assertEquals(TripwireBlockReason.BELOW_THRESHOLD, decayed.reason)

        // (b) Cooldown enforces 5-question gap
        val tracker = TripwireSessionTracker()
        val q0 = tracker.onQuestionPresented(FailureMode.UNIT_MISMATCH_CGS_SI.mask, profiles, now)
        assertTrue(q0.shouldShow)
        assertEquals(FailureMode.UNIT_MISMATCH_CGS_SI, q0.failureMode)
        assertEquals("Check: SI vs cm/mm before plugging in", q0.cueText)

        for (step in 1..4) {
            val blocked = tracker.onQuestionPresented(FailureMode.UNIT_MISMATCH_CGS_SI.mask, profiles, now)
            assertFalse("Question $step must be blocked by 5-question cooldown", blocked.shouldShow)
            assertEquals(TripwireBlockReason.COOLDOWN_ACTIVE, blocked.reason)
        }
        val q5 = tracker.onQuestionPresented(FailureMode.NEGATION_MISREAD.mask, profiles, now)
        assertTrue("Question 5 must be eligible after cooldown", q5.shouldShow)
        assertEquals(FailureMode.NEGATION_MISREAD, q5.failureMode)
        assertEquals("Stem contains 'NOT'\u2014circle it first", q5.cueText)

        // (c) Auto-silence after 2 consecutive clean solves on that mode
        val silenced = listOf(
            unitProfile.copy(cleanSolveStreak = 2),
            negationProfile.copy(cleanSolveStreak = 1)
        )
        val silencedUnit = MistakeDnaTripwire.evaluate(
            expectedTrapMask = FailureMode.UNIT_MISMATCH_CGS_SI.mask,
            profiles = silenced,
            nowMs = now,
            questionsSinceLastTripwire = 10
        )
        assertFalse(silencedUnit.shouldShow)
        assertEquals(TripwireBlockReason.SILENCED_BY_STREAK, silencedUnit.reason)

        // Clean streak of 1 still triggers; unrelated unsilenced mode in same mask also triggers.
        val stillActive = MistakeDnaTripwire.evaluate(
            expectedTrapMask = FailureModeMask.of(FailureMode.UNIT_MISMATCH_CGS_SI, FailureMode.NEGATION_MISREAD),
            profiles = silenced,
            nowMs = now,
            questionsSinceLastTripwire = 10
        )
        assertTrue(stillActive.shouldShow)
        assertEquals(FailureMode.NEGATION_MISREAD, stillActive.failureMode)
    }

    @Test
    fun pyqBankParsesOptional16BitDistractorAndExpectedTrapMasks() {
        val json = """
            [
              {
                "id": "phy-dna-1",
                "subject": "Physics",
                "chapter": "Units & Dimensions",
                "q": "Which unit conversion is NOT correct?",
                "opts": ["A", "B", "C", "D"],
                "ans": 0,
                "solution": "sol",
                "trap": "trap",
                "distractorMasks": [0, 2, 8, 65537],
                "expectedTrapMask": 10
              }
            ]
        """.trimIndent()
        val parsed = PyqBankLogic.parse(json).single()
        assertEquals(listOf(0, 2, 8, 1), parsed.distractorMasks)
        assertEquals(10, parsed.expectedTrapMask)

        val roundTripped = PyqBankLogic.parse(PyqBankLogic.toJsonArray(listOf(parsed))).single()
        assertEquals(listOf(0, 2, 8, 1), roundTripped.distractorMasks)
        assertEquals(10, roundTripped.expectedTrapMask)
    }

    @Test
    fun planXrefMigrationPreservesOnMergeAndDropsFullyOrphanedGroups() {
        val oldMergedA = StrokeGroupEntity("sg_old_a", "p1", "nb1", "DIAGRAM", 0f, 0f, 0.5f, 0.5f, "s1,s2", 1, "PULLEY_CIRCLE", 100L)
        val oldMergedB = StrokeGroupEntity("sg_old_b", "p1", "nb1", "DIAGRAM", 0.1f, 0.1f, 0.4f, 0.4f, "s3", 1, null, 100L)
        val oldErased = StrokeGroupEntity("sg_old_erased", "p1", "nb1", "TEXT_LINE", 0.6f, 0.6f, 0.8f, 0.7f, "s99", 1, null, 100L)
        val newCombined = StrokeGroupEntity("sg_new_merged", "p1", "nb1", "DIAGRAM", 0f, 0f, 0.5f, 0.5f, "s1,s2,s3", 1, "PULLEY_CIRCLE", 200L)

        val oldXrefs = listOf(
            StrokeGroupSyllabusXrefEntity("sg_old_a", "phy.mechanics.pulley", 0.80f, 1, 100L),
            StrokeGroupSyllabusXrefEntity("sg_old_b", "phy.mechanics.pulley", 0.92f, 1, 100L),
            StrokeGroupSyllabusXrefEntity("sg_old_a", "phy.mechanics.nlm", 0.65f, 1, 100L),
            StrokeGroupSyllabusXrefEntity("sg_old_erased", "chem.atomic", 0.77f, 1, 100L)
        )

        val migrated = LivingSyllabusIndexer.planXrefMigration(
            oldGroups = listOf(oldMergedA, oldMergedB, oldErased),
            oldXrefs = oldXrefs,
            newGroups = listOf(newCombined),
            nowMs = 200L
        )
        val byNode = migrated.associateBy { it.nodeId }
        assertEquals(2, byNode.size)
        assertEquals("sg_new_merged", byNode["phy.mechanics.pulley"]?.strokeGroupId)
        assertTrue(abs((byNode["phy.mechanics.pulley"]?.confidence ?: 0f) - 0.92f) < 0.0001f)
        assertEquals("sg_new_merged", byNode["phy.mechanics.nlm"]?.strokeGroupId)
        assertNull("Orphaned erased group xref must NOT be remapped", byNode["chem.atomic"])
    }
}
