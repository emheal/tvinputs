package com.emheal.tvinputs;

import android.content.Context;
import android.content.SharedPreferences;

/** Small wrapper around the single persisted preference: which input to start on. */
public final class Prefs {

    public static final String NONE = "none";
    public static final String HDMI1 = "hdmi1";
    public static final String HDMI2 = "hdmi2";
    public static final String HDMI3 = "hdmi3";

    private static final String FILE = "tv_inputs";
    private static final String KEY_STARTUP = "startup_input";

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static String getStartup(Context c) {
        String v = sp(c).getString(KEY_STARTUP, NONE);
        return v == null ? NONE : v;
    }

    public static void setStartup(Context c, String value) {
        // commit() on purpose: the choice must survive the app being killed.
        sp(c).edit().putString(KEY_STARTUP, value == null ? NONE : value).commit();
    }

    /** Returns the activity to launch for a startup choice, or null for "none". */
    public static Class<?> activityFor(String value) {
        if (HDMI1.equals(value)) return Hdmi1Activity.class;
        if (HDMI2.equals(value)) return Hdmi2Activity.class;
        if (HDMI3.equals(value)) return Hdmi3Activity.class;
        return null;
    }

    /** TV input id used by the MediaTek HDMI inputs. */
    public static String inputIdFor(String value) {
        if (HDMI1.equals(value)) return "com.mediatek.tis/.HdmiInputService/HW2";
        if (HDMI2.equals(value)) return "com.mediatek.tis/.HdmiInputService/HW3";
        if (HDMI3.equals(value)) return "com.mediatek.tis/.HdmiInputService/HW4";
        return null;
    }

    /** Reverse of {@link #inputIdFor}, used to restore the previous input. */
    public static Class<?> activityForInputId(String id) {
        if (id == null) return null;
        if (id.endsWith("/HW2")) return Hdmi1Activity.class;
        if (id.endsWith("/HW3")) return Hdmi2Activity.class;
        if (id.endsWith("/HW4")) return Hdmi3Activity.class;
        return null;
    }

    public static String labelFor(String value) {
        if (HDMI1.equals(value)) return "XBOX";
        if (HDMI2.equals(value)) return "Apple TV";
        if (HDMI3.equals(value)) return "Nintendo Switch 2";
        return "None";
    }
}
