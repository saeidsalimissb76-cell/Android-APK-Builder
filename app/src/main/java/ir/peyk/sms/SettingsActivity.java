package ir.peyk.sms;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Preferences screen styled with the same palette and helpers as the rest of Peyk. */
public class SettingsActivity extends BaseActivity {
    private SharedPreferences prefs;
    private LinearLayout items;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = Ui.prefs(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.bg(this));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        TextView back = Ui.button(this, "fa".equals(Ui.lang(this)) ? "→" : "←", Ui.bg(this), Ui.ink(this), v -> finish());
        header.addView(back);
        TextView title = Ui.text(this, getString(R.string.settings), 25, Ui.ink(this));
        title.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, -2, 1);
        titleParams.setMarginStart(Ui.dp(this, 10));
        header.addView(title, titleParams);
        TextView gear = Ui.text(this, "⚙", 24, Ui.gold(this));
        gear.setGravity(Gravity.CENTER);
        header.addView(gear, Ui.dp(this, 44), Ui.dp(this, 44));
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        items = new LinearLayout(this);
        items.setOrientation(LinearLayout.VERTICAL);
        items.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 24));
        scroll.addView(items);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        section(R.string.section_appearance);
        addChoice(R.string.language, R.string.language_summary, () -> chooseLanguage());
        addToggle("dark", R.string.theme, R.string.theme_summary, false, true);
        addChoice(R.string.font_size, R.string.font_size_summary, () -> chooseFontSize());

        section(R.string.section_notifications);
        addToggle("notifications", R.string.notifications, R.string.notifications_summary, true, false);
        addToggle("notification_preview", R.string.message_preview, R.string.message_preview_summary, true, false);
        addToggle("vibration", R.string.vibration, R.string.vibration_summary, true, false);

        section(R.string.section_messaging);
        addToggle("delivery_reports", R.string.delivery_reports, R.string.delivery_reports_summary, false, false);
        addToggle("send_on_enter", R.string.send_on_enter, R.string.send_on_enter_summary, false, false);
        TextView note = Ui.text(this, getString(R.string.sms_settings_note), 14, Ui.muted(this));
        note.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        note.setBackground(Ui.round(this, Ui.card(this), 16));
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(-1, -2);
        noteParams.topMargin = Ui.dp(this, 10);
        items.addView(note, noteParams);

        setContentView(root);
    }

    private void section(int label) {
        TextView title = Ui.text(this, getString(label), 15, Ui.gold(this));
        title.getPaint().setFakeBoldText(true);
        title.setPadding(Ui.dp(this, 4), Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 8));
        items.addView(title);
    }

    private LinearLayout cardRow() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        row.setBackground(Ui.round(this, Ui.card(this), 16));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = Ui.dp(this, 8);
        items.addView(row, params);
        return row;
    }

    private LinearLayout description(LinearLayout row, int titleRes, int summaryRes) {
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(Ui.text(this, getString(titleRes), 17, Ui.ink(this)));
        TextView summary = Ui.text(this, getString(summaryRes), 13, Ui.muted(this));
        summary.setPadding(0, Ui.dp(this, 3), 0, 0);
        text.addView(summary);
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        return text;
    }

    private void addToggle(String key, int titleRes, int summaryRes, boolean defaultValue, boolean reload) {
        LinearLayout row = cardRow();
        description(row, titleRes, summaryRes);
        Switch toggle = new Switch(this);
        toggle.setChecked(prefs.getBoolean(key, defaultValue));
        toggle.setOnCheckedChangeListener((CompoundButton button, boolean checked) -> {
            prefs.edit().putBoolean(key, checked).apply();
            if ("dark".equals(key)) recreate();
        });
        row.addView(toggle);
    }

    private void addChoice(int titleRes, int summaryRes, Runnable action) {
        LinearLayout row = cardRow();
        description(row, titleRes, summaryRes);
        TextView arrow = Ui.text(this, "‹", 28, Ui.muted(this));
        arrow.setGravity(Gravity.CENTER);
        row.addView(arrow, Ui.dp(this, 32), Ui.dp(this, 42));
        row.setOnClickListener(v -> action.run());
    }

    private void chooseLanguage() {
        String[] options = {getString(R.string.persian), getString(R.string.english)};
        int selected = "en".equals(Ui.lang(this)) ? 1 : 0;
        new AlertDialog.Builder(this).setTitle(R.string.language).setSingleChoiceItems(options, selected, (dialog, which) -> {
            prefs.edit().putString("lang", which == 0 ? "fa" : "en").apply();
            dialog.dismiss();
            recreate();
        }).setNegativeButton(R.string.cancel, null).show();
    }

    private void chooseFontSize() {
        String[] options = {getString(R.string.small), getString(R.string.medium), getString(R.string.large)};
        float current = prefs.getFloat("font_scale", 1.0f);
        int selected = current < 0.96f ? 0 : current > 1.04f ? 2 : 1;
        new AlertDialog.Builder(this).setTitle(R.string.font_size).setSingleChoiceItems(options, selected, (dialog, which) -> {
            float scale = which == 0 ? 0.9f : which == 2 ? 1.15f : 1.0f;
            prefs.edit().putFloat("font_scale", scale).apply();
            dialog.dismiss();
            recreate();
        }).setNegativeButton(R.string.cancel, null).show();
    }
}
