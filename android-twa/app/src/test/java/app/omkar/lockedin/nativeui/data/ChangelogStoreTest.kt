package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangelogStoreTest {

    @Test
    fun neverShowsOnFreshInstallOrDowngrade() {
        assertFalse(ChangelogStore.shouldShowChangelog(lastSeenVersionCode = -1, currentVersionCode = 301))
        assertFalse(ChangelogStore.shouldShowChangelog(lastSeenVersionCode = 0, currentVersionCode = 301))
        assertFalse(ChangelogStore.shouldShowChangelog(lastSeenVersionCode = 302, currentVersionCode = 301))
        assertFalse(ChangelogStore.shouldShowChangelog(lastSeenVersionCode = 301, currentVersionCode = 301))
    }

    @Test
    fun showsOnlyOnRealUpgrade() {
        assertTrue(ChangelogStore.shouldShowChangelog(lastSeenVersionCode = 300, currentVersionCode = 301))
        assertTrue(ChangelogStore.shouldShowChangelog(lastSeenVersionCode = 301, currentVersionCode = 302))
        assertFalse(ChangelogStore.shouldShowChangelog(lastSeenVersionCode = 302, currentVersionCode = 302))
        assertFalse(ChangelogStore.shouldShowChangelog(lastSeenVersionCode = 303, currentVersionCode = 302))
        assertFalse(ChangelogStore.shouldShowChangelog(lastSeenVersionCode = -1, currentVersionCode = 302))
    }
}
