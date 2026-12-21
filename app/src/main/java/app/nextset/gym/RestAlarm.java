package app.nextset.gym;

import android.app.*;
import android.content.*;
import android.os.*;

public final class RestAlarm extends BroadcastReceiver {
    static final String CHANNEL = "rest";
    static long now() { return SystemClock.elapsedRealtime(); }

    static boolean exact(Context context) {
        return Build.VERSION.SDK_INT < 31 ||
                context.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    static void schedule(Context context, long end) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        Intent intent = new Intent(context, RestAlarm.class).putExtra("end", end);
        PendingIntent pending = PendingIntent.getBroadcast(context, 1, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        alarms.cancel(pending);
        context.getSystemService(NotificationManager.class).cancel(1);
        if (end <= now()) return;
        try {
            if (exact(context)) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, end, pending);
                return;
            }
        } catch (SecurityException ignored) {
            // Access may have been revoked since the previous check.
        }
        alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, end, pending);
    }

    @Override public void onReceive(Context context, Intent intent) {
        long end = intent.getLongExtra("end", 0);
        if (end == 0 || end != context.getSharedPreferences("gym", 0).getLong("end", 0)) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Таймер отдыха",
                NotificationManager.IMPORTANCE_HIGH);
        channel.enableVibration(true);
        manager.createNotificationChannel(channel);
        if (!manager.areNotificationsEnabled()) return;
        PendingIntent open = PendingIntent.getActivity(context, 0,
                new Intent(context, GymActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE);
        manager.notify(1, new Notification.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("Отдых закончился")
                .setContentText("Можно начать следующий подход").setContentIntent(open)
                .setAutoCancel(true).build());
    }
}

