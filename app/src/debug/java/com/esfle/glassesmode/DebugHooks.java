package com.esfle.glassesmode;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;

/**
 * adb testing hook, compiled into debug builds only (the release build has an empty version of this class,
 * so a release APK has no receiver at all, and no reference to the DUMP permission).
 *
 * <pre>adb shell am broadcast -a com.esfle.glassesmode.TOGGLE</pre>
 *
 * Only senders that hold android.permission.DUMP (the adb shell) can trigger it.
 */
final class DebugHooks {
    private static final String ACTION_TOGGLE = "com.esfle.glassesmode.TOGGLE";
    private static BroadcastReceiver receiver;

    private DebugHooks() {
    }

    static void register(GlassesService service, Handler handler) {
        unregister(service);
        receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                service.toggleForDebug();
            }
        };
        service.registerReceiver(receiver, new IntentFilter(ACTION_TOGGLE), Manifest.permission.DUMP, handler,
                Context.RECEIVER_EXPORTED);
    }

    static void unregister(GlassesService service) {
        if (receiver != null) {
            try {
                service.unregisterReceiver(receiver);
            } catch (Exception ignored) {
            }
            receiver = null;
        }
    }
}
