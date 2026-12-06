package com.emheal.tvinputs;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Watches for the display waking up and tunes the input the user picked in
 * the "START WITH" row. Stays quiet (stops itself) when "NONE" is selected.
 */
public class StartupService extends Service {

    private static final String CHANNEL = "startup";
    private static final int NOTIFICATION_ID = 41;
    private static final long MIN_GAP_MS = 8000L;
    /** Ignore the wake that happens while the box is still cold booting. */
    private static final long COLD_BOOT_GUARD_MS = 90000L;

    private static long lastFire;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean registered;

    private final BroadcastReceiver screenOn = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        fire();
                    }
                }, 1200L);
            }
        }
    };

    public static void ensure(Context context) {
        Context app = context.getApplicationContext();
        Intent i = new Intent(app, StartupService.class);
        if (Prefs.NONE.equals(Prefs.getStartup(app))) {
            app.stopService(i);
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            app.startForegroundService(i);
        } else {
            app.startService(i);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Prefs.NONE.equals(Prefs.getStartup(this))) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startForeground(NOTIFICATION_ID, buildNotification());
        if (!registered) {
            registerReceiver(screenOn, new IntentFilter(Intent.ACTION_SCREEN_ON));
            registered = true;
        }
        return START_STICKY;
    }

    private void fire() {
        String pref = Prefs.getStartup(this);
        if (Prefs.NONE.equals(pref)) {
            stopSelf();
            return;
        }
        if (SystemClock.elapsedRealtime() < COLD_BOOT_GUARD_MS) {
            return;
        }
        Class<?> target = Prefs.activityFor(pref);
        if (target == null) {
            return;
        }
        String wanted = Prefs.inputIdFor(pref);
        if (wanted != null && wanted.equals(HdmiActivity.CURRENT)) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (now - lastFire < MIN_GAP_MS) {
            return;
        }
        lastFire = now;
        Intent i = new Intent(this, target);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try {
            startActivity(i);
        } catch (Exception ignored) {
            // Background start refused; nothing else we can do.
        }
    }

    private Notification buildNotification() {
        NotificationManager nm =
                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL, "Startup input", NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            ch.setSound(null, null);
            nm.createNotificationChannel(ch);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_input)
                .setContentTitle("TV Inputs")
                .setContentText("Starts on " + Prefs.labelFor(Prefs.getStartup(this)))
                .setOngoing(true)
                .setShowWhen(false);
        return b.build();
    }

    @Override
    public void onDestroy() {
        if (registered) {
            unregisterReceiver(screenOn);
            registered = false;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
