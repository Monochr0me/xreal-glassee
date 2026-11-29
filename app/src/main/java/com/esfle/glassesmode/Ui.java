package com.esfle.glassesmode;

import android.app.Activity;
import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/**
 * Small toolkit for the app's two screens: rounded cards, rows, segmented control, slider, buttons.
 * Colours come from the phone's own palette (Material You), in light or dark.
 */
final class Ui {
    final Context ctx;
    final boolean dark;
    final int bg;
    final int card;
    final int text;
    final int textDim;
    final int accent;
    final int accentContainer;
    final int onAccentContainer;
    final int onAccent;
    final int divider;
    final int good;
    final int warn;

    Ui(Context c) {
        ctx = c;
        dark = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        if (dark) {
            bg = c.getColor(android.R.color.system_neutral1_900);
            card = c.getColor(android.R.color.system_neutral1_800);
            text = c.getColor(android.R.color.system_neutral1_100);
            textDim = c.getColor(android.R.color.system_neutral2_300);
            accent = c.getColor(android.R.color.system_accent1_200);
            accentContainer = c.getColor(android.R.color.system_accent1_700);
            onAccentContainer = c.getColor(android.R.color.system_accent1_100);
            onAccent = c.getColor(android.R.color.system_accent1_800);
            good = 0xFF5BD08A;
            warn = 0xFFFFB454;
        } else {
            bg = c.getColor(android.R.color.system_neutral1_50);
            card = c.getColor(android.R.color.system_neutral1_0);
            text = c.getColor(android.R.color.system_neutral1_900);
            textDim = c.getColor(android.R.color.system_neutral2_700);
            accent = c.getColor(android.R.color.system_accent1_600);
            accentContainer = c.getColor(android.R.color.system_accent1_100);
            onAccentContainer = c.getColor(android.R.color.system_accent1_900);
            onAccent = c.getColor(android.R.color.system_neutral1_0);
            good = 0xFF1E8E4E;
            warn = 0xFFC77700;
        }
        divider = withAlpha(text, 0x1F);
    }

    int dp(int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    GradientDrawable round(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private RippleDrawable ripple(android.graphics.drawable.Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(accent, 0x33)), content,
                new ColorDrawable(Color.BLACK));
    }

    // ---- text ----

    TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    /** Small coloured heading above a card. */
    TextView sectionTitle(LinearLayout parent, String s) {
        TextView t = text(s, 13, accent, true);
        t.setPadding(dp(12), dp(22), dp(12), dp(8));
        parent.addView(t);
        return t;
    }

