package app.omkar.lockedin;

import android.app.admin.DeviceAdminReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

/**
 * Optional Device Admin receiver for anti-uninstall protection during active focus blocks.
 * Only active when explicitly opted-in by the user in Focus Guard settings.
 */
public class FocusDeviceAdminReceiver extends DeviceAdminReceiver {
    @Override
    public void onEnabled(Context context, Intent intent) {
        super.onEnabled(context, intent);
        FocusConfigStore.setAntiUninstallEnabled(context, true);
        Toast.makeText(context, "LOCKED-IN Anti-Uninstall Lock enabled", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onDisabled(Context context, Intent intent) {
        super.onDisabled(context, intent);
        FocusConfigStore.setAntiUninstallEnabled(context, false);
        Toast.makeText(context, "LOCKED-IN Anti-Uninstall Lock disabled", Toast.LENGTH_SHORT).show();
    }

    @Override
    public CharSequence onDisableRequested(Context context, Intent intent) {
        if (FocusConfigStore.isFocusing(context)) {
            return "Your LOCKED-IN focus session is still running. Finish your block or take a scheduled break first.";
        }
        return null;
    }
}
