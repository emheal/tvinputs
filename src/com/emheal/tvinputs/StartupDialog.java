package com.emheal.tvinputs;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Small radio-style menu opened from the START WITH half of the bottom bar.
 * Exactly one entry can be checked; NONE is the default (normal start).
 */
public final class StartupDialog extends Dialog {

    public interface Listener {
        void onStartupChosen(String value);
    }

    private static final String[] VALUES = {
            Prefs.NONE, Prefs.HDMI1, Prefs.HDMI2, Prefs.HDMI3
    };
    private static final String[] LABELS = {
            "None (normal start)", "XBOX", "Apple TV", "Nintendo Switch 2"
    };

    private final Listener listener;
    private View selectedRow;

    public StartupDialog(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setCanceledOnTouchOutside(true);
        setContentView(build());
        configureWindow();
    }

    private View build() {
        Context c = getContext();
        String current = Prefs.getStartup(c);

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.dialog_bg);
        card.setPadding(dp(28), dp(26), dp(28), dp(22));

        TextView title = new TextView(c);
        title.setText("START WITH");
        title.setTextSize(13);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.18f);
        title.setTextColor(0x99FFFFFF);
        card.addView(title);

        TextView hint = new TextView(c);
        hint.setText("Input to open when the TV wakes up");
        hint.setTextSize(11);
        hint.setTextColor(0x66FFFFFF);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(4);
        hlp.bottomMargin = dp(10);
        card.addView(hint, hlp);

        for (int i = 0; i < VALUES.length; i++) {
            boolean checked = VALUES[i].equals(current);
            View row = row(VALUES[i], LABELS[i], checked);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
            rlp.topMargin = dp(6);
            card.addView(row, rlp);
            if (checked) {
                selectedRow = row;
            }
        }
        return card;
    }

    private View row(final String value, String label, boolean checked) {
        final Context c = getContext();

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFocusable(true);
        row.setClickable(true);
        row.setBackgroundResource(R.drawable.row_selector);
        row.setPadding(dp(16), 0, dp(16), 0);

        FrameLayout box = new FrameLayout(c);
        box.setBackgroundResource(checked
                ? R.drawable.checkbox_on : R.drawable.checkbox_off);
        row.addView(box, new LinearLayout.LayoutParams(dp(24), dp(24)));

        ImageView check = new ImageView(c);
        check.setImageResource(R.drawable.ic_check);
        check.setVisibility(checked ? View.VISIBLE : View.INVISIBLE);
        box.addView(check, new FrameLayout.LayoutParams(
                dp(16), dp(16), Gravity.CENTER));

        TextView text = new TextView(c);
        text.setText(label);
        text.setTextSize(16);
        text.setTypeface(Typeface.DEFAULT, Typeface.NORMAL);
        text.setTextColor(checked ? 0xFFFF7DBB : 0xE6FFFFFF);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(18);
        row.addView(text, tlp);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choose(value);
            }
        });
        return row;
    }

    private void choose(String value) {
        Prefs.setStartup(getContext(), value);
        if (listener != null) {
            listener.onStartupChosen(value);
        }
        dismiss();
    }

    private void configureWindow() {
        Window w = getWindow();
        if (w == null) {
            return;
        }
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(0.62f);
        w.setLayout(dp(520), ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (selectedRow != null) {
            selectedRow.post(new Runnable() {
                @Override
                public void run() {
                    selectedRow.requestFocus();
                }
            });
        }
    }

    private int dp(float v) {
        return Math.round(v * getContext().getResources()
                .getDisplayMetrics().density);
    }
}
