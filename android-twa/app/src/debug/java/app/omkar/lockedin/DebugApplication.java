package app.omkar.lockedin;

import leakcanary.LeakCanary;

/**
 * Debug-only Application subclass that configures LeakCanary.
 * Excluded from release builds via the debug sourceSet.
 */
public class DebugApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        LeakCanary.Config config = LeakCanary.getConfig().newBuilder()
                .retainedVisibleThreshold(5)
                .build();
        LeakCanary.setConfig(config);
    }
}
