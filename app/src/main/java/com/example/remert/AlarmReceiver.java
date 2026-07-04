package com.example.remert;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class AlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        // Pass all data directly to RingtoneService
        Intent serviceIntent = new Intent(context, RingtoneService.class);
        if (intent.getExtras() != null) {
            serviceIntent.putExtras(intent.getExtras());
        }

        // Start the service to play sound and show notification
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent);
        } else {
            context.startService(serviceIntent);
        }
    }

}