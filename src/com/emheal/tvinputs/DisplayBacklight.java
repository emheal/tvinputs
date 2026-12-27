package com.emheal.tvinputs;

import android.content.Context;
import android.os.IBinder;
import android.provider.Settings;
import android.util.Log;

import org.lsposed.hiddenapibypass.HiddenApiBypass;

import java.lang.reflect.Method;

/**
 * Turns the panel backlight off while leaving the TV awake, so audio keeps
 * playing with a completely dark screen.
 *
 * Android has no public API for this. The system's own brightness controller
 * reaches the composer through the hidden
 * {@code SurfaceControl.setDisplayBrightness(token, float)} call, where -1
 * means "backlight off". We reach the same call by reflecting into it after
 * exempting ourselves from hidden-API checks.
 */
final class DisplayBacklight {

    private static final String TAG = "TVInputs";

    private static boolean sReady;
    private static IBinder sToken;
    private static Method sSetBrightness;

    private DisplayBacklight() {
    }

    private static synchronized boolean init() {
        if (sReady) return true;
        try {
            HiddenApiBypass.setHiddenApiExemptions("");
        } catch (Throwable t) {
            Log.w(TAG, "hidden API exemption failed", t);
        }
        try {
            Class<?> sc = Class.forName("android.view.SurfaceControl");
            Object token = sc.getDeclaredMethod("getInternalDisplayToken").invoke(null);
            if (!(token instanceof IBinder)) return false;
            Method m = sc.getDeclaredMethod("setDisplayBrightness",
                    IBinder.class, float.class);
            m.setAccessible(true);
            sToken = (IBinder) token;
            sSetBrightness = m;
            sReady = true;
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "display backlight control unavailable", t);
            return false;
        }
    }

    private static boolean set(float brightness) {
        if (!init()) return false;
        try {
            boolean ok = Boolean.TRUE.equals(sSetBrightness.invoke(null, sToken, brightness));
            Log.i(TAG, "display brightness " + brightness + " ok=" + ok);
            return ok;
        } catch (Throwable t) {
            Log.w(TAG, "setDisplayBrightness failed", t);
            return false;
        }
    }

    /** Backlight fully off; the TV stays awake and audio keeps playing. */
    static boolean off() {
        return set(-1f);
    }

    /** Put the backlight back to the user's normal brightness setting. */
    static boolean restore(Context context) {
        float b = 1f;
        try {
            b = Settings.System.getFloat(context.getContentResolver(),
                    "screen_brightness_float", -1f);
            if (b < 0f || b > 1f) {
                int v = Settings.System.getInt(context.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS, 255);
                b = Math.max(0f, Math.min(1f, v / 255f));
            }
        } catch (Throwable ignored) {
            // keep the 1f default
        }
        return set(b);
    }
}
