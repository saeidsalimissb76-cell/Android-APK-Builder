package ir.peyk.sms;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.Telephony;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends BaseActivity {
    private static final class Thread_ { String address, name, last; long date; }

    private final List<Thread_> all = new ArrayList<>();
    private final List<Thread_> shown = new ArrayList<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private String query = "";
    private TextView banner;
    private EditText numberInput;
    private boolean requestedSmsPermissions;

    private final BaseAdapter adapter = new BaseAdapter() {
        public int getCount() { return shown.size(); }
        public Object getItem(int i) { return shown.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int i, View old, ViewGroup parent) {
            MainActivity c = MainActivity.this;
            Thread_ t = shown.get(i);
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(c, 16), Ui.dp(c, 12), Ui.dp(c, 16), Ui.dp(c, 12));
            TextView avatar = Ui.text(c, t.name.isEmpty() ? "?" : t.name.substring(0, t.name.offsetByCodePoints(0, 1)), 22, 0xFFF0C565);
            avatar.setGravity(Gravity.CENTER);
            avatar.setBackground(Ui.round(c, 0xFF10234A, 25));
            row.addView(avatar, Ui.dp(c, 50), Ui.dp(c, 50));
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(Ui.dp(c, 14), 0, Ui.dp(c, 14), 0);
            col.addView(Ui.text(c, t.name, 20, Ui.ink(c)));
            TextView last = Ui.text(c, t.last, 17, Ui.muted(c));
            last.setSingleLine(true);
            last.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(last);
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(Ui.text(c, DateUtils.getRelativeTimeSpanString(t.date), 14, Ui.muted(c)));
            return row;
        }
    };

    private final ContentObserver observer = new ContentObserver(main) {
        @Override public void onChange(boolean self) { load(); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.bg(this));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 10));
        TextView logo = Ui.text(this, "\uD800\uDFB1\uD800\uDFA1\uD800\uDFA3", 32, Ui.gold(this));
        logo.setTypeface(Ui.font(this, "old_persian"));
        logo.getPaint().setFakeBoldText(true);
        logo.setTextDirection(View.TEXT_DIRECTION_LTR);
        logo.setContentDescription(getString(R.string.app_name));
        LinearLayout logoBox = new LinearLayout(this);
        logoBox.addView(logo);
        head.addView(logoBox, new LinearLayout.LayoutParams(0, -2, 1));
        TextView menu = Ui.button(this, "☰", Ui.card(this), Ui.ink(this), v -> settings());
        menu.setContentDescription(getString(R.string.settings));
        head.addView(menu);
        root.addView(head);

        banner = Ui.button(this, getString(R.string.make_default), 0xFF9E3B22, 0xFFFFFFFF, v -> askDefault());
        root.addView(banner, margins(-1, -2));

        EditText search = Ui.style(new EditText(this), 18, Ui.ink(this));
        search.setHint(R.string.search);
        search.setHintTextColor(Ui.muted(this));
        search.setSingleLine(true);
        search.setBackground(Ui.round(this, Ui.card(this), 24));
        search.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) { query = e.toString().toLowerCase(); filter(); }
        });
        root.addView(search, margins(-1, Ui.dp(this, 48)));

        ListView list = new ListView(this);
        list.setDivider(null);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, i, id) -> open(shown.get(i).address));
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout.LayoutParams fab = margins(-2, Ui.dp(this, 56));
        fab.gravity = Gravity.END;
        root.addView(Ui.button(this, getString(R.string.new_message), Ui.accent(this), Ui.onAccent(this), v -> newMessage()), fab);
        setContentView(root);

        // Let the user activate the default-app role from the visible banner. Do not
        // reopen the role chooser on every launch after it has been dismissed.
        if (isDefault(this) && hasRequiredPermissions())
            requestedSmsPermissions = true;
    }

    private LinearLayout.LayoutParams margins(int w, int h) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        int m = Ui.dp(this, 16);
        p.setMargins(m, m / 2, m, m / 2);
        return p;
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request == 3 && result == RESULT_OK && data != null && numberInput != null) {
            try (Cursor c = getContentResolver().query(data.getData(), new String[]{Phone.NUMBER}, null, null, null)) {
                if (c != null && c.moveToFirst()) numberInput.setText(c.getString(0));
            }
        }
    }

    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) { load(); }

    private boolean hasRequiredPermissions() {
        String[] required = {Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS,
                Manifest.permission.READ_SMS, Manifest.permission.READ_CONTACTS};
        for (String permission : required) if (checkSelfPermission(permission) != 0) return false;
        return android.os.Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == 0;
    }

    @Override protected void onResume() {
        super.onResume();
        boolean defaultNow = isDefault(this);
        banner.setVisibility(defaultNow ? View.GONE : View.VISIBLE);
        if (defaultNow && !requestedSmsPermissions) {
            requestedSmsPermissions = true;
            List<String> permissions = new ArrayList<>();
            for (String permission : new String[]{Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS,
                    Manifest.permission.READ_SMS, Manifest.permission.READ_CONTACTS}) {
                if (checkSelfPermission(permission) != 0) permissions.add(permission);
            }
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != 0)
                permissions.add(Manifest.permission.POST_NOTIFICATIONS);
            if (!permissions.isEmpty()) requestPermissions(permissions.toArray(new String[0]), 2);
        }
        getContentResolver().registerContentObserver(Uri.parse("content://mms-sms/"), true, observer);
        load();
    }

    @Override protected void onPause() {
        super.onPause();
        getContentResolver().unregisterContentObserver(observer);
    }

    private void load() {
        if (checkSelfPermission(Manifest.permission.READ_SMS) != 0) return;
        new Thread(() -> {
            Map<Long, Thread_> found = new LinkedHashMap<>();
            String[] cols = {Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE};
            try (Cursor c = getContentResolver().query(Telephony.Sms.CONTENT_URI, cols, null, null, "date DESC")) {
                while (c != null && c.moveToNext()) {
                    if (c.getString(1) == null || found.containsKey(c.getLong(0))) continue;
                    Thread_ t = new Thread_();
                    t.address = c.getString(1);
                    t.name = Sms.name(this, t.address);
                    t.last = c.getString(2);
                    t.date = c.getLong(3);
                    found.put(c.getLong(0), t);
                }
            }
            main.post(() -> {
                all.clear();
                all.addAll(found.values());
                filter();
            });
        }).start();
    }

    private void filter() {
        shown.clear();
        for (Thread_ t : all) {
            if ((t.name + " " + t.address + " " + t.last).toLowerCase().contains(query)) shown.add(t);
        }
        adapter.notifyDataSetChanged();
    }

    private void open(String address) {
        startActivity(new Intent(this, ChatActivity.class).putExtra("address", address));
    }

    private void newMessage() {
        numberInput = new EditText(this);
        numberInput.setHint(R.string.number);
        numberInput.setTextColor(Ui.ink(this));
        numberInput.setHintTextColor(Ui.muted(this));
        numberInput.setSingleLine(true);
        numberInput.setInputType(InputType.TYPE_CLASS_PHONE);
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(R.string.new_message)
                .setView(numberInput)
                .setPositiveButton(R.string.ok, (x, w) -> {
                    String n = numberInput.getText().toString().trim();
                    if (!n.isEmpty()) open(n);
                })
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.contacts, null)
                .create();
        d.show();
        styleDialog(d);
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(
                v -> startActivityForResult(new Intent(Intent.ACTION_PICK, Phone.CONTENT_URI), 3));
    }

    private void settings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }
}
