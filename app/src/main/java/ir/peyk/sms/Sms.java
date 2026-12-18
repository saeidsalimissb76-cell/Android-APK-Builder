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
    /** Sends a (possibly multipart) SMS and records it. Only the default SMS app can write the record. */
    static void send(Context c, String address, String body) {
        Uri uri = null;
        try {
            ContentValues v = new ContentValues();
            v.put(Telephony.Sms.ADDRESS, address);
            v.put(Telephony.Sms.BODY, body);
            v.put(Telephony.Sms.DATE, System.currentTimeMillis());
            v.put(Telephony.Sms.READ, 1);
            v.put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_OUTBOX);
            uri = c.getContentResolver().insert(Telephony.Sms.CONTENT_URI, v);

            SmsManager sm = SmsManager.getDefault();
            if (Build.VERSION.SDK_INT >= 31) {
                sm = c.getSystemService(SmsManager.class);
                int sub = SubscriptionManager.getDefaultSmsSubscriptionId();
                if (sub != SubscriptionManager.INVALID_SUBSCRIPTION_ID) sm = sm.createForSubscriptionId(sub);
            }
            ArrayList<String> parts = sm.divideMessage(body);
            ArrayList<PendingIntent> sent = new ArrayList<>();
            ArrayList<PendingIntent> delivered = new ArrayList<>();
            boolean requestDeliveryReport = Ui.prefs(c).getBoolean("delivery_reports", false);
            for (int i = 0; i < parts.size(); i++) {
                Intent in = new Intent(c, SentReceiver.class).setData(uri).putExtra("last", i == parts.size() - 1);
                sent.add(PendingIntent.getBroadcast(c, i, in,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
                if (requestDeliveryReport) {
                    Intent report = new Intent(c, DeliveryReceiver.class).setData(uri).putExtra("part", i);
                    delivered.add(PendingIntent.getBroadcast(c, 10000 + i, report,
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
                }
            }
            sm.sendMultipartTextMessage(address, null, parts, sent,
                    requestDeliveryReport ? delivered : null);
        } catch (RuntimeException e) {
            if (uri != null) setType(c, uri, Telephony.Sms.MESSAGE_TYPE_FAILED, null);
        }
    }

    static void setType(Context c, Uri uri, int type, String where) {
        ContentValues v = new ContentValues();
        v.put(Telephony.Sms.TYPE, type);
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
