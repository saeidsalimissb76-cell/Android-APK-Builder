package ir.peyk.sms;

import android.Manifest;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Intent;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Telephony;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.io.IOException;
import java.io.InputStream;
import com.klinker.android.send_message.Message;
import com.klinker.android.send_message.Settings;
import com.klinker.android.send_message.Transaction;

public class ChatActivity extends BaseActivity {
    private static final int MAX_SHOWN = 300;
    private static final Pattern PERSIAN = Pattern.compile("[\\u0600-\\u06FF]");

    private String address;
    private long threadId = -1;
    private LinearLayout messages;
    private ScrollView scroll;
    private EditText input;
    private TextToSpeech tts;
    private boolean ttsReady;
    private String pendingSpeech;

    private final ContentObserver observer = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override public void onChange(boolean self) { render(); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        address = readAddress(getIntent());
        if (address == null || address.isEmpty()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.bg(this));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        boolean rtl = "fa".equals(Ui.lang(this));
        head.addView(Ui.button(this, rtl ? "→" : "←", Ui.bg(this), Ui.ink(this), v -> finish()));
        head.addView(Ui.text(this, Sms.name(this, address), 24, Ui.ink(this)));
        root.addView(head);
        View line = new View(this);
        line.setBackgroundColor(0xFFD9A93A);
        root.addView(line, -1, Ui.dp(this, 2));

        messages = new LinearLayout(this);
        messages.setOrientation(LinearLayout.VERTICAL);
        messages.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        scroll = new ScrollView(this);
        scroll.addView(messages);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.BOTTOM);
        bar.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 10));
        TextView clock = Ui.button(this, "◷", Ui.card(this), Ui.ink(this), v -> scheduleDialog());
        clock.setContentDescription(getString(R.string.schedule));
        bar.addView(clock);
        TextView attach = Ui.button(this, "▧", Ui.card(this), Ui.ink(this), v -> pickImageForMms());
        attach.setContentDescription(getString(R.string.attach_image));
        bar.addView(attach);
        input = Ui.style(new EditText(this), 19, Ui.ink(this));
        input.setHint(R.string.write);
        input.setHintTextColor(Ui.muted(this));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMaxLines(5);
        if (Ui.prefs(this).getBoolean("send_on_enter", false)) {
            input.setImeOptions(EditorInfo.IME_ACTION_SEND);
            input.setOnEditorActionListener((view, actionId, event) -> {
                boolean softSend = actionId == EditorInfo.IME_ACTION_SEND;
                boolean hardwareSend = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN
                        && (event.getMetaState() & KeyEvent.META_SHIFT_ON) == 0;
                if (softSend || hardwareSend) {
                    send();
                    return true;
                }
                return false;
            });
        }
        input.setMinHeight(Ui.dp(this, 48));
        input.setBackground(Ui.round(this, Ui.card(this), 24));
        input.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(0, -2, 1);
        ip.setMarginStart(Ui.dp(this, 6));
        ip.setMarginEnd(Ui.dp(this, 6));
        bar.addView(input, ip);
        TextView mic = Ui.button(this, "🎤", Ui.card(this), Ui.ink(this), v -> listen());
        bar.addView(mic);
        bar.addView(Ui.button(this, getString(R.string.send), Ui.accent(this), Ui.onAccent(this), v -> send()));
        root.addView(bar);
        setContentView(root);

        String body = getIntent().getStringExtra("sms_body");
        if (body == null) body = getIntent().getStringExtra(Intent.EXTRA_TEXT);
        if (body != null) input.setText(body);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        recreate();
    }

    private static String readAddress(Intent i) {
        String a = i.getStringExtra("address");
        Uri data = i.getData();
        if (a == null && data != null) {
            a = Uri.decode(data.getSchemeSpecificPart()).split("\\?")[0].split("[,;]")[0];
        }
        return a == null ? null : a.trim();
    }

    @Override protected void onResume() {
        super.onResume();
        getContentResolver().registerContentObserver(Uri.parse("content://mms-sms/"), true, observer);
        render();
    }

    @Override protected void onPause() {
        super.onPause();
        getContentResolver().unregisterContentObserver(observer);
    }

    @Override protected void onDestroy() {
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    private void render() {
        messages.removeAllViews();
        if (checkSelfPermission(Manifest.permission.READ_SMS) == 0) {
            threadId = Telephony.Threads.getOrCreateThreadId(this, address);
            String[] cols = {Telephony.Sms._ID, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE};
            try (Cursor c = getContentResolver().query(Telephony.Sms.CONTENT_URI, cols,
                    "thread_id=?", new String[]{String.valueOf(threadId)}, "date ASC")) {
                if (c != null && c.getCount() > MAX_SHOWN) c.moveToPosition(c.getCount() - MAX_SHOWN - 1);
                while (c != null && c.moveToNext()) add(c.getLong(0), c.getString(1), c.getLong(2), c.getInt(3));
            }
            renderMms();
            markRead();
        }
        for (Scheduler.Item item : Scheduler.list(this, address)) addScheduled(item);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private void markRead() {
        if (!isDefault(this)) return;
        ContentValues v = new ContentValues();
        v.put(Telephony.Sms.READ, 1);
        getContentResolver().update(Telephony.Sms.CONTENT_URI, v, "thread_id=? AND read=0",
                new String[]{String.valueOf(threadId)});
    }

    private void renderMms() {
        String[] columns = {Telephony.Mms._ID, Telephony.Mms.DATE, Telephony.Mms.MESSAGE_BOX};
        try (Cursor c = getContentResolver().query(Telephony.Mms.CONTENT_URI, columns, "thread_id=?",
                new String[]{String.valueOf(threadId)}, "date ASC")) {
            if (c == null) return;
            while (c.moveToNext()) {
                long id = c.getLong(0);
                long date = c.getLong(1) * 1000L;
                int box = c.getInt(2);
                boolean out = box == Telephony.Mms.MESSAGE_BOX_SENT || box == Telephony.Mms.MESSAGE_BOX_OUTBOX;
                Uri parts = Uri.parse("content://mms/" + id + "/part");
                try (Cursor p = getContentResolver().query(parts,
                        new String[]{Telephony.Mms.Part._ID, Telephony.Mms.Part.CONTENT_TYPE,
                                Telephony.Mms.Part.TEXT, Telephony.Mms.Part._DATA}, null, null, null)) {
                    if (p == null) continue;
                    while (p.moveToNext()) {
                        String type = p.getString(1);
                        if (type == null) continue;
                        if (type.startsWith("text/")) {
                            String text = p.getString(2);
                            if (text != null && !text.isEmpty())
                                bubble(text, out, out ? Ui.accent(this) : Ui.card(this), out ? Ui.onAccent(this) : Ui.ink(this));
                        } else if (type.startsWith("image/")) {
                            Uri imageUri = Uri.parse("content://mms/part/" + p.getLong(0));
                            try (InputStream stream = getContentResolver().openInputStream(imageUri)) {
                                Bitmap image = BitmapFactory.decodeStream(stream);
                                if (image != null) {
                                    ImageView view = new ImageView(this);
                                    view.setImageBitmap(image);
                                    view.setAdjustViewBounds(true);
                                    view.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.72f));
                                    view.setMaxHeight(Ui.dp(this, 280));
                                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                                    lp.gravity = out ? Gravity.END : Gravity.START;
                                    lp.topMargin = Ui.dp(this, 8);
                                    messages.addView(view, lp);
                                }
                            } catch (IOException | RuntimeException ignored) { }
                        }
                    }
                } catch (RuntimeException ignored) { }
                caption(DateUtils.getRelativeTimeSpanString(date).toString(), out);
            }
        } catch (RuntimeException ignored) {
            // Some OEM SMS providers restrict MMS part queries; retain the SMS conversation.
        }
    }

    private TextView bubble(String body, boolean out, int bg, int fg) {
        TextView b = Ui.text(this, body, 19, fg);
        b.setBackground(Ui.round(this, bg, 20));
        b.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        b.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.78f));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.gravity = out ? Gravity.END : Gravity.START;
        p.topMargin = Ui.dp(this, 8);
        messages.addView(b, p);
        return b;
    }

    private TextView caption(String s, boolean out) {
        TextView t = Ui.text(this, s, 14, Ui.muted(this));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.gravity = out ? Gravity.END : Gravity.START;
        messages.addView(t, p);
        return t;
    }

    private void add(long id, String body, long date, int type) {
        boolean out = type != Telephony.Sms.MESSAGE_TYPE_INBOX;
        TextView b = bubble(body, out, out ? Ui.accent(this) : Ui.card(this), out ? Ui.onAccent(this) : Ui.ink(this));
        b.setOnLongClickListener(v -> {
            confirm(R.string.delete_message, () -> getContentResolver().delete(
                    Uri.withAppendedPath(Telephony.Sms.CONTENT_URI, String.valueOf(id)), null, null));
            return true;
        });
        String time = DateUtils.getRelativeTimeSpanString(date).toString();
        if (type == Telephony.Sms.MESSAGE_TYPE_FAILED) {
            caption(getString(R.string.failed), true).setOnClickListener(v -> {
                getContentResolver().delete(Uri.withAppendedPath(Telephony.Sms.CONTENT_URI, String.valueOf(id)), null, null);
                Sms.send(this, address, body);
                render();
            });
        } else if (type == Telephony.Sms.MESSAGE_TYPE_OUTBOX) {
            caption(getString(R.string.sending), true);
        } else if (out) {
            caption(getString(R.string.sent) + " · " + time, true);
        } else {
            TextView listen = caption(time + "   " + getString(R.string.listen), false);
            listen.setMinHeight(Ui.dp(this, 40));
            listen.setOnClickListener(v -> speak(body));
        }
    }

    private void addScheduled(Scheduler.Item item) {
        TextView b = bubble(item.body, true, Ui.bg(this), Ui.ink(this));
        ((android.graphics.drawable.GradientDrawable) b.getBackground())
                .setStroke(Ui.dp(this, 2), 0xFFB98A24, Ui.dp(this, 6), Ui.dp(this, 4));
        caption("◷ " + DateUtils.formatDateTime(this, item.time,
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME), true);
        b.setOnClickListener(v -> confirm(R.string.cancel_scheduled, () -> {
            Scheduler.cancel(this, item.id);
            render();
        }));
    }

    private void confirm(int question, Runnable yes) {
        AlertDialog dialog = new AlertDialog.Builder(this).setMessage(question)
                .setPositiveButton(R.string.ok, (d, w) -> yes.run())
                .setNegativeButton(R.string.cancel, null).create();
        dialog.show();
        styleDialog(dialog);
    }

    private void send() {
        String body = input.getText().toString().trim();
        if (body.isEmpty()) return;
        if (!isDefault(this)) { askDefault(); return; }
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != 0) {
            requestPermissions(new String[]{Manifest.permission.SEND_SMS}, 1);
            return;
        }
        if (Sms.send(this, address, body)) {
            input.setText("");
            render();
        } else {
            toast(R.string.send_failed_keep_text);
            render();
        }
    }

    private void scheduleDialog() {
        if (input.getText().toString().trim().isEmpty()) { input.requestFocus(); return; }
        if (!isDefault(this)) { askDefault(); return; }
        String[] items = {getString(R.string.tonight), getString(R.string.tomorrow), getString(R.string.pick_time)};
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.schedule).setItems(items, (d, i) -> {
            Calendar t = Calendar.getInstance();
            if (i == 2) { pickTime(t); return; }
            if (i == 1) t.add(Calendar.DATE, 1);
            t.set(Calendar.HOUR_OF_DAY, i == 0 ? 21 : 8);
            t.set(Calendar.MINUTE, 0);
            t.set(Calendar.SECOND, 0);
            schedule(t.getTimeInMillis());
        }).create();
        dialog.show();
        styleDialog(dialog);
    }

    private void pickTime(Calendar t) {
        new DatePickerDialog(this, (d, y, m, day) -> new TimePickerDialog(this, (p, h, min) -> {
            t.set(y, m, day, h, min, 0);
            schedule(t.getTimeInMillis());
        }, t.get(Calendar.HOUR_OF_DAY), t.get(Calendar.MINUTE), true).show(),
                t.get(Calendar.YEAR), t.get(Calendar.MONTH), t.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void schedule(long time) {
        if (time <= System.currentTimeMillis()) { toast(R.string.past_time); return; }
        Scheduler.add(this, time, address, input.getText().toString().trim());
        input.setText("");
        render();
        if (Build.VERSION.SDK_INT >= 31 && !getSystemService(AlarmManager.class).canScheduleExactAlarms()) {
            toast(R.string.inexact);
            startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
        }
    }

    private void listen() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa".equals(Ui.lang(this)) ? "fa-IR" : "en-US");
        try { startActivityForResult(i, 4); } catch (ActivityNotFoundException e) { toast(R.string.no_mic); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request == 5) {
            if (result == RESULT_OK && data != null && data.getData() != null) confirmImageMms(data.getData());
            return;
        }
        if (request != 4 || result != RESULT_OK || data == null) return;
        ArrayList<String> words = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (words != null && !words.isEmpty()) input.append(words.get(0));
    }

    private void pickImageForMms() {
        if (!isDefault(this)) { askDefault(); return; }
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != 0) {
            requestPermissions(new String[]{Manifest.permission.SEND_SMS}, 6);
            toast(R.string.mms_permission);
            return;
        }
        Intent picker = new Intent(Intent.ACTION_GET_CONTENT);
        picker.setType("image/*");
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(picker, getString(R.string.choose_image)), 5);
        } catch (ActivityNotFoundException e) {
            toast(R.string.no_image_picker);
        }
    }

    private void confirmImageMms(Uri imageUri) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.mms_confirm_title)
                .setMessage(getString(R.string.mms_confirm_message, address))
                .setPositiveButton(R.string.send_mms, (confirmation, which) -> sendImageMms(imageUri))
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.show();
        styleDialog(dialog);
    }

    private void sendImageMms(Uri imageUri) {
        if (!isDefault(this)) { askDefault(); return; }
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != 0) {
            requestPermissions(new String[]{Manifest.permission.SEND_SMS}, 6);
            toast(R.string.mms_permission);
            return;
        }
        Bitmap image = null;
        try {
            image = decodeMmsImage(imageUri);
            Settings settings = new Settings();
            settings.setUseSystemSending(true);
            settings.setGroup(false);
            settings.setSendLongAsMms(false);
            settings.setSendLongAsMmsAfter(Integer.MAX_VALUE);
            Message message = new Message(input.getText().toString().trim(), address, image);
            Transaction transaction = new Transaction(this, settings);
            transaction.setExplicitBroadcastForSentMms(new Intent(this, PeykMmsSentReceiver.class));
            transaction.sendNewMessage(message, Transaction.NO_THREAD_ID);
            toast(R.string.mms_queued);
        } catch (IOException | RuntimeException e) {
            toast(R.string.mms_prepare_failed);
        } catch (OutOfMemoryError e) {
            toast(R.string.mms_image_too_large);
        } finally {
            if (image != null && !image.isRecycled()) image.recycle();
        }
    }

    private Bitmap decodeMmsImage(Uri imageUri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream stream = getContentResolver().openInputStream(imageUri)) {
            if (stream == null) throw new IOException("Image unavailable");
            BitmapFactory.decodeStream(stream, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IOException("Invalid image");
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / sample > 1024) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        try (InputStream stream = getContentResolver().openInputStream(imageUri)) {
            if (stream == null) throw new IOException("Image unavailable");
            Bitmap bitmap = BitmapFactory.decodeStream(stream, null, options);
            if (bitmap == null) throw new IOException("Unsupported image");
            return bitmap;
        }
    }

    private void speak(String text) {
        pendingSpeech = text;
        if (tts == null) {
            tts = new TextToSpeech(this, status -> {
                ttsReady = status == TextToSpeech.SUCCESS;
                if (ttsReady) speakNow(); else toast(R.string.no_voice);
            });
        } else if (ttsReady) {
            speakNow();
        }
    }

    private void speakNow() {
        Locale locale = PERSIAN.matcher(pendingSpeech).find() ? new Locale("fa", "IR") : Locale.US;
        if (tts.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) toast(R.string.no_voice);
        else tts.speak(pendingSpeech, TextToSpeech.QUEUE_FLUSH, null, "msg");
    }

    private void toast(int s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
