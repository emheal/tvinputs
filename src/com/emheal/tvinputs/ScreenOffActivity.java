package com.emheal.tvinputs;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * Black, key-catching screen with the backlight switched off. Audio from
 * whatever was playing keeps going. Any key press (volume keys excepted)
 * brings the picture back and closes this activity.
 */
public class ScreenOffActivity extends Activity {

    private boolean woke;
    private boolean brightnessRestored;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_FULLSCREEN);

        View black = new View(this);
        black.setBackgroundColor(Color.BLACK);
        setContentView(black);

        DisplayBacklight.off();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (key == KeyEvent.KEYCODE_VOLUME_UP
                || key == KeyEvent.KEYCODE_VOLUME_DOWN
                || key == KeyEvent.KEYCODE_VOLUME_MUTE
                || key == KeyEvent.KEYCODE_POWER
                || key == KeyEvent.KEYCODE_SLEEP
                || key == KeyEvent.KEYCODE_WAKEUP) {
            // Volume stays usable in the dark; power/sleep belong to the system.
            return super.dispatchKeyEvent(event);
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            wake();
        }
        return true;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            wake();
        }
        return true;
    }

    @Override
    public void onBackPressed() {
        wake();
    }

    private void wake() {
        if (woke) return;
        woke = true;
        restoreBrightness();
        finishAndRemoveTask();
        overridePendingTransition(0, 0);
    }

    private void restoreBrightness() {
        if (brightnessRestored) return;
        brightnessRestored = true;
        DisplayBacklight.restore(this);
    }

    @Override
    protected void onStop() {
        restoreBrightness();
        super.onStop();
        if (!isFinishing()) {
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        restoreBrightness();
        super.onDestroy();
    }
}
