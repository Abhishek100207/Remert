package com.example.remert;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.Toast;

public class SnoozeReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        int eventId = intent.getIntExtra("eventId", -1);

        // 1. Stop current sound/notification immediately
        context.stopService(new Intent(context, RingtoneService.class));
        if (eventId != -1) {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(eventId);
        }

        if (eventId != -1) {
            // FIX: Check DB before snoozing. If done, DO NOT snooze.
            EventDatabase.databaseWriteExecutor.execute(() -> {
                EventDatabase db = EventDatabase.getDatabase(context);
                Event event = db.eventDao().getEventByIdSync(eventId);

                // Only snooze if event exists AND is NOT completed
                if (event != null && !event.isCompleted()) {
                    scheduleSnoozeAlarm(context, intent, event);
                }
            });
        }
    }

    private void scheduleSnoozeAlarm(Context context, Intent originalIntent, Event event) {
        String intervalString = event.getSnoozeInterval();
        long snoozeTimeMillis = 5 * 60 * 1000;

        // Parse "10 minutes" string
        if (intervalString != null && intervalString.contains(" ")) {
            try {
                String num = intervalString.split(" ")[0];
                int minutes = Integer.parseInt(num);
                snoozeTimeMillis = (long) minutes * 60 * 1000;
            } catch (Exception e) { }
        }

        long triggerTime = System.currentTimeMillis() + snoozeTimeMillis;

        Intent alarmIntent = new Intent(context, AlarmReceiver.class);
        alarmIntent.putExtras(originalIntent.getExtras()); // Pass data forward

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                event.getId(),
                alarmIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent);
                } else {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent);
                }

                // Show toast on Main Thread
                // Handler is needed because we are in background thread
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() ->
                        Toast.makeText(context, "Snoozed for " + intervalString, Toast.LENGTH_SHORT).show()
                );

            } catch (SecurityException e) {
                e.printStackTrace();
            }
        }
    }
}