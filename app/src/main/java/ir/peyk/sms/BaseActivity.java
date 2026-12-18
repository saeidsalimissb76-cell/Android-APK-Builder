package ir.peyk.sms;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Telephony;
import android.view.View;

public class BaseActivity extends Activity {
    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(Ui.wrap(base)); }

    @Override protected void onCreate(Bundle state) {
        boolean dark = Ui.dark(this);
        setTheme(dark ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(state);
        getWindow().setStatusBarColor(Ui.bg(this));
        getWindow().setNavigationBarColor(Ui.bg(this));
        if (!dark) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
    }

    static boolean isDefault(Context c) {
        return c.getPackageName().equals(Telephony.Sms.getDefaultSmsPackage(c));
    }

    void askDefault() {
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager roles = getSystemService(RoleManager.class);
            startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_SMS), 1);
        } else {
            startActivity(new Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
                    .putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, getPackageName()));
        }
    }

    void styleDialog(AlertDialog dialog) {
        if (dialog == null || dialog.getWindow() == null) return;
        dialog.getWindow().setBackgroundDrawable(Ui.round(this, Ui.card(this), 18));
        int color = Ui.gold(this);
        for (int which : new int[]{AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE,
                AlertDialog.BUTTON_NEUTRAL}) {
            android.widget.Button button = dialog.getButton(which);
            if (button != null) {
                button.setTextColor(color);
                button.setBackgroundTintList(ColorStateList.valueOf(Ui.card(this)));
            }
        }
    }
}
