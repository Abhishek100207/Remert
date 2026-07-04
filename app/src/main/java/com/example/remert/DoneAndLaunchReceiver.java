// DoneAndLaunchReceiver.java

package com.example.remert;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

public class DoneAndLaunchReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        int eventId = intent.getIntExtra("eventId", -1);

        // 1. Stop current sound/notification (This is mandatory)
        context.stopService(new Intent(context, RingtoneService.class));
        if (eventId != -1) {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(eventId);
        }

        // 2. Schedule the persistent snooze alarm
        if (eventId != -1) {
            // We run the DB check and reschedule on the background thread
            EventDatabase.databaseWriteExecutor.execute(() -> {
                EventDatabase db = EventDatabase.getDatabase(context);
                Event event = db.eventDao().getEventByIdSync(eventId);

                // Only schedule the next alarm if the event is NOT completed
                if (event != null && !event.isCompleted()) {
                    scheduleSnoozeAlarm(context, intent, event);
                }
            });
        }

        // 3. --- CRITICAL FIX: RE-FIRE THE WORKING PENDINGINTENT.GETACTIVITY ---
        // This is the only reliable way to launch the Activity from here.

        // We must re-create the original PendingIntent for launching MainActivity
        // (Uses eventId + 3000 as the original PendingIntent in RingtoneService)
        Intent openAppIntent = new Intent(context, MainActivity.class);
        openAppIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        openAppIntent.putExtras(intent);
        openAppIntent.putExtra("mark_done", true);
        openAppIntent.setAction("OPEN_REMERT_EVENT_" + eventId); // Original Action

        PendingIntent pendingOpenApp = PendingIntent.getActivity(
                context, eventId + 3000, openAppIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        // We launch this on the Main Thread to guarantee execution and prevent blocking the receiver.
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                // Launch the activity using the PendingIntent's send method
                pendingOpenApp.send();
                Toast.makeText(context, "Redirecting to Remert...", Toast.LENGTH_SHORT).show();
            } catch (PendingIntent.CanceledException e) {
                e.printStackTrace();
            }
        });
    }

    // --- Schedule Snooze Logic (Copied from SnoozeReceiver for encapsulation) ---
    private void scheduleSnoozeAlarm(Context context, Intent originalIntent, Event event) {
        String intervalString = event.getSnoozeInterval();
        long snoozeTimeMillis = 5 * 60 * 1000;

        // Parse the stored interval string
        if (intervalString != null && intervalString.contains(" ")) {
            try {
                String num = intervalString.split(" ")[0];
                int minutes = Integer.parseInt(num);
                snoozeTimeMillis = (long) minutes * 60 * 1000;
            } catch (Exception e) { }
        }

        long triggerTime = System.currentTimeMillis() + snoozeTimeMillis;
        Intent alarmIntent = new Intent(context, AlarmReceiver.class);
        alarmIntent.putExtras(originalIntent.getExtras());

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, event.getId(), alarmIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent);
                } else {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent);
                }
            } catch (SecurityException e) { e.printStackTrace(); }
        }
    }
}