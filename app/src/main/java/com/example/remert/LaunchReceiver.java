package com.example.remert;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

public class LaunchReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        // Must ensure this runs on the main thread for Activity launch
        new Handler(Looper.getMainLooper()).post(() -> {
            Intent openAppIntent = new Intent(context, MainActivity.class);
            openAppIntent.setFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK |
                            Intent.FLAG_ACTIVITY_CLEAR_TOP |
                            Intent.FLAG_ACTIVITY_CLEAR_TASK // <-- THIS IS THE FINAL KEY
            );            context.startActivity(openAppIntent);
        });
        Intent snoozeIntent = new Intent(context, SnoozeReceiver.class);
        if (intent.getExtras() != null) {
            snoozeIntent.putExtras(intent.getExtras());
        }
        context.sendBroadcast(snoozeIntent);
    }
}