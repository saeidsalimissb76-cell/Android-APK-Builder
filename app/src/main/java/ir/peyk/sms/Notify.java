package ir.peyk.sms;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;

final class Notify {
    static void show(Context base, String title, String text, String address) {
        Context c = Ui.wrap(base);
        SharedPreferences prefs = Ui.prefs(base);
        if (!prefs.getBoolean("notifications", true)) return;
        if (!prefs.getBoolean("notification_preview", true)) text = c.getString(R.string.new_message);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        boolean vibrate = prefs.getBoolean("vibration", true);
        boolean sound = prefs.getBoolean("notification_sound", true);
        String channelId = "sms_v" + (vibrate ? "1" : "0") + "_s" + (sound ? "1" : "0");
        if (nm.getNotificationChannel(channelId) == null) {
            NotificationChannel channel = new NotificationChannel(channelId, c.getString(R.string.app_name),
                    NotificationManager.IMPORTANCE_HIGH);
            channel.enableVibration(vibrate);
            if (vibrate) channel.setVibrationPattern(new long[]{0, 180, 100, 180});
            channel.setSound(sound ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) : null,
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build());
            nm.createNotificationChannel(channel);
        }
        Intent open = address == null ? new Intent(c, MainActivity.class)
                : new Intent(c, ChatActivity.class).putExtra("address", address);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int id = address == null ? 1 : address.hashCode();
        PendingIntent tap = PendingIntent.getActivity(c, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        nm.notify(id, new Notification.Builder(c, channelId)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build());
    }
}
