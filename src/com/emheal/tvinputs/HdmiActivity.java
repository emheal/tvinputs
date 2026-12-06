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

    private String inputId;

    protected abstract String inputId();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        inputId = inputId();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        TvView tv = new TvView(this);
        tv.setCallback(new TvView.TvInputCallback() {
            @Override
            public void onConnectionFailed(String id) {
                finish();
            }
        });
        setContentView(tv, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        tv.tune(inputId, TvContract.buildChannelUriForPassthroughInput(inputId));
    }

    @Override
    protected void onStart() {
        super.onStart();
        CURRENT = inputId;
    }

    @Override
    protected void onStop() {
        if (inputId.equals(CURRENT)) {
            CURRENT = null;
        }
        super.onStop();
    }
}
