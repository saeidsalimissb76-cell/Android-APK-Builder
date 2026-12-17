package ir.peyk.sms;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Telephony;
import android.widget.Toast;

import com.klinker.android.send_message.MmsSentReceiver;
import java.io.File;

public class PeykMmsSentReceiver extends MmsSentReceiver {
    @Override public void updateInInternalDatabase(Context context, Intent intent, int resultCode) {
        String uriValue = intent.getStringExtra(EXTRA_CONTENT_URI);
        if (uriValue != null) {
            ContentValues values = new ContentValues(1);
            values.put(Telephony.Mms.MESSAGE_BOX, resultCode == Activity.RESULT_OK
                    ? Telephony.Mms.MESSAGE_BOX_SENT : Telephony.Mms.MESSAGE_BOX_FAILED);
            context.getContentResolver().update(Uri.parse(uriValue), values, null, null);
        }
        String filePath = intent.getStringExtra(EXTRA_FILE_PATH);
        if (filePath != null) new File(filePath).delete();
    }

    @Override public void onMessageStatusUpdated(Context context, Intent intent, int resultCode) {
        String message = resultCode == Activity.RESULT_OK
                ? context.getString(R.string.mms_sent)
                : context.getString(R.string.mms_failed) + " " + resultCode;
        new Handler(Looper.getMainLooper()).post(() ->
                Toast.makeText(context, message, Toast.LENGTH_LONG).show());
    }
}
