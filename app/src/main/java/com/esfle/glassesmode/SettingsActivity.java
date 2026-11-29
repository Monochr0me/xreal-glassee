package com.esfle.glassesmode;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Insets;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** All settings on one scrolling page. Every change is saved at once and applies live. */
public class SettingsActivity extends Activity {
    private static final int[] TRIGGER_VALUES = {
            VolumeKeyLogic.MODE_DOUBLE_ANY, VolumeKeyLogic.MODE_DOUBLE_UP, VolumeKeyLogic.MODE_DOUBLE_DOWN,
            VolumeKeyLogic.MODE_CHORD, VolumeKeyLogic.MODE_OFF};
    private static final String[] TRIGGER_TITLES = {
            "Double-tap either volume button",
            "Double-tap volume up",
            "Double-tap volume down",
            "Hold both volume buttons",
            "Not with the volume buttons"};
    private static final String[] TRIGGER_HINTS = {
            "Volume changes wait a moment for a second tap",
            "Volume down stays instant",
            "Volume up stays instant",
            "Single presses stay quick",
            "Use the Quick Settings tile or automatic mode"};

    private SharedPreferences prefs;
    private Ui ui;
    private final List<RadioButton> triggerRadios = new ArrayList<>();
    private View doubleTapRow;
    private final List<View> touchOnlyRows = new ArrayList<>();
    private TextView setupSubtitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("Xreal Glasses settings");
        ui = new Ui(this);
        prefs = Prefs.get(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(ui.bg);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(root);
        int side = ui.dp(16);
        // Edge-to-edge: keep the first and last rows clear of the status bar, camera cut-out and gesture bar.
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            root.setPadding(side + bars.left, ui.dp(8) + bars.top, side + bars.right, ui.dp(32) + bars.bottom);
            return insets;
        });

        // ---- header ----
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = ui.text("←", 26, ui.text, false);
        back.setPadding(ui.dp(12), ui.dp(10), ui.dp(16), ui.dp(10));
        back.setContentDescription("Back");
        back.setOnClickListener(v -> finish());
        header.addView(back);
        header.addView(ui.text("Settings", 28, ui.text, true));
        root.addView(header);

        // ---- trigger ----
        ui.sectionTitle(root, "TURN ON AND OFF");
        LinearLayout trigger = ui.card(root);
        int current = Prefs.trigger(prefs);
        for (int i = 0; i < TRIGGER_VALUES.length; i++) {
            final int index = i;
            if (i > 0) {
                ui.divider(trigger);
            }
            LinearLayout row = ui.optionRow(trigger, TRIGGER_TITLES[i], TRIGGER_HINTS[i], TRIGGER_VALUES[i] == current);
            triggerRadios.add((RadioButton) row.getTag());
            row.setOnClickListener(v -> {
                for (int j = 0; j < triggerRadios.size(); j++) {
                    triggerRadios.get(j).setChecked(j == index);
                }
                prefs.edit().putInt(Prefs.TRIGGER, TRIGGER_VALUES[index]).apply();
                refreshEnabled();
            });
        }
        ui.divider(trigger);
        doubleTapRow = ui.sliderRow(trigger, "Double-tap speed", Prefs.DOUBLE_TAP_MIN, Prefs.DOUBLE_TAP_MAX,
                (int) Prefs.doubleTapMs(prefs), v -> v + " ms",
                v -> prefs.edit().putInt(Prefs.DOUBLE_TAP_MS, v).apply());
        ui.divider(trigger);
        ui.actionRow(trigger, "Add Quick Settings tile", "Turn it on from the notification shade",
                () -> Ui.requestAddTile(this));
        ui.note(trigger, "Holding both volume buttons for 1.5 seconds always turns it off, whatever you pick here.");

        // ---- automatic ----
        ui.sectionTitle(root, "AUTOMATIC");
        LinearLayout auto = ui.card(root);
        ui.switchRow(auto, "Turn on when glasses connect", "Starts as soon as the glasses are plugged in",
                Prefs.autoEnable(prefs), (b, on) -> prefs.edit().putBoolean(Prefs.AUTO_ENABLE, on).apply());
        ui.divider(auto);
        ui.switchRow(auto, "Power button turns it off", "So you can never get stuck on a black screen",
                Prefs.powerExit(prefs), (b, on) -> prefs.edit().putBoolean(Prefs.POWER_EXIT, on).apply());

        // ---- screen ----
        ui.sectionTitle(root, "SCREEN");
        LinearLayout screen = ui.card(root);
        TextView orientationLabel = ui.text("Orientation", 16, ui.text, false);
        orientationLabel.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), 0);
        screen.addView(orientationLabel);
        ui.segmented(screen, new String[] {"Landscape", "Portrait", "Auto"}, Prefs.orientation(prefs),
                i -> prefs.edit().putInt(Prefs.ORIENTATION, i).apply());
        ui.divider(screen);
        ui.switchRow(screen, "Vibrate when turning on or off", null,
                Prefs.vibrate(prefs), (b, on) -> prefs.edit().putBoolean(Prefs.VIBRATE, on).apply());

        // ---- touch ----
        ui.sectionTitle(root, "TOUCH");
        LinearLayout touch = ui.card(root);
        ui.switchRow(touch, "Use the phone's screen as a touchscreen", "Works as normal while the screen is black",
                Prefs.touchMode(prefs), (b, on) -> {
                    prefs.edit().putBoolean(Prefs.TOUCH_MODE, on).apply();
                    refreshEnabled();
                });
        ui.divider(touch);
        touchOnlyRows.add(ui.switchRow(touch, "Show touches on the glasses", "A circle appears under each finger",
                Prefs.touchIndicator(prefs), (b, on) -> prefs.edit().putBoolean(Prefs.TOUCH_INDICATOR, on).apply()));
        ui.divider(touch);
        LinearLayout setup = ui.actionRow(touch, "Touch circles setup", "", this::showSetupDialog);
        setupSubtitle = (TextView) setup.getTag();
        ui.note(touch, "While touch mode is on, everything you touch on the phone is pressed on the glasses, "
                + "so keep the phone out of your pocket. Edge swipes, the notification shade and the "
                + "gesture bar work like normal.");

        // ---- footer ----
        TextView reset = ui.button(root, "Reset to defaults", false, v -> {
            prefs.edit().clear().apply();
            recreate();
        });
        ((LinearLayout.LayoutParams) reset.getLayoutParams()).topMargin = ui.dp(28);
        TextView version = ui.text("Xreal Glasses " + BuildConfig.VERSION_NAME, 12, ui.textDim, false);
        version.setGravity(Gravity.CENTER);
        version.setPadding(0, ui.dp(16), 0, 0);
        root.addView(version, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(scroll);
        refreshEnabled();
    }

    /** Greys out rows that don't apply to the current choices. */
    private void refreshEnabled() {
        int mode = Prefs.trigger(prefs);
        boolean doubleTap = mode == VolumeKeyLogic.MODE_DOUBLE_ANY || mode == VolumeKeyLogic.MODE_DOUBLE_UP
                || mode == VolumeKeyLogic.MODE_DOUBLE_DOWN;
        Ui.setEnabledDeep(doubleTapRow, doubleTap);
        boolean touch = Prefs.touchMode(prefs);
        for (View v : touchOnlyRows) {
            Ui.setEnabledDeep(v, touch);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (TouchIndicator.isAvailable(this)) {
            setupSubtitle.setText("Ready \u2713  The app switches \"Show taps\" on and off for you");
        } else if (TouchIndicator.isShowTapsOn(this)) {
            setupSubtitle.setText("Ready \u2713  \"Show taps\" is on in Developer options");
        } else {
            setupSubtitle.setText("Not set up yet. Tap to see how");
        }
    }

    private void showSetupDialog() {
        if (TouchIndicator.isAvailable(this)) {
            Toast.makeText(this, "Already set up", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("One-time setup")
                .setMessage("The circles under your fingers are Android's own \"Show taps\" feature.\n\n"
                        + "Option 1 (easiest): turn on \"Show taps\" yourself in Developer options. The circles then "
                        + "show whenever you touch the screen, also outside glasses mode.\n\n"
                        + "Option 2: let this app switch it on only while glasses mode is on. That needs a "
                        + "one-time command from a computer with USB debugging on:\n\n"
                        + TouchIndicator.GRANT_COMMAND
                        + "\n\nOn ColorOS you may first have to turn on \"Disable permission monitoring\" in "
                        + "Developer options, or the command is refused.\n\n"
                        + "Without either, touch mode still works, just without circles.")
                .setPositiveButton("Open Developer options", (d, w) -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
                    } catch (RuntimeException e) {
                        Toast.makeText(this, "Turn on Developer options first (tap Build number 7 times)",
                                Toast.LENGTH_LONG).show();
                    }
                })
                .setNeutralButton("Copy command", (d, w) -> {
                    getSystemService(ClipboardManager.class).setPrimaryClip(
                            ClipData.newPlainText("adb command", TouchIndicator.GRANT_COMMAND));
                    Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
    }
}
