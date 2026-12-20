package app.omkar.lockedin.core.model

/**
 * Pro-ready Entitlements seam introduced in v3.0.0 Ascendant.
 * All features remain 100% free and entitled at launch; no paywall UI exists.
 */
enum class ProFeature(val key: String, val displayName: String) {
    // internal name kept for compat; user-facing = Sensei
    UNLIMITED_COPILOT_ARTIFACTS("unlimited_copilot_artifacts", "Unlimited AI Sensei Artifacts"),
    ADVANCED_CONSTELLATION_INSIGHTS("advanced_constellation_insights", "Constellation Mastery Insights"),
    MULTI_DEVICE_SYNC_PRIORITY("multi_device_sync_priority", "Cloud Sync Priority"),
    CUSTOM_AURORA_THEMES("custom_aurora_themes", "Aurora / Prism Theme Family"),
    STUDY_POD_ANALYTICS("study_pod_analytics", "Study Pod Deep Analytics")
}

data class EntitlementStatus(
    val feature: ProFeature,
    val isEntitled: Boolean,
    val reason: String
)

interface Entitlements {
    val tierLabel: String
    val paywallEnabled: Boolean
    fun isEntitled(feature: ProFeature): Boolean
    fun statusFor(feature: ProFeature): EntitlementStatus
    fun allStatuses(): List<EntitlementStatus>
}

/**
 * Default v3.0.0 launch implementation: every student gets every feature free.
 */
object FreeLaunchEntitlements : Entitlements {
    override val tierLabel: String = "Ascendant Free"
    override val paywallEnabled: Boolean = false

    override fun isEntitled(feature: ProFeature): Boolean = true

    override fun statusFor(feature: ProFeature): EntitlementStatus = EntitlementStatus(
        feature = feature,
        isEntitled = true,
        reason = "Free for all students in v3.0.0 Ascendant"
    )

    override fun allStatuses(): List<EntitlementStatus> =
        ProFeature.entries.map(::statusFor)
}

object EntitlementsProvider {
    @Volatile
    var current: Entitlements = FreeLaunchEntitlements
        private set

    fun install(entitlements: Entitlements) {
        current = entitlements
    }

    fun resetToDefault() {
        current = FreeLaunchEntitlements
    }
}
