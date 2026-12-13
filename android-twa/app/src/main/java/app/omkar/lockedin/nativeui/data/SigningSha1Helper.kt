package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/**
 * Runtime APK signing SHA-1 reader and formatter for OAuth diagnostics.
 */
object SigningSha1Helper {

    fun formatSha1Hex(digest: ByteArray): String =
        digest.joinToString(":") { "%02X".format(it) }

    fun sha1FingerprintFromCertBytes(certBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        return formatSha1Hex(digest)
    }

    @Suppress("DEPRECATION")
    fun getAppSigningSha1(context: Context): String = runCatching {
        val pm = context.packageManager
        val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                ?: info.signingInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
        } else {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        }
        if (certBytes == null || certBytes.isEmpty()) "(unavailable)" else sha1FingerprintFromCertBytes(certBytes)
    }.getOrDefault("(unavailable)")
}