    /** Rounded card added to the parent; rows go inside it. */
    LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(ctx);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(card, 22));
        parent.addView(c, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }

    void divider(LinearLayout card) {
        View v = new View(ctx);
        v.setBackgroundColor(divider);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.leftMargin = dp(16);
        lp.rightMargin = dp(16);
        card.addView(v, lp);
    }

    /** Grey explanatory text inside a card. */
    TextView note(LinearLayout card, String s) {
        TextView t = text(s, 13, textDim, false);
        t.setPadding(dp(16), dp(10), dp(16), dp(14));
        t.setLineSpacing(0, 1.1f);
        card.addView(t);
        return t;
    }

    // ---- rows ----

    private LinearLayout baseRow() {
        LinearLayout r = new LinearLayout(ctx);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(14), dp(16), dp(14));
        r.setBackground(ripple(null));
        r.setMinimumHeight(dp(64));
        return r;
    }

    private LinearLayout texts(String title, String subtitle) {
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(title, 16, text, false));
        if (subtitle != null) {
            TextView sub = text(subtitle, 13, textDim, false);
            sub.setPadding(0, dp(2), 0, 0);
            col.addView(sub);
        }
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return col;
    }

    /** Title + subtitle on the left, switch on the right. The whole row is tappable. */
    LinearLayout switchRow(LinearLayout card, String title, String subtitle, boolean checked,
            CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = baseRow();
        row.addView(texts(title, subtitle));
        Switch sw = new Switch(ctx);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(listener);
        row.addView(sw);
        row.setOnClickListener(v -> {
            if (sw.isEnabled()) {
                sw.toggle();
            }
        });
        card.addView(row);
        return row;
    }

    /** Radio-style row. The RadioButton is returned through the row's tag. */
    LinearLayout optionRow(LinearLayout card, String title, String subtitle, boolean selected) {
        LinearLayout row = baseRow();
        row.addView(texts(title, subtitle));
        RadioButton rb = new RadioButton(ctx);
        rb.setChecked(selected);
        rb.setClickable(false);
        rb.setFocusable(false);
        row.addView(rb);
        row.setTag(rb);
        card.addView(row);
        return row;
    }

    /** Tappable row that does something (not a setting). */
    LinearLayout actionRow(LinearLayout card, String title, String subtitle, Runnable action) {
        LinearLayout row = baseRow();
        row.addView(texts(title, subtitle));
        row.addView(text("›", 24, textDim, false));
        LinearLayout col = (LinearLayout) row.getChildAt(0);
        row.setTag(col.getChildCount() > 1 ? col.getChildAt(1) : null); // the subtitle TextView, if any
        row.setOnClickListener(v -> action.run());
        card.addView(row);
        return row;
    }

    /** Row with a label, the current value on the right, and a slider underneath. */
    LinearLayout sliderRow(LinearLayout card, String title, int min, int max, int current,
            IntFunction<String> format, IntConsumer onCommit) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(10));
        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView label = text(title, 16, text, false);
        label.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView value = text(format.apply(current), 15, accent, true);
        top.addView(label);
        top.addView(value);
        row.addView(top);
        SeekBar bar = new SeekBar(ctx);
        bar.setMax(max - min);
        bar.setProgress(Math.max(min, Math.min(max, current)) - min);
        ColorStateList tint = ColorStateList.valueOf(accent);
        bar.setProgressTintList(tint);
        bar.setThumbTintList(tint);
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(withAlpha(text, 0x33)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                value.setText(format.apply(progress + min));
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                onCommit.accept(s.getProgress() + min);
            }
        });
        row.addView(bar);
        card.addView(row);
        return row;
    }

    /** Row of equal-width choices; the selected one is filled. Returns the container. */
    LinearLayout segmented(LinearLayout card, String[] labels, int selected, IntConsumer onSelect) {
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        wrap.setPadding(dp(12), dp(12), dp(12), dp(12));
        TextView[] items = new TextView[labels.length];
        Runnable paint = () -> {
            for (int i = 0; i < items.length; i++) {
                boolean on = items[i].getTag() != null && (Boolean) items[i].getTag();
                items[i].setBackground(round(on ? accentContainer : withAlpha(text, 0x12), 14));
                items[i].setTextColor(on ? onAccentContainer : text);
                items[i].setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            }
        };
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView t = text(labels[i], 14, text, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(6), dp(12), dp(6), dp(12));
            t.setTag(i == selected);
            t.setOnClickListener(v -> {
                for (int j = 0; j < items.length; j++) {
                    items[j].setTag(j == index);
                }
                paint.run();
                onSelect.accept(index);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.leftMargin = dp(i == 0 ? 0 : 4);
            lp.rightMargin = dp(i == labels.length - 1 ? 0 : 4);
            wrap.addView(t, lp);
            items[i] = t;
        }
        paint.run();
        card.addView(wrap);
        return wrap;
    }

    /** Full-width pill button. Primary = filled with the accent colour, otherwise tonal. */
    TextView button(LinearLayout parent, String label, boolean primary, View.OnClickListener l) {
        TextView b = text(label, 16, primary ? onAccent : onAccentContainer, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(20), dp(16), dp(20), dp(16));
        b.setBackground(ripple(round(primary ? accent : accentContainer, 28)));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        parent.addView(b, lp);
        return b;
    }

    void setButton(TextView b, String label, boolean primary, boolean enabled) {
        b.setText(label);
        b.setTextColor(primary ? onAccent : onAccentContainer);
        b.setBackground(ripple(round(primary ? accent : accentContainer, 28)));
        b.setEnabled(enabled);
        b.setAlpha(enabled ? 1f : 0.45f);
    }

    /** Greys out a row (and everything inside it) when it doesn't apply. */
    static void setEnabledDeep(View v, boolean enabled) {
        v.setEnabled(enabled);
        v.setAlpha(enabled ? 1f : 0.4f);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                setEnabledDeepChildren(g.getChildAt(i), enabled);
            }
        }
    }

    private static void setEnabledDeepChildren(View v, boolean enabled) {
        v.setEnabled(enabled);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                setEnabledDeepChildren(g.getChildAt(i), enabled);
            }
        }
    }

    /** Shows Android's own "add tile?" prompt, so there is no need to dig through the edit menu. */
    static void requestAddTile(Activity a) {
        try {
            StatusBarManager sbm = a.getSystemService(StatusBarManager.class);
            sbm.requestAddTileService(new ComponentName(a, GlassesTileService.class),
                    a.getString(R.string.tile_label), Icon.createWithResource(a, R.drawable.ic_tile),
                    a.getMainExecutor(), result -> {
                        if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                            Toast.makeText(a, "The tile is already added", Toast.LENGTH_SHORT).show();
                        } else if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                            Toast.makeText(a, "Tile added", Toast.LENGTH_SHORT).show();
                        }
                    });
        } catch (Throwable t) {
            Toast.makeText(a, "Add it from the Quick Settings edit screen (pencil icon)", Toast.LENGTH_LONG).show();
        }
    }
}
