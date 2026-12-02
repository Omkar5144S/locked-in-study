package app.omkar.lockedin;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Restores a still-active focus/presence session after the phone restarts. */
public class PresenceBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !"android.intent.action.QUICKBOOT_POWERON".equals(action)) return;
        if (!FocusConfigStore.isFocusing(ctx) || !FocusConfigStore.hasPresenceTarget(ctx)) return;

        try {
            Intent svc = new Intent(ctx, FocusMonitorService.class);
            svc.setAction(FocusMonitorService.ACTION_START);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(svc);
            } else {
                ctx.startService(svc);
            }
        } catch (Exception ignored) {
            // Android may block foreground starts from boot on some OEMs;
            // the next app launch restores the session instead.
        }
    }
}
