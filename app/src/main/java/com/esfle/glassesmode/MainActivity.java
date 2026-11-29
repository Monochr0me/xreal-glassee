package com.esfle.glassesmode;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Home screen: live status, one big button, and the shortcuts you need. */
public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Ui ui;

    private View serviceDot;
    private TextView serviceValue;
    private View glassesDot;
    private TextView glassesValue;
    private View modeDot;
    private TextView modeValue;
    private TextView primary;
    private Runnable primaryAction = () -> { };

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = new Ui(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(ui.bg);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(root);
        int side = ui.dp(16);
        // Edge-to-edge: keep the content clear of the status bar, camera cut-out and gesture bar.
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            root.setPadding(side + bars.left, ui.dp(16) + bars.top, side + bars.right, ui.dp(32) + bars.bottom);
            return insets;
        });

        // ---- header: icon + name ----
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        header.addView(icon, new LinearLayout.LayoutParams(ui.dp(64), ui.dp(64)));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(ui.dp(14), 0, 0, 0);
        names.addView(ui.text("Xreal Glasses", 28, ui.text, true));
        names.addView(ui.text("Use your phone with your glasses", 14, ui.textDim, false));
        header.addView(names);
        root.addView(header);

        // ---- status ----
        ui.sectionTitle(root, "STATUS");
        LinearLayout status = ui.card(root);
        serviceValue = new TextView(this);
        glassesValue = new TextView(this);
        modeValue = new TextView(this);
        serviceDot = statusRow(status, "Accessibility service", serviceValue);
        ui.divider(status);
        glassesDot = statusRow(status, "Glasses", glassesValue);
        ui.divider(status);
        modeDot = statusRow(status, "Xreal Glasses mode", modeValue);

        primary = ui.button(root, "", true, v -> primaryAction.run());
        ((LinearLayout.LayoutParams) primary.getLayoutParams()).topMargin = ui.dp(16);
        ui.button(root, "Settings", false, v -> startActivity(new Intent(this, SettingsActivity.class)));
        ui.button(root, "Add Quick Settings tile", false, v -> Ui.requestAddTile(this));

        // ---- help ----
        ui.sectionTitle(root, "HOW TO USE");
        LinearLayout how = ui.card(root);
        ui.note(how, "Plug in your glasses, then turn it on with a volume-button gesture, the Quick Settings tile, "
                + "or automatically. The phone's screen goes black and ignores touches while the glasses keep "
                + "working. Pick the trigger and more in Settings.");

        ui.sectionTitle(root, "IF YOU GET STUCK");
        LinearLayout stuck = ui.card(root);
        ui.note(stuck, "•  Press the power button\n"
                + "•  Hold both volume buttons for 1.5 seconds\n"
                + "•  Unplug the glasses\n"
                + "•  Use the same trigger or the tile again");

        setContentView(scroll);
    }

    /** Coloured dot + label on the left, value on the right. Returns the dot. */
    private View statusRow(LinearLayout card, String label, TextView value) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        View dot = new View(this);
        r.addView(dot, new LinearLayout.LayoutParams(ui.dp(10), ui.dp(10)));
        TextView l = ui.text(label, 16, ui.text, false);
        l.setPadding(ui.dp(14), 0, 0, 0);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(l);
        value.setTextSize(15);
        r.addView(value);
        card.addView(r);
        return dot;
    }

    private void setStatus(View dot, TextView value, String text, int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        dot.setBackground(d);
        value.setText(text);
        value.setTextColor(color == ui.textDim ? ui.textDim : ui.text);
    }

    private void refresh() {
        GlassesService s = GlassesService.instance;
        boolean service = s != null;
        boolean connected = service && s.isGlassesConnected();
        boolean on = service && s.isActive();

        setStatus(serviceDot, serviceValue, service ? "On" : "Off", service ? ui.good : ui.warn);
        setStatus(glassesDot, glassesValue, !service ? "Unknown" : connected ? "Connected" : "Not connected",
                connected ? ui.good : ui.textDim);
        setStatus(modeDot, modeValue, on ? "On" : "Off", on ? ui.good : ui.textDim);

        if (!service) {
            ui.setButton(primary, "Turn on in accessibility settings", true, true);
            primaryAction = () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } else if (on) {
            ui.setButton(primary, "Turn off", true, true);
            primaryAction = this::toggle;
        } else if (connected) {
            ui.setButton(primary, "Turn on", true, true);
            primaryAction = this::toggle;
        } else {
            ui.setButton(primary, "Connect your glasses to turn on", true, false);
            primaryAction = () -> { };
        }
    }

    private void toggle() {
        GlassesService s = GlassesService.instance;
        if (s == null) {
            return;
        }
        String problem = s.toggleFromUi();
        if (problem != null) {
            Toast.makeText(this, problem, Toast.LENGTH_SHORT).show();
        }
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        tick.run();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }
}
