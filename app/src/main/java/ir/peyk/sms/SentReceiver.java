package ir.peyk.sms;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;

public class SentReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        if (intent.getData() == null) return;
        if (getResultCode() != Activity.RESULT_OK) {
            Sms.setType(c, intent.getData(), Telephony.Sms.MESSAGE_TYPE_FAILED, null);
        } else if (intent.getBooleanExtra("last", false)) {
            // do not overwrite a failure reported by an earlier part
            Sms.setType(c, intent.getData(), Telephony.Sms.MESSAGE_TYPE_SENT,
                    "type<>" + Telephony.Sms.MESSAGE_TYPE_FAILED);
        }
    }
}
