package ir.peyk.sms;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        if (intent.getData() == null) return;
        Scheduler.Item i = Scheduler.get(c, intent.getData().getLastPathSegment());
        if (i == null) return;
        Scheduler.remove(c, i.id);
        Sms.send(c, i.address, i.body);
    }
}
