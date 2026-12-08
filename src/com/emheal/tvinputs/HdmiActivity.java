package com.emheal.tvinputs;

import android.app.Activity;
import android.media.tv.TvContract;
import android.media.tv.TvView;
import android.os.Bundle;
import android.view.ViewGroup;
import android.view.WindowManager;

/** Hosts one HDMI passthrough input full screen. */
public abstract class HdmiActivity extends Activity {

    /** Input id currently on screen, or null. Same process as StartupService. */
    public static volatile String CURRENT;

    /** Last input shown, kept so the picker's BACK can return to it. */
    public static volatile String LAST;

    private String inputId;
    private TvView tv;

    protected abstract String inputId();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        inputId = inputId();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        tv = new TvView(this);
        tv.setCallback(new TvView.TvInputCallback() {
            @Override
            public void onConnectionFailed(String id) {
                finish();
            }
        });
        setContentView(tv, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    protected void onStart() {
        super.onStart();
        LAST = inputId;
        CURRENT = inputId;
        // Tune on every start so a screen that was stopped (sleep, Home) gets a
        // fresh session instead of relying on a stale one.
        tv.tune(inputId, TvContract.buildChannelUriForPassthroughInput(inputId));
    }

    @Override
    public void onBackPressed() {
        // The user deliberately left the input: do not offer it again when the
        // picker is dismissed with BACK later.
        LAST = null;
        super.onBackPressed();
    }

    @Override
    public void onUserLeaveHint() {
        // Home or another app took over; forget the input as well.
        LAST = null;
        super.onUserLeaveHint();
    }

    @Override
    protected void onStop() {
        // Drop the session as soon as the input leaves the screen. This keeps at
        // most one live session per input; MediaTek otherwise hands the stream to
        // an old session and the next tune shows nothing.
        if (tv != null) {
            tv.reset();
        }
        if (inputId.equals(CURRENT)) {
            CURRENT = null;
        }
        super.onStop();
        // Do not keep a hidden passthrough on the task stack: the app is a picker,
        // so leaving an input should return the task to the picker. This is what
        // makes the launcher (and the remote's red button) reopen the picker.
        if (!isFinishing() && !isChangingConfigurations()) {
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        if (tv != null) {
            tv.reset();
            tv = null;
        }
        super.onDestroy();
    }
}
