package app.omkar.lockedin

import android.content.Context
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class)
class FocusBridgeActivityHardeningTest {

    @Test
    fun presenceStartIgnoresQueryParamsAndRejectsWhenUnconfigured() {
        val activity = Robolectric.buildActivity(FocusBridgeActivity::class.java).setup().get()
        val presencePrefs = activity.getSharedPreferences("lockedin_presence_prefs", Context.MODE_PRIVATE)
        presencePrefs.edit().clear().commit()
        FocusConfigStore.clearPresenceTarget(activity)

        activity.handleUri(
            Uri.parse("lockedin://focus/presence-start?key=FAKE_KEY&room=evil&peer=p1&name=Attacker")
        )

        assertEquals("", presencePrefs.getString("api_key", ""))
        assertEquals("", FocusConfigStore.getPresenceRoom(activity))
        assertEquals("", FocusConfigStore.getPresencePeer(activity))
        assertEquals("", FocusConfigStore.getPresenceName(activity))
    }

    @Test
    fun presenceStartDoesNotOverwriteExistingInternalPrefs() {
        val activity = Robolectric.buildActivity(FocusBridgeActivity::class.java).setup().get()
        val presencePrefs = activity.getSharedPreferences("lockedin_presence_prefs", Context.MODE_PRIVATE)
        presencePrefs.edit().putString("api_key", "legit-key").commit()
        FocusConfigStore.setPresenceTarget(activity, "room-1", "peer-1", "Scholar")

        activity.handleUri(
            Uri.parse("lockedin://focus/presence-start?key=FAKE_KEY&room=evil&peer=p2&name=Attacker")
        )

        assertEquals("legit-key", presencePrefs.getString("api_key", ""))
        assertEquals("room-1", FocusConfigStore.getPresenceRoom(activity))
        assertEquals("peer-1", FocusConfigStore.getPresencePeer(activity))
        assertEquals("Scholar", FocusConfigStore.getPresenceName(activity))
    }

    @Test
    fun allowlistRejectsUninstalledPackages() {
        val activity = Robolectric.buildActivity(FocusBridgeActivity::class.java).setup().get()
        val fakePkg = "com.evil.uninstalled.pkg"
        val appPkg = RuntimeEnvironment.getApplication().packageName

        activity.handleUri(
            Uri.parse("lockedin://focus/allowlist?packages=$fakePkg,$appPkg")
        )

        val allowlist = FocusConfigStore.getAllowlist(activity)
        assertFalse("Uninstalled package must be rejected", allowlist.contains(fakePkg))
        assertTrue("Own installed package must be preserved", allowlist.contains(appPkg))
    }

    @Test
    fun startAndStopStillToggleFocusState() {
        val activity = Robolectric.buildActivity(FocusBridgeActivity::class.java).setup().get()
        activity.handleUri(Uri.parse("lockedin://focus/start?minutes=25"))
        assertTrue(FocusConfigStore.isFocusing(activity))

        activity.handleUri(Uri.parse("lockedin://focus/stop"))
        assertFalse(FocusConfigStore.isFocusing(activity))
    }

    @Test
    fun manifestLocksDownExportedComponentsAndBackupRules() {
        val manifestFile = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
            File("android-twa/app/src/main/AndroidManifest.xml")
        ).firstOrNull { it.exists() }
            ?: error("Could not locate AndroidManifest.xml from ${File(".").absolutePath}")

        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(manifestFile)
        val androidNs = "http://schemas.android.com/apk/res/android"

        val appNode = doc.getElementsByTagName("application").item(0)
        assertEquals("true", appNode.attributes.getNamedItemNS(androidNs, "allowBackup")?.nodeValue)
        assertEquals(
            "@xml/data_extraction_rules",
            appNode.attributes.getNamedItemNS(androidNs, "dataExtractionRules")?.nodeValue
        )
        assertEquals(
            "@xml/backup_rules",
            appNode.attributes.getNamedItemNS(androidNs, "fullBackupContent")?.nodeValue
        )

        fun exportedAttr(tag: String, componentName: String): String? {
            val nodes = doc.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val n = nodes.item(i)
                if (n.attributes.getNamedItemNS(androidNs, "name")?.nodeValue == componentName) {
                    return n.attributes.getNamedItemNS(androidNs, "exported")?.nodeValue
                }
            }
            return null
        }

        assertEquals("false", exportedAttr("activity", ".FocusBridgeActivity"))
        assertEquals("false", exportedAttr("receiver", ".PresenceBootReceiver"))
        assertEquals("false", exportedAttr("service", ".nativeui.audio.FocusSoundscapeService"))

        val manifestText = manifestFile.readText()
        assertFalse(
            "FocusBridgeActivity lockedin://focus intent filter should be removed",
            manifestText.contains("android:host=\"focus\"")
        )
    }
}
