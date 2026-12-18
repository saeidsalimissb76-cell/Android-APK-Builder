package ir.peyk.sms;

import android.app.PendingIntent;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.ContactsContract.PhoneLookup;
import android.provider.Telephony;
import android.telephony.SmsManager;
import android.telephony.SubscriptionManager;
import java.util.ArrayList;

final class Sms {
    /** Inserts an outgoing row into the correct conversation, then submits SMS parts to the radio. */
    static boolean send(Context c, String address, String body) {
        Uri uri = null;
        try {
            long threadId = Telephony.Threads.getOrCreateThreadId(c, address);
            long now = System.currentTimeMillis();
            ContentValues v = new ContentValues();
            v.put(Telephony.Sms.ADDRESS, address);
            v.put(Telephony.Sms.BODY, body);
            v.put(Telephony.Sms.DATE, now);
            v.put(Telephony.Sms.DATE_SENT, 0L);
            v.put(Telephony.Sms.READ, 1);
            v.put(Telephony.Sms.SEEN, 1);
            v.put(Telephony.Sms.THREAD_ID, threadId);
            v.put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_OUTBOX);
            uri = c.getContentResolver().insert(Telephony.Sms.CONTENT_URI, v);
            if (uri == null) return false;

            SmsManager sm = SmsManager.getDefault();
            if (Build.VERSION.SDK_INT >= 31) {
                SmsManager system = c.getSystemService(SmsManager.class);
                if (system != null) sm = system;
                int sub = SubscriptionManager.getDefaultSmsSubscriptionId();
                if (sub != SubscriptionManager.INVALID_SUBSCRIPTION_ID) sm = sm.createForSubscriptionId(sub);
            }
            ArrayList<String> parts = sm.divideMessage(body);
            if (parts == null || parts.isEmpty()) {
                setType(c, uri, Telephony.Sms.MESSAGE_TYPE_FAILED, null);
                return false;
            }
            ArrayList<PendingIntent> sent = new ArrayList<>();
            ArrayList<PendingIntent> delivered = new ArrayList<>();
            boolean requestDeliveryReport = Ui.prefs(c).getBoolean("delivery_reports", false);
            int requestBase = (int) (System.nanoTime() & 0x3fffffff);
            for (int i = 0; i < parts.size(); i++) {
                Intent in = new Intent(c, SentReceiver.class).setData(uri)
                        .putExtra("last", i == parts.size() - 1);
                sent.add(PendingIntent.getBroadcast(c, requestBase + i, in,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
                if (requestDeliveryReport) {
                    Intent report = new Intent(c, DeliveryReceiver.class).setData(uri).putExtra("part", i);
                    delivered.add(PendingIntent.getBroadcast(c, requestBase + 10000 + i, report,
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
                }
            }
            // divideMessage + sendMultipartTextMessage explicitly preserve long text as concatenated SMS,
            // never convert it to MMS. MMS is sent only through the image attachment action.
            sm.sendMultipartTextMessage(address, null, parts, sent,
                    requestDeliveryReport ? delivered : null);
            return true;
        } catch (RuntimeException e) {
            if (uri != null) {
                try { setType(c, uri, Telephony.Sms.MESSAGE_TYPE_FAILED, null); }
                catch (RuntimeException ignored) { }
            }
            return false;
        }
    }

    static void setType(Context c, Uri uri, int type, String where) {
        ContentValues v = new ContentValues();
        v.put(Telephony.Sms.TYPE, type);
        if (type == Telephony.Sms.MESSAGE_TYPE_SENT) v.put(Telephony.Sms.DATE_SENT, System.currentTimeMillis());
        c.getContentResolver().update(uri, v, where, null);
    }

    static String name(Context c, String address) {
        if (c.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != 0) return address;
        Uri uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(address));
        try (Cursor cur = c.getContentResolver().query(uri, new String[]{PhoneLookup.DISPLAY_NAME}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) return cur.getString(0);
        } catch (RuntimeException ignored) { }
        return address;
    }
}
