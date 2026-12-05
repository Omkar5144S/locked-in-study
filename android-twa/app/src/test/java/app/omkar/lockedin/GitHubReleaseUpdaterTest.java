package app.omkar.lockedin;

import org.junit.Test;
import static org.junit.Assert.*;

public class GitHubReleaseUpdaterTest {
    @Test public void comparesThreeAndFourPartVersions() {
        assertTrue(GitHubReleaseUpdater.isNewerVersion("1.5.9.1", "1.5.9"));
        assertTrue(GitHubReleaseUpdater.isNewerVersion("1.5.9.2", "1.5.9.1"));
        assertFalse(GitHubReleaseUpdater.isNewerVersion("1.5.9", "1.5.9.1"));
    }

    @Test public void milestoneReleaseIsNewerThanInstalledV1626() {
        assertTrue(GitHubReleaseUpdater.isNewerVersion("v1.6.3.0", "1.6.2.6"));
        assertFalse(GitHubReleaseUpdater.isNewerVersion("1.6.3.0", "1.6.3.0"));
    }

    @Test public void missingComponentsAreZeroAndEqualVersionsAreNotNewer() {
        assertFalse(GitHubReleaseUpdater.isNewerVersion("1.5.9.0", "1.5.9"));
        assertFalse(GitHubReleaseUpdater.isNewerVersion("1.5.9", "1.5.9"));
        assertFalse(GitHubReleaseUpdater.isNewerVersion("1.5.9.2", "1.5.9.2"));
    }

    @Test public void prereleaseIsOlderThanItsReleaseAndSuffixesAreIgnoredSafely() {
        assertTrue(GitHubReleaseUpdater.isNewerVersion("1.5.9", "1.5.9-rc.1"));
        assertFalse(GitHubReleaseUpdater.isNewerVersion("1.5.9-beta", "1.5.9"));
        assertTrue(GitHubReleaseUpdater.isNewerVersion("1.5.9-beta.2", "1.5.9-beta.1"));
        assertTrue(GitHubReleaseUpdater.isNewerVersion("v1.5.10+build.3", "1.5.9-rc.1"));
    }
}
