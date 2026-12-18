package ir.peyk.sms;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;
import java.util.Locale;

/** Language, theme, fonts and small view helpers. */
final class Ui {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("ui", Context.MODE_PRIVATE); }
    static boolean dark(Context c) {
        String mode = prefs(c).getString("theme_mode", null);
        if ("dark".equals(mode)) return true;
        if ("light".equals(mode)) return false;
        if (mode == null && prefs(c).getBoolean("dark", false)) return true;
        int mask = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mask == Configuration.UI_MODE_NIGHT_YES;
    }
    static String lang(Context c) { return prefs(c).getString("lang", "fa"); }

    static Context wrap(Context base) {
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.setLocale(new Locale(lang(base)));
        return base.createConfigurationContext(cfg);
    }

    static int bg(Context c) { return dark(c) ? 0xFF0C1226 : 0xFFFBF6EA; }
    static int card(Context c) { return dark(c) ? 0xFF1A2547 : 0xFFFFFFFF; }
    static int ink(Context c) { return dark(c) ? 0xFFF3E7CC : 0xFF16203A; }
    static int muted(Context c) { return dark(c) ? 0xFFB9C2DA : 0xFF555C70; }
    static int accent(Context c) { return dark(c) ? 0xFFE0B24A : 0xFF10234A; }
    static int onAccent(Context c) { return dark(c) ? 0xFF0C1226 : 0xFFF0C565; }
    static int gold(Context c) { return dark(c) ? 0xFFE0B24A : 0xFF8A6516; }

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    /** Loads res/font/NAME.ttf if it was added; otherwise the system font. */
    static Typeface font(Context c, String name) {
        int id = c.getResources().getIdentifier(name, "font", c.getPackageName());
        return id == 0 ? Typeface.DEFAULT : c.getResources().getFont(id);
    }

    static GradientDrawable round(Context c, int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    static <T extends TextView> T style(T v, float sp, int color) {
        v.setTypeface(font(v.getContext(), "markazi"));
        v.setTextSize(sp * prefs(v.getContext()).getFloat("font_scale", 1.0f));
        v.setTextColor(color);
        return v;
    }

    static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView v = style(new TextView(c), sp, color);
        v.setText(s);
        return v;
    }

    static TextView button(Context c, CharSequence s, int bg, int fg, View.OnClickListener l) {
        TextView v = text(c, s, 18, fg);
        v.setGravity(android.view.Gravity.CENTER);
        v.setMinHeight(dp(c, 48));
        v.setMinWidth(dp(c, 48));
        v.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        v.setBackground(round(c, bg, 24));
        v.setOnClickListener(l);
        return v;
    }
}
