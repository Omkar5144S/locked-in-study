package app.omkar.lockedin.nativeui.data

/**
 * Client-side visibility gate for the Admin section in Settings.
 * Security is enforced server-side in firestore.rules via isAdmin().
 */
object AdminGate {
    fun isAdmin(currentUid: String?, adminUid: String): Boolean =
        adminUid.isNotBlank() && !currentUid.isNullOrBlank() && currentUid == adminUid
}
