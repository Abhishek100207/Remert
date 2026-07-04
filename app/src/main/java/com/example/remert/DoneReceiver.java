package com.example.remert;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.core.app.NotificationManagerCompat;
import java.util.Calendar;

public class DoneReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        int eventId = intent.getIntExtra("eventId", -1);
        String snoozeIntervalStr = intent.getStringExtra("snoozeInterval");

        // 1. STOP SOUND & NOTIFICATION
        context.stopService(new Intent(context, RingtoneService.class));
        if (eventId != -1) {
            NotificationManagerCompat.from(context).cancel(eventId);
        }

        // 2. SCHEDULE SNOOZE (Requirement: "snooze interval remains")
        // We act as if we snoozed, so if the user DOESN'T check the box, it rings again.
        scheduleFallbackSnooze(context, intent, eventId, snoozeIntervalStr);

        // 3. REDIRECT TO APP
        Intent appIntent = new Intent(context, MainActivity.class);
        appIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        context.startActivity(appIntent);
    }

    private void scheduleFallbackSnooze(Context context, Intent originalIntent, int eventId, String intervalStr) {
        // Parse "5 min", "10 min" etc. Default to 5 min.
        int minutes = 5;
        if (intervalStr != null) {
            try {
                String number = intervalStr.replaceAll("[^0-9]", "");
                if (!number.isEmpty()) minutes = Integer.parseInt(number);
            } catch (Exception e) { minutes = 5; }
        }

        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.MINUTE, minutes);

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        // We use the SAME class (AlarmReceiver) and ID so that
        // EventsFragment.cancelAlarm() can find and kill this alarm if the user finishes the task.
        Intent snoozeIntent = new Intent(context, AlarmReceiver.class);
        snoozeIntent.putExtras(originalIntent);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, eventId, snoozeIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        if (alarmManager != null) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
            } catch (SecurityException e) {
                // Handle permission specific to Android 12+
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
            }
        }
    }
}