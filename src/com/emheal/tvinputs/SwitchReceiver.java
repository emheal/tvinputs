package com.emheal.tvinputs;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Optional automation hook:
 * adb shell am broadcast -a com.emheal.tvinputs.SWITCH --es input hdmi2
 */
public class SwitchReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String value = intent.getStringExtra("input");
        Class<?> target = Prefs.activityFor(value);
        if (target == null) {
            return;
        }
        Intent i = new Intent(context, target);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(i);
        } catch (Exception ignored) {
        }
    }
}
