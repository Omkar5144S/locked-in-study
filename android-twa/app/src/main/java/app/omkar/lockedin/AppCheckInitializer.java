package app.omkar.lockedin;

import android.content.Context;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.AppCheckProviderFactory;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;

/**
 * Installs Firebase App Check provider factory per build type.
 * Debug builds use DebugAppCheckProviderFactory; release builds use PlayIntegrityAppCheckProviderFactory.
 */
public final class AppCheckInitializer {
    private static final String TAG = "AppCheckInitializer";

    private AppCheckInitializer() {}

    public static AppCheckProviderFactory selectFactory(boolean isDebug) {
        return isDebug
                ? DebugAppCheckProviderFactory.getInstance()
                : PlayIntegrityAppCheckProviderFactory.getInstance();
    }

    public static boolean install(Context context, boolean isDebug) {
        try {
            Context appCtx = context.getApplicationContext() != null ? context.getApplicationContext() : context;
            AppCheckProviderFactory factory = selectFactory(isDebug);
            if (FirebaseApp.getApps(appCtx).isEmpty()) {
                FirebaseApp.initializeApp(appCtx);
            }
            if (FirebaseApp.getApps(appCtx).isEmpty()) {
                return false;
            }
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory);
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "App Check init skipped: " + t.getMessage());
            return false;
        }
    }
}
