package app.omkar.lockedin.nativeui.data

/**
 * Client-side visibility gate for the Admin section in Settings.
 * Security is enforced server-side in firestore.rules via isAdmin().
 */
object AdminGate {
    fun isAdmin(currentEmail: String?, adminEmail: String): Boolean =
        adminEmail.isNotBlank() &&
            !currentEmail.isNullOrBlank() &&
            currentEmail.trim().equals(adminEmail.trim(), ignoreCase = true)
}
