package ir.peyk.sms;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Required for a default SMS app. MMS download is NOT implemented; the user is only told. */
public class MmsReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        Context l = Ui.wrap(c);
        Notify.show(c, l.getString(R.string.app_name), l.getString(R.string.mms), null);
    }
}
