package app.omkar.lockedin.nativeui.data

/**
 * Pure, unit-testable study-app allowlist and YouTube lecture protection rules.
 */
object StudyAppAllowlistLogic {
    val YOUTUBE_PACKAGES: Set<String> = setOf(
        "com.google.android.youtube",
        "com.google.android.apps.youtube.revanced",
        "app.revanced.android.youtube"
    )

    val PHYSICS_WALLAH_PACKAGES: Set<String> = setOf(
        "xyz.penpencil.physicswala",
        "com.penpencil.physicswala",
        "com.physicswallah.app"
    )

    @JvmStatic
    fun isYouTubePackage(pkg: String?): Boolean {
        val clean = pkg?.trim().orEmpty()
        return clean.isNotEmpty() && clean in YOUTUBE_PACKAGES
    }

    @JvmStatic
    fun isPhysicsWallahPackage(pkg: String?): Boolean {
        val clean = pkg?.trim().orEmpty()
        return clean.isNotEmpty() && clean in PHYSICS_WALLAH_PACKAGES
    }

    /**
     * Determines whether an app package is allowed during focus.
     * YouTube / Physics Wallah study toggles override stale manual blocks so students
     * are never falsely blocked after enabling Study Apps Allowed mode.
     */
    @JvmStatic
    fun isPackageAllowed(
        pkg: String?,
        allowYouTube: Boolean,
        allowPhysicsWallah: Boolean,
        customAllowlist: Set<String>,
        protectedPackages: Set<String>,
        blockedPackages: Set<String>,
        isFocusing: Boolean,
        isStrictMode: Boolean
    ): Boolean {
        val clean = pkg?.trim().orEmpty()
        if (clean.isEmpty()) return true
        if (clean in protectedPackages) return true
        if (allowYouTube && isYouTubePackage(clean)) return true
        if (allowPhysicsWallah && isPhysicsWallahPackage(clean)) return true
        if (clean in blockedPackages) return false
        if (clean in customAllowlist) return true
        if (!isFocusing || !isStrictMode) return true
        return false
    }

    /**
     * Prevents false-positive YouTube overlays during fullscreen lectures when the
     * channel label is hidden by YouTube's player UI after the video was already verified.
     */
    @JvmStatic
    fun shouldSuppressFullscreenChannelBlock(
        channelText: String,
        isWatchPage: Boolean,
        lastVerifiedWatchAtMs: Long,
        nowMs: Long,
        graceWindowMs: Long = 120 * 60_000L
    ): Boolean {
        if (!isWatchPage) return false
        if (channelText.isNotBlank()) return false
        return lastVerifiedWatchAtMs > 0L && (nowMs - lastVerifiedWatchAtMs) in 0L..graceWindowMs
    }
}
