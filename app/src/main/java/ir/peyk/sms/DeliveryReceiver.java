package ir.peyk.sms;

import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Telephony;

/** Persists the network status returned for an SMS when delivery reports are requested. */
public class DeliveryReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        Uri message = intent.getData();
        if (message == null) return;
        ContentValues values = new ContentValues();
        values.put(Telephony.Sms.STATUS, getResultCode());
        try {
            context.getContentResolver().update(message, values, null, null);
        } catch (RuntimeException ignored) {
            // Providers and carriers may not expose delivery status consistently.
        }
    }
}
