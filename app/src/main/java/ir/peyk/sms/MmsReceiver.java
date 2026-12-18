package ir.peyk.sms;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.klinker.android.send_message.Settings;
import com.klinker.android.send_message.Transaction;
import com.android.mms.transaction.PushReceiver;

/** Delegates incoming WAP Push MMS to the bundled parser/download/provider transaction flow. */
public class MmsReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        Settings settings = new Settings();
        settings.setGroup(false);
        // Text-only long messages always use multipart SMS; MMS is explicit image attachment only.
        settings.setSendLongAsMms(false);
        settings.setSendLongAsMmsAfter(Integer.MAX_VALUE);
        settings.setUseSystemSending(true);
        Transaction.settings = settings;
        try {
            new PushReceiver().onReceive(context.getApplicationContext(), intent);
        } catch (RuntimeException ignored) {
            // The system will retry/re-deliver WAP Push; do not claim success when parsing fails.
        }
    }
}
