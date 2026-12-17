package ir.peyk.sms;

import android.app.Service;
import android.content.Intent;
import android.net.Uri;
import android.os.IBinder;

/** "Reply with a message" from the incoming-call screen. */
public class RespondService extends Service {
    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (intent != null && intent.getData() != null) {
            String to = Uri.decode(intent.getData().getSchemeSpecificPart()).split("\\?")[0];
            String text = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (text != null && !to.isEmpty()) Sms.send(this, to, text);
        }
        stopSelf(id);
        return START_NOT_STICKY;
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
