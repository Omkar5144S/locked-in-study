package app.omkar.lockedin.nativeui.stability

import app.omkar.lockedin.nativeui.ai.AiDiagnostics
import app.omkar.lockedin.nativeui.ai.AiProvider
import app.omkar.lockedin.nativeui.ai.ModelTier
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.habits.HabitNotificationPolicy
import app.omkar.lockedin.nativeui.ui.habits.RecentErrorChip
import app.omkar.lockedin.nativeui.ui.habits.TodayHubLogic
import app.omkar.lockedin.nativeui.ui.habits.WelcomeBackLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StabilityTailLoopTest {

    @Test
    fun proguardRulesContainRequiredComposeKeepsAndDontOptimize() {
        val candidates = listOf(
            File("proguard-rules.pro"),
            File("app/proguard-rules.pro"),
            File("android-twa/app/proguard-rules.pro")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate proguard-rules.pro from ${File(".").absolutePath}")
        val text = file.readText()
        val required = listOf(
            "-keep class androidx.compose.runtime.** { *; }",
            "-keep class androidx.compose.ui.** { *; }",
            "-keep class androidx.compose.foundation.** { *; }",
            "-keep class androidx.compose.material3.** { *; }",
            "-keep class androidx.compose.animation.** { *; }",
            "-keep class androidx.compose.ui.window.** { *; }",
            "-keep interface androidx.compose.ui.window.** { *; }",
            "-keep interface androidx.compose.material3.** { *; }",
            "-keep interface androidx.compose.foundation.** { *; }",
            "-keep class * extends androidx.lifecycle.ViewModel { *; }",
            "-keep class * extends androidx.lifecycle.AndroidViewModel { *; }",
            "-keepclassmembers class * extends androidx.lifecycle.ViewModel { <init>(...); *; }",
            "-keep class androidx.lifecycle.ViewModelProvider\$Factory { *; }",
            "-keep interface androidx.lifecycle.ViewModelProvider\$Factory { *; }",
            "-keep class androidx.lifecycle.ViewModelProvider { *; }",
            "-keep class androidx.lifecycle.ViewModelStore { *; }",
            "-keep class app.omkar.lockedin.nativeui.ui.notebook.** { *; }",
            "-keep interface app.omkar.lockedin.nativeui.ui.notebook.** { *; }",
            "-keep class app.omkar.lockedin.nativeui.ui.rooms.** { *; }",
            "-keep interface app.omkar.lockedin.nativeui.ui.rooms.** { *; }",
            "-keep class app.omkar.lockedin.nativeui.NativeMainActivity { *; }",
            "-keep class app.omkar.lockedin.nativeui.NativeMainActivity\$* { *; }",
            "-keep class app.omkar.lockedin.**\$* { *; }",
            "-keep,allowoptimization class androidx.compose.**\$* { *; }",
            "-keep,allowoptimization class androidx.lifecycle.**\$* { *; }",
            "-keepclassmembers class ** { <init>(...); }",
            "-keepattributes InnerClasses,EnclosingMethod,Signature,Synthetic,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault,StackMapTable,Exceptions",
            "-keep,allowoptimization class * implements androidx.compose.ui.window.** { *; }",
            "-keep,allowoptimization class * implements androidx.compose.material3.** { *; }"
        )
        required.forEach { rule ->
            assertTrue("Missing R8 keep rule: $rule", text.contains(rule))
        }
        assertFalse(
            "App lambda keep must NOT use allowoptimization (causes VerifyError)",
            Regex("""(?m)^\s*-keep,allowoptimization\s+class\s+app\.omkar\.lockedin\.\*\*\$\*\s*\{""").containsMatchIn(text)
        )
        assertTrue(
            "keepattributes must include StackMapTable",
            Regex("""(?m)^\s*-keepattributes\s+.*\bStackMapTable\b""").containsMatchIn(text)
        )
        assertTrue(
            "keepattributes must include Exceptions",
            Regex("""(?m)^\s*-keepattributes\s+.*\bExceptions\b""").containsMatchIn(text)
        )
        assertFalse(
            "Broad **\$* keep rule must remain narrowed",
            Regex("""(?m)^\s*-keep,allowoptimization\s+class\s+\*\*\$\*\s*\{""").containsMatchIn(text)
        )
        assertFalse(
            "Tink -dontwarn com.google.api.client.http.** should stay removed when narrowed",
            text.contains("-dontwarn com.google.api.client.http.**")
        )
        assertFalse(
            "Tink -dontwarn org.joda.time.** should stay removed when narrowed",
            text.contains("-dontwarn org.joda.time.**")
        )
        assertTrue(
            "v3.5.5 G0: proguard-rules.pro must include -dontoptimize to prevent Compose VerifyError regressions",
            Regex("""(?m)^\s*-dontoptimize\s*$""").containsMatchIn(text)
        )
        assertFalse(
            "Must not disable obfuscation",
            Regex("""(?m)^\s*-dontobfuscate\b""").containsMatchIn(text)
        )
        assertFalse(
            "Must not disable shrinking",
            Regex("""(?m)^\s*-dontshrink\b""").containsMatchIn(text)
        )
        val buildGradleCandidates = listOf(
            File("build.gradle"),
            File("app/build.gradle"),
            File("android-twa/app/build.gradle")
        )
        val buildGradleFile = buildGradleCandidates.firstOrNull { it.exists() }
            ?: error("Could not locate app/build.gradle from ${File(".").absolutePath}")
        val buildGradleText = buildGradleFile.readText()
        assertTrue(
            "app/build.gradle must use proguard-android.txt (not proguard-android-optimize.txt)",
            buildGradleText.contains("getDefaultProguardFile('proguard-android.txt')")
        )
        assertFalse(
            "app/build.gradle must not use proguard-android-optimize.txt",
            buildGradleText.contains("proguard-android-optimize.txt")
        )
        val gradlePropsCandidates = listOf(
            File("../gradle.properties"),
            File("android-twa/gradle.properties"),
            File("gradle.properties")
        )
        val gradlePropsFile = gradlePropsCandidates.firstOrNull { it.exists() }
            ?: error("Could not locate gradle.properties from ${File(".").absolutePath}")
        val gradlePropsText = gradlePropsFile.readText()
        assertTrue(
            "gradle.properties must set android.enableR8.fullMode=false",
            Regex("""(?m)^\s*android\.enableR8\.fullMode=false\s*$""").containsMatchIn(gradlePropsText)
        )
        assertFalse(
            "gradle.properties must not set android.enableR8.fullMode=true",
            Regex("""(?m)^\s*android\.enableR8\.fullMode=true\s*$""").containsMatchIn(gradlePropsText)
        )
    }

    @Test
    fun firestoreRulesAllowSessionRetrosForOwner() {
        val candidates = listOf(
            File("../firestore.rules"),
            File("../../firestore.rules"),
            File("firestore.rules")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate firestore.rules from ${File(".").absolutePath}")
        val text = file.readText()
        assertTrue(text.contains("'session_retros'"))
    }

    @Test
    fun byokInvalidKeyDetectionAndBannerStateLifecycle() {
        AiDiagnostics.clear()
        assertFalse(AiDiagnostics.invalidKeyBannerVisible.value)

        assertTrue(AiDiagnostics.isInvalidKeyError(401, "Unauthorized"))
        assertTrue(AiDiagnostics.isInvalidKeyError(400, """{"error":{"reason":"API_KEY_INVALID"}}"""))
        assertFalse(AiDiagnostics.isInvalidKeyError(400, "Bad request payload"))
        assertFalse(AiDiagnostics.isInvalidKeyError(500, "Internal error"))

        AiDiagnostics.recordTierError(AiProvider.GEMINI, ModelTier.CHEAP, "gemini-3.5-flash-lite", 401, "Invalid key")
        assertTrue(AiDiagnostics.invalidKeyBannerVisible.value)

        AiDiagnostics.dismissInvalidKey()
        assertFalse(AiDiagnostics.invalidKeyBannerVisible.value)

        AiDiagnostics.recordTierError(AiProvider.GEMINI, ModelTier.CHEAP, "gemini-3.5-flash-lite", 400, "API key not valid")
        assertTrue(AiDiagnostics.invalidKeyBannerVisible.value)

        AiDiagnostics.recordTierOk(AiProvider.GEMINI, ModelTier.CHEAP, "gemini-3.5-flash-lite", 200)
        assertFalse(AiDiagnostics.invalidKeyBannerVisible.value)
        AiDiagnostics.clear()
    }

    @Test
    fun todayHubNextDueHoursAndExplicitErrorReason() {
        val now = 10_000_000_000L
        val cards = listOf(
            FlashcardItem(id = "c1", deckId = "d", subject = "Physics", front = "q", back = "a", dueAtMs = now + 5 * 3_600_000L),
            FlashcardItem(id = "c2", deckId = "d", subject = "Math", front = "q", back = "a", dueAtMs = now + 12 * 3_600_000L)
        )
        assertEquals(5, TodayHubLogic.computeNextDueHours(cards, nowMs = now))

        val error = RecentErrorChip(
            cardId = "e1",
            reason = "Concept Gap",
            chapter = "Physics",
            label = "Concept Gap — Physics",
            lastReviewedAtMs = now - 3 * 86_400_000L
        )
        val focus = TodayHubLogic.resolveSuggestedFocus(0, listOf(error), null, nowMs = now)
        assertEquals("Focus on: Physics — Error tags from 3 days ago", focus.label)
    }

    @Test
    fun eveningNudgeSuppressedWhenNoStreakAndWelcomeBackShowsActualGap() {
        assertNull(HabitNotificationPolicy.buildEveningCopy(studiedToday = false, streakDays = 0))
        assertNull(HabitNotificationPolicy.buildEveningCopy(studiedToday = true, streakDays = 5))

        val now = 100 * 86_400_000L
        assertEquals(3, WelcomeBackLogic.computeDaysAway(now - 3 * 86_400_000L, now))
        assertEquals(
            3,
            WelcomeBackLogic.computeLastRunStreak(
                mapOf("2026-12-01" to 20, "2026-12-02" to 15, "2026-12-03" to 30, "2026-11-28" to 10)
            )
        )
    }
}
