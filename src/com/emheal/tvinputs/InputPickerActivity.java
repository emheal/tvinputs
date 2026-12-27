package com.emheal.tvinputs;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Full screen picker: centred INPUTS title, one wide glass row per HDMI input
 * and a final row split into SETTINGS and START WITH.
 */
public class InputPickerActivity extends Activity {

    private TextView startSub;
    private TextView clockTime;
    private TextView clockDate;
    private View firstRow;
    private View powerBtn;
    private View screenOffBtn;
    private boolean initialFocus;

    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            scheduleClockTick();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(buildUi());
        StartupService.ensure(this);
        StartupService.pickerOpened();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStart();
        startClock();
    }

    @Override
    protected void onPause() {
        stopClock();
        super.onPause();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        // Re-launched while already alive (the common case for the remote button):
        // the user wants the picker now, so suppress a wake auto-start.
        StartupService.pickerOpened();
    }

    @Override
    protected void onPostResume() {
        super.onPostResume();
        if (!initialFocus && firstRow != null) {
            initialFocus = true;
            firstRow.requestFocus();
        }
    }

    // ---------------------------------------------------------------- UI

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);

        ImageView bg = new ImageView(this);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg.setImageResource(R.drawable.wallpaper);
        root.addView(bg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout clock = buildClock();
        FrameLayout.LayoutParams clockLp = new FrameLayout.LayoutParams(
                dp(220), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        clockLp.topMargin = dp(26);
        clockLp.leftMargin = dp(26);
        root.addView(clock, clockLp);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER);
        column.setPadding(0, 0, 0, 0);
        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        powerBtn = buildPowerButton();
        screenOffBtn = buildScreenOffButton();
        LinearLayout corner = new LinearLayout(this);
        corner.setOrientation(LinearLayout.VERTICAL);
        corner.addView(powerBtn, new LinearLayout.LayoutParams(dp(56), dp(56)));
        LinearLayout.LayoutParams offLp = new LinearLayout.LayoutParams(dp(56), dp(56));
        offLp.topMargin = dp(12);
        corner.addView(screenOffBtn, offLp);
        FrameLayout.LayoutParams cornerLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        cornerLp.topMargin = dp(26);
        cornerLp.rightMargin = dp(26);
        root.addView(corner, cornerLp);

        TextView title = new TextView(this);
        title.setText("INPUTS");
        title.setTextSize(14);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.34f);
        title.setTextColor(0xE6FFFFFF);
        title.setGravity(Gravity.CENTER);
        title.setIncludeFontPadding(false);
        column.addView(title);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                dp(540), ViewGroup.LayoutParams.WRAP_CONTENT);
        listLp.topMargin = dp(18);
        column.addView(list, listLp);

        firstRow = addRow(list, "HDMI 1", "XBOX", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(Hdmi1Activity.class);
            }
        });

        addRow(list, "HDMI 2", "Apple TV", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(Hdmi2Activity.class);
            }
        });

        addRow(list, "HDMI 3", "Nintendo Switch 2", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(Hdmi3Activity.class);
            }
        });

        // final row: two halves, SETTINGS | START WITH
        LinearLayout split = new LinearLayout(this);
        split.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams splitLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(74));
        splitLp.topMargin = dp(34);
        list.addView(split, splitLp);

        View settings = half("Settings", "Fire TV settings", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        lp.rightMargin = dp(7);
        split.addView(settings, lp);

        View start = half("START WITH", "None", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showStartupDialog();
            }
        });
        startSub = (TextView) start.getTag();
        lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        lp.leftMargin = dp(7);
        split.addView(start, lp);

        TextView hint = new TextView(this);
        hint.setText("OK to select   •   BACK to close");
        hint.setTextSize(11);
        hint.setTextColor(0x59FFFFFF);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(30);
        column.addView(hint, hlp);

        // D-pad: UP from the first input reaches the screen-off button, UP
        // again the power button; DOWN walks back the same way.
        firstRow.setId(View.generateViewId());
        int offId = screenOffBtn.getId();
        int powerId = powerBtn.getId();
        firstRow.setNextFocusUpId(offId);
        screenOffBtn.setNextFocusUpId(powerId);
        screenOffBtn.setNextFocusDownId(firstRow.getId());
        powerBtn.setNextFocusDownId(offId);

        return root;
    }

    private LinearLayout buildClock() {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);

        clockTime = new TextView(this);
        clockTime.setTextSize(28);
        clockTime.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        clockTime.setTextColor(Color.WHITE);
        clockTime.setIncludeFontPadding(false);
        clockTime.setLetterSpacing(0.01f);
        block.addView(clockTime);

        clockDate = new TextView(this);
        clockDate.setTextSize(13);
        clockDate.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        clockDate.setTextColor(0xA6FFFFFF);
        clockDate.setIncludeFontPadding(false);
        clockDate.setLetterSpacing(0.015f);
        LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        dateLp.topMargin = dp(2);
        block.addView(clockDate, dateLp);

        return block;
    }

    private void startClock() {
        clockHandler.removeCallbacks(clockTick);
        updateClock();
        scheduleClockTick();
    }

    private void stopClock() {
        clockHandler.removeCallbacks(clockTick);
    }

    private void scheduleClockTick() {
        long now = System.currentTimeMillis();
        // Refresh just after the next minute boundary.
        clockHandler.removeCallbacks(clockTick);
        clockHandler.postDelayed(clockTick, 60000L - (now % 60000L) + 50L);
    }

    private void updateClock() {
        Date now = new Date();
        clockTime.setText(android.text.format.DateFormat.getTimeFormat(this).format(now));
        String pattern = android.text.format.DateFormat.getBestDateTimePattern(
                Locale.getDefault(), "EEE d MMM");
        String date = new SimpleDateFormat(pattern, Locale.getDefault()).format(now);
        clockDate.setText(date.replace(", ", " ").replace(",", " "));
    }

    private View buildPowerButton() {
        return roundButton(R.drawable.ic_power, "Power off", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                powerOff();
            }
        });
    }

    private View buildScreenOffButton() {
        return roundButton(R.drawable.ic_screen_off, "Screen off",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        screenOff();
                    }
                });
    }

    private View roundButton(int iconRes, String desc, View.OnClickListener click) {
        FrameLayout button = new FrameLayout(this);
        button.setId(View.generateViewId());
        button.setBackgroundResource(R.drawable.power_bg);
        button.setFocusable(true);
        button.setClickable(true);
        button.setContentDescription(desc);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(
                dp(26), dp(26), Gravity.CENTER);
        button.addView(icon, iconLp);

        button.setOnClickListener(click);
        return button;
    }

    private View addRow(LinearLayout list, String title, String sub,
                        View.OnClickListener click) {
        LinearLayout row = row(title, sub, click, 24);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(74));
        lp.topMargin = dp(14);
        list.addView(row, lp);
        return row;
    }

    private View half(String title, String sub, View.OnClickListener click) {
        return row(title, sub, click, 21);
    }

    private LinearLayout row(String title, String sub,
                             View.OnClickListener click, int titleSp) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.row_item_selector);
        row.setFocusable(true);
        row.setClickable(true);
        row.setPadding(dp(24), 0, dp(20), 0);
        row.setOnClickListener(click);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(titleSp);
        t.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        t.setTextColor(Color.WHITE);
        t.setSingleLine(true);
        texts.addView(t);

        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextSize(12);
        s.setTextColor(0xB3FFFFFF);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(4);
        texts.addView(s, slp);

        row.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.ic_chevron);
        row.addView(chevron, new LinearLayout.LayoutParams(dp(22), dp(22)));

        row.setTag(s);
        return row;
    }

    /**
     * Switch the panel backlight off and hand the foreground to a black,
     * key-catching activity. Audio from whatever is playing keeps going; any
     * remote key brings the picture back to the app that was underneath.
     */
    private void screenOff() {
        try {
            Intent i = new Intent(this, ScreenOffActivity.class);
            // Run the dark screen in its own task so that closing the picker
            // leaves the app that was playing underneath as the task to
            // return to when the screen wakes.
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finishAndRemoveTask();
        } catch (Exception ignored) {
            // stay in the picker
        }
    }

    // ------------------------------------------------------------ actions

    /**
     * Put the TV to sleep. A TV has no keyguard, so a device admin's
     * {@code lockNow()} is the supported way to force sleep without the
     * system-level DEVICE_POWER permission. Fall back to the hidden
     * {@code PowerManager.goToSleep()} where the platform allows it.
     */
    private void powerOff() {
        ComponentName admin = new ComponentName(this, AdminReceiver.class);
        DevicePolicyManager dpm =
                (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        if (dpm != null) {
            if (dpm.isAdminActive(admin)) {
                try {
                    dpm.lockNow();
                    return;
                } catch (Exception ignored) {
                    // fall through to the power-manager path
                }
            } else {
                try {
                    Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
                    i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin);
                    i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                            "Lets the Power button put the TV to sleep.");
                    startActivity(i);
                    Toast.makeText(this,
                            "Enable TV Inputs as a device admin, then press Power again",
                            Toast.LENGTH_LONG).show();
                    return;
                } catch (Exception ignored) {
                    // this build has no device-admin UI; rely on the fallback
                }
            }
        }
        if (tryGoToSleep()) {
            return;
        }
        Toast.makeText(this, "Power off is not permitted on this device",
                Toast.LENGTH_SHORT).show();
    }

    private boolean tryGoToSleep() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm == null) return false;
            pm.getClass().getMethod("goToSleep", long.class)
                    .invoke(pm, SystemClock.uptimeMillis());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void onBackPressed() {
        // If the picker was opened over a running input, BACK means "cancel,
        // put me back" rather than "drop to the Fire TV home".
        Class<?> back = Prefs.activityForInputId(HdmiActivity.LAST);
        if (back != null) {
            try {
                startActivity(new Intent(this, back));
                return;
            } catch (Exception ignored) {
                // fall through to the normal close
            }
        }
        super.onBackPressed();
    }

    private void refreshStart() {
        String v = Prefs.getStartup(this);
        if (Prefs.NONE.equals(v)) {
            startSub.setText("None");
        } else {
            startSub.setText(Prefs.labelFor(v));
        }
        startSub.setTextColor(Prefs.NONE.equals(v)
                ? 0xB3FFFFFF : 0xFFFF7DBB);
    }

    private void showStartupDialog() {
        StartupDialog d = new StartupDialog(this, new StartupDialog.Listener() {
            @Override
            public void onStartupChosen(String value) {
                refreshStart();
                StartupService.ensure(InputPickerActivity.this);
                String msg = Prefs.NONE.equals(value)
                        ? "Normal start"
                        : "Starts on " + Prefs.labelFor(value) + " when the TV wakes";
                Toast.makeText(InputPickerActivity.this, msg, Toast.LENGTH_SHORT).show();
            }
        });
        d.show();
    }

    private void open(Class<?> target) {
        try {
            startActivity(new Intent(this, target));
        } catch (Exception ignored) {
            // input not available; stay in the picker
        }
    }

    private void openSettings() {
        try {
            Intent i = new Intent();
            i.setClassName("com.amazon.tv.launcher",
                    "com.amazon.tv.launcher.ui.MainSettingsActivity");
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
            } catch (Exception ignored) {
            }
        }
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
