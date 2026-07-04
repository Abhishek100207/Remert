// Create a new file: DoneActionActivity.java
package com.example.remert;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

// This Activity acts as a reliable launch point. It should be transparent in the Manifest.
public class DoneActionActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent originalIntent = getIntent();

        // 1. --- START SNOOZE LOGIC (Broadcast) ---
        // We fire the SnoozeReceiver here to handle the persistent reschedule.
        Intent snoozeIntent = new Intent(this, SnoozeReceiver.class);
        if (originalIntent.getExtras() != null) {
            snoozeIntent.putExtras(originalIntent.getExtras());
        }
        sendBroadcast(snoozeIntent);

        // 2. --- GUARANTEED APP LAUNCH ---
        // This launches the MainActivity from an Activity Context (100% reliable).
        Intent launchMainIntent = new Intent(this, MainActivity.class);
        launchMainIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        launchMainIntent.putExtras(originalIntent.getExtras());
        launchMainIntent.putExtra("mark_done", true); // Pass the flag

        startActivity(launchMainIntent);

        // 3. Immediately close this intermediary activity
        finish();
    }
}