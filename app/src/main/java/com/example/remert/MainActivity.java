package com.example.remert;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.widget.Toolbar;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import java.util.Calendar;

public class MainActivity extends AppCompatActivity implements EventAdapter.OnItemMenuClickListener {

    private EventDatabase db;
    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {});

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 1. Setup the Toolbar
        Toolbar toolbar = findViewById(R.id.main_toolbar);
        setSupportActionBar(toolbar);

        // 2. IMPORTANT: This line stops the default title from showing up at all
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }

        // 3. Find the NavController
        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        NavController navController = navHostFragment.getNavController();

        // 4. Link ONLY the BottomNavigationView
        BottomNavigationView bottomNav = findViewById(R.id.bottom_navigation);
        NavigationUI.setupWithNavController(bottomNav, navController);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }// NOTE: We are NOT calling NavigationUI.setupWithNavController(toolbar, ...)
        // because that is what causes the title to change automatically.
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {

                ActivityCompat.requestPermissions(this,
                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
    }

    // 3. This method adds the 3 dots
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    // 4. This handles clicking "Logout" inside the 3 dots
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_logout) {
            signOut(); // Use your existing signOut() method
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleDoneAction(intent);
    }

    // --- LOGIC: HANDLE NOTIFICATION CLICK ---
    private void handleDoneAction(Intent intent) {
        if (intent != null && intent.getBooleanExtra("mark_done", false)) {
            // 1. Stop the sound service
            stopService(new Intent(this, RingtoneService.class));

            // 2. Remove the notification from the tray
            int eventId = intent.getIntExtra("eventId", -1);
            if (eventId != -1) {
                NotificationManager nm = getSystemService(NotificationManager.class);
                if (nm != null) nm.cancel(eventId);
            }

            // 3. Inform the user to check the box (as per your original requirement)
            Toast.makeText(this, "Mark the task as done in the list!", Toast.LENGTH_LONG).show();
        }
    }

    // MainActivity.java

    // --- LOGIC: CHECKBOX CLICK (ACTUAL COMPLETION) ---
    @Override
    public void onCheckBoxClick(Event event) {
        // 1. Stop any active sound/vibration/notification immediately
        stopService(new Intent(this, RingtoneService.class));
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(event.getId());

        // 2. Perform the loop logic in the background
        EventDatabase.databaseWriteExecutor.execute(() -> {
            processEventCompletion(event);
        });
    }

    private void processEventCompletion(Event event) {
        // 1. Mark current as DONE
        event.setCompleted(true);
        db.eventDao().update(event);

        // 2. Identify if it's a Birthday (trim and ignore case for safety)
        String type = (event.getEventType() != null) ? event.getEventType().trim() : "";

        if (type.equalsIgnoreCase("Birthday")) {
            // 3. Calculate exactly 1 year later
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(event.getEventDateTime());
            cal.add(Calendar.YEAR, 1);

            // 4. Create the NEW event object
            Event nextYearBirthday = new Event(
                    event.getTitle(),
                    event.getDescription(),
                    cal.getTimeInMillis(),
                    event.getPriority(),
                    event.getSnoozeInterval(),
                    event.getNotificationBackground(),
                    event.getSoundUri(),
                    event.getEventType()
            );

            // Ensure the new one is ACTIVE
            nextYearBirthday.setCompleted(false);

            // 5. Insert into Database and get the NEW ID
            long newId = db.eventDao().insert(nextYearBirthday);

            // 6. Schedule the alarm for the new entry
            if (newId > 0) {
                scheduleAlarmForNewEvent(nextYearBirthday, (int) newId);
            }

            // 7. Update UI on Main Thread
            runOnUiThread(() -> {
                Toast.makeText(this, "Birthday renewed for: " +
                                android.text.format.DateFormat.getDateFormat(this).format(cal.getTime()),
                        Toast.LENGTH_LONG).show();
            });
        } else {
            runOnUiThread(() -> Toast.makeText(this, "Marked as Done", Toast.LENGTH_SHORT).show());
        }
    }

    private void cancelAlarm(int eventId) {
        Intent intent = new Intent(this, AlarmReceiver.class);

        // The PendingIntent MUST match the one created in DoneAndCheckReceiver/scheduleAlarmForNewEvent
        // We use FLAG_UPDATE_CURRENT for cancellation.
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                this,
                eventId,
                intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(pendingIntent);
        }
    }

    // Bridge for EventAdapter
    public void onEventChecked(Event event) {
        onCheckBoxClick(event);
    }

    private void scheduleAlarmForNewEvent(Event event, int id) {
        Intent intent = new Intent(this, AlarmReceiver.class);
        intent.putExtra("title", event.getTitle());
        intent.putExtra("message", event.getDescription());
        intent.putExtra("eventId", id);
        intent.putExtra("soundUri", event.getSoundUri());

        PendingIntent pendingIntent = PendingIntent.getBroadcast(this, id, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, event.getEventDateTime(), pendingIntent);
        }
    }

    @Override
    public void onEditClick(Event event) { /* Edit Logic */ }

    @Override
    public void onRemoveClick(Event event) {
        EventDatabase.databaseWriteExecutor.execute(() -> db.eventDao().delete(event));
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }
    private void performLogout() {
        // 1. Re-configure the same options you used in LoginActivity
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .build();

        // 2. Get the client
        GoogleSignInClient mGoogleSignInClient = GoogleSignIn.getClient(this, gso);

        // 3. Call signOut and wait for completion
        mGoogleSignInClient.signOut().addOnCompleteListener(this, task -> {
            // 4. Once signed out, clear local session and go back to Login
            Toast.makeText(MainActivity.this, "Successfully logged out", Toast.LENGTH_SHORT).show();

            Intent intent = new Intent(MainActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK); // Clears history
            startActivity(intent);
            finish();
        });
    }
    private void signOut() {
        // 1. Configure the same options you used for Login
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .build();

        // 2. Get the client instance
        GoogleSignInClient mGoogleSignInClient = GoogleSignIn.getClient(this, gso);

        // 3. Perform the actual sign-out
        mGoogleSignInClient.signOut().addOnCompleteListener(this, task -> {
            // 4. Once Google is done, clean up the app state
            Toast.makeText(MainActivity.this, "Signed out successfully", Toast.LENGTH_SHORT).show();

            // Go back to LoginActivity
            Intent intent = new Intent(MainActivity.this, LoginActivity.class);
            // This line clears the back-stack so the user can't click 'Back' to return to their events
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private void updateUIWithUserInfo() {
        GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(this);
        if (account != null) {
            String personName = account.getDisplayName();
            String personEmail = account.getEmail();
            android.net.Uri personPhoto = account.getPhotoUrl();

            // Example: Setting the title of your Toolbar to the user's name
            if (getSupportActionBar() != null) {
                getSupportActionBar().setTitle("Hello, " + personName);
            }

            // If you have an ImageView for the profile photo, you can use a
            // library like Glide or Picasso to load personPhoto into it.
        }
    }
    private void createNotificationChannel() { /* Keep existing */ }
}