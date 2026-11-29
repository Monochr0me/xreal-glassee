package com.esfle.glassesmode;

import android.os.Handler;

/** Release builds have no adb test hook. See the debug version of this class. */
final class DebugHooks {
    private DebugHooks() {
    }

    static void register(GlassesService service, Handler handler) {
    }

    static void unregister(GlassesService service) {
    }
}
