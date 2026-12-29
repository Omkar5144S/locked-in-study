package app.omkar.lockedin.nativeui.data

import android.app.Application
import android.content.Context
import app.omkar.lockedin.PresenceAuth
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * G3 (Patch 4.5 rec #1): Verifies AccountMigrationManager.deleteAccount ordering:
 * cloud delete -> Auth delete -> clearLocalUserData, and ensures local data is NOT
 * cleared if cloud delete or Auth delete fails.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DeleteAccountOrderingTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        AccountMigrationManager.resetDeleteHooksForTest()
        context.getSharedPreferences("lockedin_auth_onboarding_v1", Context.MODE_PRIVATE)
            .edit()
            .putString("signed_in_email", "student@example.com")
            .putBoolean("is_guest_mode", false)
            .commit()
        PresenceAuth.configure(context, "test-api-key")
        PresenceAuth.storeSession(
            context,
            JSONObject()
                .put("idToken", "test-id-token")
                .put("refreshToken", "test-refresh-token")
                .put("localId", "test-uid")
                .put("expiresIn", "3600")
        )
    }

    @After
    fun tearDown() {
        AccountMigrationManager.resetDeleteHooksForTest()
    }

    @Test
    fun deleteAccountRunsCloudThenAuthThenLocalClear() = runBlocking {
        val order = mutableListOf<String>()
        AccountMigrationManager.cloudDeleter = { _, _, _ ->
            order.add("cloud")
            true
        }
        AccountMigrationManager.authAccountDeleter = { _, _ ->
            order.add("auth")
            JSONObject()
        }
        AccountMigrationManager.localDataClearer = {
            order.add("local")
        }

        val result = AccountMigrationManager.deleteAccount(context)
        assertTrue(result is AccountMigrationManager.DeleteAccountResult.Success)
        assertEquals(listOf("cloud", "auth", "local"), order)
    }

    @Test
    fun deleteAccountDoesNotClearLocalWhenCloudDeleteFails() = runBlocking {
        val order = mutableListOf<String>()
        AccountMigrationManager.cloudDeleter = { _, _, _ ->
            order.add("cloud")
            false
        }
        AccountMigrationManager.authAccountDeleter = { _, _ ->
            order.add("auth")
            JSONObject()
        }
        AccountMigrationManager.localDataClearer = {
            order.add("local")
        }

        val result = AccountMigrationManager.deleteAccount(context)
        assertTrue(result is AccountMigrationManager.DeleteAccountResult.Failure)
        assertEquals(listOf("cloud"), order)
    }

    @Test
    fun deleteAccountDoesNotClearLocalWhenRequiresRecentLogin() = runBlocking {
        val order = mutableListOf<String>()
        AccountMigrationManager.cloudDeleter = { _, _, _ ->
            order.add("cloud")
            true
        }
        AccountMigrationManager.authAccountDeleter = { _, _ ->
            order.add("auth")
            JSONObject().put("error", JSONObject().put("message", "CREDENTIAL_TOO_OLD_LOGIN_AGAIN REQUIRES_RECENT_LOGIN"))
        }
        AccountMigrationManager.localDataClearer = {
            order.add("local")
        }

        val result = AccountMigrationManager.deleteAccount(context)
        assertTrue(result is AccountMigrationManager.DeleteAccountResult.RequiresRecentLogin)
        assertEquals(listOf("cloud", "auth"), order)
    }
}
