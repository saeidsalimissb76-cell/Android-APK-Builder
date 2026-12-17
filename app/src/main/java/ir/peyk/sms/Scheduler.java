package ir.peyk.sms;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import java.util.ArrayList;
import java.util.List;

/** Scheduled messages are kept in preferences as "time\naddress\nbody". */
final class Scheduler {
    static final class Item { String id, address, body; long time; }

    private static SharedPreferences store(Context c) { return c.getSharedPreferences("scheduled", Context.MODE_PRIVATE); }

    static Item get(Context c, String id) {
        String raw = store(c).getString(id, null);
        if (raw == null) return null;
        String[] p = raw.split("\n", 3);
        Item i = new Item();
        i.id = id;
        i.time = Long.parseLong(p[0]);
        i.address = p[1];
        i.body = p[2];
        return i;
    }

    static List<Item> list(Context c, String address) {
        List<Item> out = new ArrayList<>();
        for (String id : store(c).getAll().keySet()) {
            Item i = get(c, id);
            if (i != null && (address == null || i.address.equals(address))) out.add(i);
        }
        out.sort((a, b) -> Long.compare(a.time, b.time));
        return out;
    }

    static void add(Context c, long time, String address, String body) {
        String id = java.util.UUID.randomUUID().toString();
        store(c).edit().putString(id, time + "\n" + address + "\n" + body).commit();
        arm(c, get(c, id));
    }

    static void remove(Context c, String id) { store(c).edit().remove(id).commit(); }

    static void cancel(Context c, String id) {
        c.getSystemService(AlarmManager.class).cancel(intent(c, id));
        remove(c, id);
    }

    static void arm(Context c, Item i) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, i.time, intent(c, i.id));
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, i.time, intent(c, i.id));
        }
    }

    private static PendingIntent intent(Context c, String id) {
        Intent in = new Intent(c, AlarmReceiver.class).setData(Uri.parse("peyk://scheduled/" + id));
        return PendingIntent.getBroadcast(c, 0, in, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
