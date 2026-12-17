package ir.peyk.sms;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        for (Scheduler.Item i : Scheduler.list(c, null)) {
            // more than an hour late: tell the user instead of sending a stale message
            if (System.currentTimeMillis() - i.time > 3_600_000L) {
                Context l = Ui.wrap(c);
                Notify.show(c, l.getString(R.string.app_name), l.getString(R.string.overdue), i.address);
            } else {
                Scheduler.arm(c, i);
            }
        }
    }
}
