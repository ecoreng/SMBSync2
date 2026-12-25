package com.sentaroh.android.SMBSync2;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.app.NotificationManagerCompat;

import java.util.ArrayList;

/**
 * One screen that lists the permissions unattended syncing needs, shows which are granted,
 * and jumps to the right system page for each one that is not.
 */
public class PermissionChecklist {

    private static boolean sShownThisProcess = false;
    private static AlertDialog sDialog = null;
    private static Activity sActivity = null;

    private static class Item {
        String title, why;
        boolean ok;
        Intent fix;
    }

    private static Intent pkgIntent(Context c, String action) {
        return new Intent(action, Uri.parse("package:" + c.getPackageName()));
    }

    private static ArrayList<Item> evaluate(Context c) {
        ArrayList<Item> l = new ArrayList<Item>();

        Item n = new Item();
        n.title = "Notifications";
        n.why = "Shows sync progress and errors.";
        n.ok = NotificationManagerCompat.from(c).areNotificationsEnabled();
        n.fix = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName());
        l.add(n);

        Item f = new Item();
        f.title = "All files access";
        f.why = "Lets the app read the folders you back up.";
        f.ok = Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
        if (Build.VERSION.SDK_INT >= 30) f.fix = pkgIntent(c, Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
        l.add(f);

        Item a = new Item();
        a.title = "Alarms & reminders";
        a.why = "Lets scheduled syncs start on time.";
        a.ok = true;
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            a.ok = am.canScheduleExactAlarms();
            a.fix = pkgIntent(c, Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
        }
        l.add(a);

        Item b = new Item();
        b.title = "Battery: unrestricted";
        b.why = "Stops Android from pausing syncs in the background.";
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        b.ok = pm.isIgnoringBatteryOptimizations(c.getPackageName());
        b.fix = pkgIntent(c, Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
        l.add(b);
        return l;
    }

    public static boolean allGranted(Context c) {
        for (Item i : evaluate(c)) if (!i.ok) return false;
        return true;
    }

    /** Shows the checklist once per app process, and only when something is missing. */
    public static void showIfNeeded(Activity a) {
        if (sShownThisProcess || allGranted(a)) return;
        sShownThisProcess = true;
        show(a);
    }

    public static void show(final Activity a) {
        if (sDialog != null && sDialog.isShowing()) sDialog.dismiss();
        sActivity = a;
        final LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * a.getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad / 2, pad, 0);
        ScrollView sv = new ScrollView(a);
        sv.addView(root);
        sDialog = new AlertDialog.Builder(a).setTitle("Allow these so backups run by themselves")
                .setView(sv).setPositiveButton("Close", null).create();
        render(root);
        sDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) { sDialog = null; }
        });
        sDialog.getWindow().getDecorView().setTag(root);
        sDialog.show();
    }

    /** Call from onResume: ticks update after the user comes back from a system page. */
    public static void refreshIfShowing() {
        if (sDialog == null || !sDialog.isShowing()) return;
        Object r = sDialog.getWindow().getDecorView().getTag();
        if (r instanceof LinearLayout) render((LinearLayout) r);
    }

    private static void render(LinearLayout root) {
        final Activity a = sActivity;
        root.removeAllViews();
        for (final Item i : evaluate(a)) {
            TextView t = new TextView(a);
            t.setText((i.ok ? "\u2705  " : "\u274C  ") + i.title);
            t.setTextSize(17);
            t.setPadding(0, 12, 0, 0);
            root.addView(t);
            TextView w = new TextView(a);
            w.setText(i.why);
            w.setTextSize(13);
            root.addView(w);
            if (!i.ok && i.fix != null) {
                Button b = new Button(a);
                b.setText("Allow");
                b.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            a.startActivity(i.fix);
                        } catch (ActivityNotFoundException e) {
                            a.startActivity(pkgIntent(a, Settings.ACTION_APPLICATION_DETAILS_SETTINGS));
                        }
                    }
                });
                root.addView(b);
            }
        }
    }
}
