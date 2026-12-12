package com.fitfuel.tracker;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import java.time.*;

public class ReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL="weekly_weight";
    static final String ACTION="com.fitfuel.tracker.WEIGH_IN_DUE";
    static final int ID=7001;
    static android.content.SharedPreferences prefs(Context c) { return c.getSharedPreferences("reminders",Context.MODE_PRIVATE); }
    static void channel(Context c) {
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Weekly weight check-in",NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("A reminder seven days after the last recorded weight");
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }
    static boolean allowed(Context c) {
        channel(c);
        NotificationManager n=c.getSystemService(NotificationManager.class);
        return (Build.VERSION.SDK_INT<33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)
            && n.areNotificationsEnabled() && n.getNotificationChannel(CHANNEL).getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }
    static PendingIntent alarm(Context c) {
        return PendingIntent.getBroadcast(c,ID,new Intent(c,ReminderReceiver.class).setAction(ACTION),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void schedule(Context c) {
        AlarmManager am=c.getSystemService(AlarmManager.class);
        PendingIntent p=alarm(c);
        am.cancel(p);
        LocalDate due=Store.nextDue(c);
        String dueKey=due==null?"":due.toString();
        android.content.SharedPreferences sp=prefs(c);
        if (!dueKey.equals(sp.getString("scheduled_due",""))) {
            sp.edit().putString("scheduled_due",dueKey).remove("sent_due").apply();
            c.getSystemService(NotificationManager.class).cancel(ID);
        }
        if (due==null || !sp.getBoolean("enabled",true) || !allowed(c) || dueKey.equals(sp.getString("sent_due",""))) return;
        long time=due.atTime(8,0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,Math.max(time,System.currentTimeMillis()+1000),p);
    }
    @Override public void onReceive(Context c,Intent i) {
        if (!ACTION.equals(i.getAction())) { schedule(c); return; }
        LocalDate due=Store.nextDue(c);
        if (due==null || !prefs(c).getBoolean("enabled",true) || !allowed(c)) return;
        if (due.atTime(8,0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()>System.currentTimeMillis()) { schedule(c); return; }
        if (due.toString().equals(prefs(c).getString("sent_due",""))) return;
        PendingIntent open=PendingIntent.getActivity(c,ID,new Intent(c,MainActivity.class).putExtra("weigh_in",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_reminder).setContentTitle("Weekly weight check-in").setContentText("Time to record your weight in FitFuel.").setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build();
        try { c.getSystemService(NotificationManager.class).notify(ID,n); prefs(c).edit().putString("sent_due",due.toString()).apply(); } catch (SecurityException ignored) {}
    }
}
