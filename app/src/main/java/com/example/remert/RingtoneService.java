package com.example.remert;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.Vibrator;
import android.provider.Settings;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

public class RingtoneService extends Service {
    private MediaPlayer mediaPlayer;
    private Vibrator vibrator;
    private static final String CHANNEL_ID = "remert_alert_v2";

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        // --- 1. REMOVE ALL HANDLERS ---
        // We do not want any time-based auto-snooze. The notification will persist.

        // Ensure vibrator is initialized and played immediately
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null) vibrator.vibrate(new long[]{0, 500, 500, 500}, -1);

        // 2. Get Data
        String title = intent.getStringExtra("title");
        String message = intent.getStringExtra("message");
        int eventId = intent.getIntExtra("eventId", 0);
        String eventType = intent.getStringExtra("eventType");
        // Note: The eventType error is fixed by ensuring this line is here at the top.

        if (title == null) title = "Event Reminder";

        createChannel();

        // 3. INTENTS SETUP (Use unique RequestCodes for reliability)

        // A. DELETE INTENT (Snooze on Swipe)
        int deleteRequestCode = eventId + 1000;
        Intent deleteIntent = new Intent(this, SnoozeReceiver.class);
        deleteIntent.putExtras(intent);
        PendingIntent pendingDeleteIntent = PendingIntent.getBroadcast(
                this, deleteRequestCode, deleteIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        // B. SNOOZE ACTION BUTTON INTENT
        int snoozeRequestCode = eventId + 2000;
        Intent snoozeIntent = new Intent(this, SnoozeReceiver.class);
        snoozeIntent.putExtras(intent);
        PendingIntent pendingSnooze = PendingIntent.getBroadcast(
                this, snoozeRequestCode, snoozeIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        // C. CONTENT INTENT / DONE ACTION INTENT (Open MainActivity)
        int openAppRequestCode = eventId + 3000;
        Intent openAppIntent = new Intent(this, MainActivity.class);
        openAppIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        openAppIntent.putExtras(intent);
        openAppIntent.putExtra("mark_done", true); // Optional: Flag for MainActivity to handle
        // Using setAction ensures a unique PendingIntent that launches correctly
        openAppIntent.setAction("OPEN_REMERT_EVENT_" + eventId);
        PendingIntent pendingOpenApp = PendingIntent.getActivity(
                this, openAppRequestCode, openAppIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        int doneLaunchRequestCode = eventId + 70000; // Unique ID
        Intent doneLaunchActivityIntent = new Intent(this, DoneActionActivity.class); // <-- NEW ACTIVITY
        doneLaunchActivityIntent.putExtras(intent);
        PendingIntent pendingDoneLaunchActivity = PendingIntent.getActivity(
                this, doneLaunchRequestCode, doneLaunchActivityIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        // 4. NOTIFICATION BUILDER
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

                // --- KEY PERSISTENCE FIXES ---
                .setOngoing(true) // Makes it sticky, cannot be auto-dismissed
                .setAutoCancel(false) // Ensures it doesn't vanish on tap
                .setDeleteIntent(pendingDeleteIntent) // <-- SNOOZE ON SWIPE!

                // --- KEY LAUNCH FIXES ---
                .setContentIntent(pendingOpenApp) // <-- FIXES APP INFO REDIRECT

                // --- ACTION BUTTONS ---
                .addAction(android.R.drawable.ic_lock_idle_alarm, "Snooze", pendingSnooze)
                .addAction(android.R.drawable.checkbox_on_background, "Done", pendingDoneLaunchActivity)
                .build();

        // 5. START FOREGROUND SERVICE
        startForeground(eventId, notification);

        // 6. Play Sound based on Type
        playTypeSpecificSound(eventType);

        // Set OnCompletionListener to stop the *service* after sound, but leave notification
        if (mediaPlayer != null) {
            mediaPlayer.setOnCompletionListener(mp -> stopForeground(false));
        }

        return START_STICKY;
    }

    private void playTypeSpecificSound(String eventType) {
        // Vibrate first
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null) vibrator.vibrate(500);

        Uri soundUri;

        // --- LOGIC: CHOOSE SOUND BASED ON TYPE ---
        if ("Birthday".equalsIgnoreCase(eventType)) {
            // Birthdays get the Ringtone (Melodic)
            soundUri = Settings.System.DEFAULT_RINGTONE_URI;
        } else if ("Reminder".equalsIgnoreCase(eventType)) {
            // Reminders get the Notification sound (Short beep)
            soundUri = Settings.System.DEFAULT_NOTIFICATION_URI;
        } else {
            // "Event" gets the Alarm sound (Loud/Attention)
            soundUri = Settings.System.DEFAULT_ALARM_ALERT_URI;
        }

        try {
            initializeMediaPlayer(soundUri);
        } catch (Exception e) {
            e.printStackTrace();
            // Final fallback if something is wrong with phone settings
            try { initializeMediaPlayer(Settings.System.DEFAULT_NOTIFICATION_URI); } catch (Exception ex) {}
        }
    }

    private void initializeMediaPlayer(Uri uri) throws java.io.IOException {
        if (mediaPlayer != null) mediaPlayer.release();
        mediaPlayer = new MediaPlayer();
        mediaPlayer.setDataSource(this, uri);
        mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build());
        mediaPlayer.setLooping(false);
        mediaPlayer.prepare();
        mediaPlayer.start();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // We use IMPORTANCE_HIGH to get the heads-up notification.
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Remert Alarms",
                    NotificationManager.IMPORTANCE_HIGH
            );

            // If the MediaPlayer handles the sound, set the channel sound to null, but
            // ensure vibration is enabled (or at least not explicitly disabled) as requested.
            channel.setSound(null, null);       // Let MediaPlayer handle sound
            channel.enableVibration(true);      // <-- CHANGE: Enable vibration
            channel.setBypassDnd(true);         // Ensure alarm fires even in DND
            channel.setShowBadge(true);         // Show badge count
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mediaPlayer != null) mediaPlayer.release();
        if (vibrator != null) vibrator.cancel();
    }

    @Nullable @Override public IBinder onBind(Intent intent) { return null; }
}