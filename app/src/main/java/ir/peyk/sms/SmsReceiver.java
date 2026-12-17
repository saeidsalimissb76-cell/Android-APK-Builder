package ir.peyk.sms;

import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;

public class SmsReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_DELIVER_ACTION.equals(intent.getAction())) return;
        SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (parts == null || parts.length == 0) return;
        StringBuilder body = new StringBuilder();
        for (SmsMessage p : parts) body.append(p.getDisplayMessageBody());
        String from = parts[0].getDisplayOriginatingAddress();

        ContentValues v = new ContentValues();
        v.put(Telephony.Sms.ADDRESS, from);
        v.put(Telephony.Sms.BODY, body.toString());
        v.put(Telephony.Sms.DATE, System.currentTimeMillis());
        v.put(Telephony.Sms.DATE_SENT, parts[0].getTimestampMillis());
        v.put(Telephony.Sms.READ, 0);
        v.put(Telephony.Sms.SEEN, 0);
        int sub = intent.getIntExtra("subscription", -1);
        if (sub >= 0) v.put(Telephony.Sms.SUBSCRIPTION_ID, sub);
        c.getContentResolver().insert(Telephony.Sms.Inbox.CONTENT_URI, v);
        Notify.show(c, Sms.name(c, from), body.toString(), from);
    }
}
