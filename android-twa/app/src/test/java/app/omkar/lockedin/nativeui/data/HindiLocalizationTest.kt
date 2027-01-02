package app.omkar.lockedin.nativeui.data

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

class HindiLocalizationTest {

    private fun findAppRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".")
        repeat(4) {
            if (File(dir, "src/main/res/values/strings.xml").exists()) return dir
            val sub = File(dir, "android-twa/app")
            if (File(sub, "src/main/res/values/strings.xml").exists()) return sub
            dir = dir.parentFile ?: return@repeat
        }
        error("Could not locate android-twa/app from ${System.getProperty("user.dir")}")
    }

    private fun parseStringKeys(xmlFile: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xmlFile)
        val nodes = doc.getElementsByTagName("string")
        val result = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i)
            val translatable = el.attributes?.getNamedItem("translatable")?.nodeValue
            if (translatable == "false") continue
            val name = el.attributes?.getNamedItem("name")?.nodeValue ?: continue
            result[name] = el.textContent ?: ""
        }
        return result
    }

    @Test
    fun allEnglishKeysExistInHindiStringsXml() {
        val appRoot = findAppRoot()
        val enStrings = parseStringKeys(File(appRoot, "src/main/res/values/strings.xml"))
        val hiStrings = parseStringKeys(File(appRoot, "src/main/res/values-hi/strings.xml"))

        val missingInHindi = enStrings.keys.filter { it !in hiStrings.keys }
        assertTrue("Missing keys in values-hi/strings.xml: $missingInHindi", missingInHindi.isEmpty())

        val blankInHindi = hiStrings.filterValues { it.isBlank() }.keys
        assertTrue("Blank values in values-hi/strings.xml: $blankInHindi", blankInHindi.isEmpty())
    }

    @Test
    fun extractedScreensHaveNoHardcodedUserFacingText() {
        val appRoot = findAppRoot()
        val uiRoot = File(appRoot, "src/main/java/app/omkar/lockedin/nativeui/ui")
        val extractedFiles = listOf(
            "navigation/LockedInNavBar.kt",
            "navigation/LockedInTopBar.kt",
            "navigation/PermissionRationaleDialog.kt",
            "profile/OnboardingAuthSheet.kt",
            "profile/ProfileSheet.kt",
            "home/FocusHomeScreen.kt",
            "home/FocusEngineTile.kt",
            "rooms/RoomsActiveRoom.kt",
            "settings/ByokOnboardingScreen.kt"
        )
        // Allowed punctuation-only literals (e.g. "+", "-", "•", ":")
        val hardcodedPattern = Regex("""\bText\(\s*"([^"]+)"|\btext\s*=\s*"([^"]+)"""")
        val punctuationOnly = Regex("""^[\p{Punct}\s•:]+$""")

        val violations = mutableListOf<String>()
        for (rel in extractedFiles) {
            val file = File(uiRoot, rel)
            assertTrue("Expected file missing: ${file.path}", file.exists())
            file.readLines().forEachIndexed { idx, line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("//") || trimmed.contains("LOCKED-IN")) return@forEachIndexed
                hardcodedPattern.findAll(line).forEach { match ->
                    val literal = (match.groupValues[1].ifEmpty { match.groupValues[2] }).trim()
                    // Skip pure punctuation, interpolated templates, and emoji-only status strings
                    if (literal.isNotEmpty() &&
                        !punctuationOnly.matches(literal) &&
                        !literal.contains("$") &&
                        !literal.startsWith("🎧")
                    ) {
                        violations += "$rel:${idx + 1} -> \"$literal\""
                    }
                }
            }
        }
        assertTrue("Hardcoded Text() found in extracted screens:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    @Test
    fun languageChoicePersistsAndResolvesCorrectly() {
        assertEquals(AppLanguageManager.LANG_SYSTEM, AppLanguageManager.normalizeChoice(null))
        assertEquals(AppLanguageManager.LANG_SYSTEM, AppLanguageManager.normalizeChoice("fr"))
        assertEquals(AppLanguageManager.LANG_ENGLISH, AppLanguageManager.normalizeChoice("en"))
        assertEquals(AppLanguageManager.LANG_HINDI, AppLanguageManager.normalizeChoice("HI"))

        assertEquals("hi", AppLanguageManager.resolveLanguageTag("hi", Locale.ENGLISH))
        assertEquals("en", AppLanguageManager.resolveLanguageTag("en", Locale.forLanguageTag("hi")))
        assertEquals("hi", AppLanguageManager.resolveLanguageTag("system", Locale.forLanguageTag("hi")))
        assertEquals("en", AppLanguageManager.resolveLanguageTag("system", Locale.ENGLISH))

        // Verify SharedPreferences persistence round-trip
        val store = mutableMapOf<String, String?>()
        val editor = Proxy.newProxyInstance(
            SharedPreferences.Editor::class.java.classLoader,
            arrayOf(SharedPreferences.Editor::class.java)
        ) { proxy, method, args ->
            when (method.name) {
                "putString" -> {
                    store[args[0] as String] = args[1] as? String
                    proxy
                }
                "commit" -> true
                "apply" -> Unit
                else -> proxy
            }
        } as SharedPreferences.Editor

        val prefs = Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getString" -> store[args[0] as String] ?: (args[1] as? String)
                "edit" -> editor
                else -> null
            }
        } as SharedPreferences

        assertEquals(AppLanguageManager.LANG_SYSTEM, AppLanguageManager.getLanguage(prefs))
        AppLanguageManager.setLanguage(prefs, AppLanguageManager.LANG_HINDI)
        assertEquals(AppLanguageManager.LANG_HINDI, AppLanguageManager.getLanguage(prefs))
        AppLanguageManager.setLanguage(prefs, AppLanguageManager.LANG_ENGLISH)
        assertEquals(AppLanguageManager.LANG_ENGLISH, AppLanguageManager.getLanguage(prefs))
    }

    @Test
    fun newIconKeyLabelsExistInEnglishAndHindi() {
        val appRoot = findAppRoot()
        val enStrings = parseStringKeys(File(appRoot, "src/main/res/values/strings.xml"))
        val hiStrings = parseStringKeys(File(appRoot, "src/main/res/values-hi/strings.xml"))
        val expectedKeys = listOf(
            "icon_cd_palette",
            "icon_cd_expand_less",
            "icon_cd_expand_more",
            "icon_cd_logout",
            "icon_cd_copy"
        )
        expectedKeys.forEach { key ->
            assertTrue("Missing EN key: $key", enStrings.containsKey(key) && enStrings[key]!!.isNotBlank())
            assertTrue("Missing HI key: $key", hiStrings.containsKey(key) && hiStrings[key]!!.isNotBlank())
        }
    }

    @Test
    fun newIconKeyHindiLabelsUseDevanagariScript() {
        val appRoot = findAppRoot()
        val hiStrings = parseStringKeys(File(appRoot, "src/main/res/values-hi/strings.xml"))
        val devanagari = Regex("[\u0900-\u097F]")
        listOf(
            "icon_cd_palette",
            "icon_cd_expand_less",
            "icon_cd_expand_more",
            "icon_cd_logout",
            "icon_cd_copy"
        ).forEach { key ->
            val value = hiStrings[key].orEmpty()
            assertTrue("Expected Devanagari Hindi text for $key, got '$value'", devanagari.containsMatchIn(value))
        }
    }

    @Test
    fun onboardingAndProfileV2LabelsExistInEnglishAndHindiDevanagari() {
        val appRoot = findAppRoot()
        val enStrings = parseStringKeys(File(appRoot, "src/main/res/values/strings.xml"))
        val hiStrings = parseStringKeys(File(appRoot, "src/main/res/values-hi/strings.xml"))
        val devanagari = Regex("[\u0900-\u097F]")
        val keys = listOf(
            "onboarding_v2_skip",
            "onboarding_v2_continue",
            "onboarding_v2_start_studying",
            "onboarding_v2_s1_title",
            "onboarding_v2_s1_body",
            "onboarding_v2_s2_title",
            "onboarding_v2_s2_body",
            "onboarding_v2_s3_title",
            "onboarding_v2_s3_body",
            "profile_section_overview",
            "profile_section_appearance"
        )
        keys.forEach { key ->
            assertTrue("Missing EN key: $key", enStrings[key].orEmpty().isNotBlank())
            val hi = hiStrings[key].orEmpty()
            assertTrue("Missing HI key: $key", hi.isNotBlank())
            assertTrue("Expected Devanagari Hindi text for $key, got '$hi'", devanagari.containsMatchIn(hi))
        }
    }

    @Test
    fun g2ThreeStateLabelsExistInEnglishAndHindiDevanagari() {
        val appRoot = findAppRoot()
        val enStrings = parseStringKeys(File(appRoot, "src/main/res/values/strings.xml"))
        val hiStrings = parseStringKeys(File(appRoot, "src/main/res/values-hi/strings.xml"))
        val devanagari = Regex("[\u0900-\u097F]")
        val keys = listOf(
            "state_retry",
            "state_error_join_room",
            "pods_empty_title",
            "pods_empty_body",
            "pods_empty_cta",
            "nb_trash_empty_title",
            "nb_trash_empty_body",
            "nb_trash_empty_cta",
            "nb_library_empty_title",
            "nb_library_empty_body",
            "usage_empty_title",
            "usage_empty_body",
            "usage_empty_cta",
            "cal_events_empty_title",
            "cal_events_empty_body",
            "cal_events_allow_cta",
            "cal_events_add_cta"
        )
        keys.forEach { key ->
            assertTrue("Missing EN key: $key", enStrings[key].orEmpty().isNotBlank())
            val hi = hiStrings[key].orEmpty()
            assertTrue("Missing HI key: $key", hi.isNotBlank())
            assertTrue("Expected Devanagari Hindi text for $key, got '$hi'", devanagari.containsMatchIn(hi))
        }
    }

    @Test
    fun quickFocusSubjectSheetLabelsExistInEnglishAndHindiDevanagari() {
        val appRoot = findAppRoot()
        val enStrings = parseStringKeys(File(appRoot, "src/main/res/values/strings.xml"))
        val hiStrings = parseStringKeys(File(appRoot, "src/main/res/values-hi/strings.xml"))
        val devanagari = Regex("[\u0900-\u097F]")
        val keys = listOf(
            "focus_subject_selector_title",
            "focus_subject_other_custom",
            "focus_subject_physics",
            "focus_subject_chemistry",
            "focus_subject_math",
            "focus_subject_biology",
            "focus_subject_botany",
            "focus_subject_zoology",
            "focus_subject_focus_mins",
            "focus_subject_break_mins",
            "focus_subject_breaks_limit",
            "focus_subject_chapter_title",
            "focus_start_focus",
            "zen_mode_on",
            "zen_landscape_on",
            "zen_landscape"
        )
        keys.forEach { key ->
            assertTrue("Missing EN key: $key", enStrings[key].orEmpty().isNotBlank())
            val hi = hiStrings[key].orEmpty()
            assertTrue("Missing HI key: $key", hi.isNotBlank())
            assertTrue("Expected Devanagari Hindi text for $key, got '$hi'", devanagari.containsMatchIn(hi))
        }
        val homeSrc = File(appRoot, "src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt").readText()
        assertTrue("Zen mode on literal must be localized", !homeSrc.contains("\"Zen: On\""))
        assertTrue("Zen landscape on literal must be localized", !homeSrc.contains("\"Zen Landscape: On\""))
        assertTrue("Zen landscape literal must be localized", !homeSrc.contains("\"Zen Landscape\""))
        assertTrue(homeSrc.contains("R.string.zen_mode_on"))
        assertTrue(homeSrc.contains("R.string.zen_landscape_on"))
        assertTrue(homeSrc.contains("R.string.zen_landscape"))
        val tileSrc = File(appRoot, "src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusEngineTile.kt").readText()
        assertTrue("Subject picker title must be localized", !tileSrc.contains("\"Study Subject & Chapter\""))
        assertTrue(tileSrc.contains("R.string.focus_subject_chapter_title"))
    }

    @Test
    fun localBrainStudyAidLabelsExistInEnglishAndHindiDevanagari() {
        val appRoot = findAppRoot()
        val enStrings = parseStringKeys(File(appRoot, "src/main/res/values/strings.xml"))
        val hiStrings = parseStringKeys(File(appRoot, "src/main/res/values-hi/strings.xml"))
        val devanagari = Regex("[\u0900-\u097F]")
        val keys = listOf(
            "notebook_ask_ai",
            "notebook_study_aid_title",
            "notebook_generate_mcqs",
            "notebook_ask_doubt_hint",
            "notebook_save_card",
            "notebook_saved_card",
            "notebook_local_offline_badge"
        )
        keys.forEach { key ->
            assertTrue("Missing EN key: $key", enStrings[key].orEmpty().isNotBlank())
            val hi = hiStrings[key].orEmpty()
            assertTrue("Missing HI key: $key", hi.isNotBlank())
            assertTrue("Expected Devanagari Hindi text for $key, got '$hi'", devanagari.containsMatchIn(hi))
        }
    }
}
