package com.example.remert;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.textfield.TextInputEditText;
import com.google.api.client.util.DateTime;
import com.google.api.services.calendar.model.EventDateTime;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AddEventFragment extends Fragment {

    // --- Database ---
    private EventDatabase eventDatabase;

    // --- UI Components ---
    private TextInputEditText editTextTitle, editTextDescription, editTextDateTime;
    private AutoCompleteTextView dropdownPriority, dropdownSnooze, dropdownSound, dropdownBackground;
    private AutoCompleteTextView dropdownEventType;
    private Button buttonCreateEvent;

    // --- Date & Time ---
    private Calendar selectedDateTime = Calendar.getInstance();

    // --- "EDIT MODE" VARIABLES ---
    private int eventId = -1;
    private Event eventToEdit;
    private LiveData<Event> eventLiveData;

    private String currentSelectedType = "Event";

    // --- Sound Logic Variables ---
    private final List<String> soundNamesList = new ArrayList<>();
    private final List<String> soundUrisList = new ArrayList<>();
    private Uri currentSelectedSoundUri = Settings.System.DEFAULT_NOTIFICATION_URI;

    private final ActivityResultLauncher<Intent> soundPickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
                    if (uri != null) {
                        currentSelectedSoundUri = uri;
                        try {
                            android.media.Ringtone ringtone = android.media.RingtoneManager.getRingtone(requireContext(), uri);
                            String name = ringtone.getTitle(requireContext());
                            dropdownSound.setText(name, false);
                        } catch (Exception e) {
                            dropdownSound.setText("Custom Sound", false);
                        }
                    }
                } else {
                    if (dropdownSound.getText().toString().equals("Select Custom Sound...")) {
                        dropdownSound.setText("Default Event Sound", false);
                        currentSelectedSoundUri = Settings.System.DEFAULT_NOTIFICATION_URI;
                    }
                }
            }
    );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_add_event, container, false);

        eventDatabase = EventDatabase.getDatabase(requireContext());

        // Find Views
        editTextTitle = view.findViewById(R.id.edit_text_title);
        editTextDescription = view.findViewById(R.id.edit_text_description);
        editTextDateTime = view.findViewById(R.id.edit_text_date_time);
        dropdownPriority = view.findViewById(R.id.dropdown_priority);
        dropdownSnooze = view.findViewById(R.id.dropdown_snooze);
        dropdownSound = view.findViewById(R.id.dropdown_sound);
        dropdownBackground = view.findViewById(R.id.dropdown_background);
        buttonCreateEvent = view.findViewById(R.id.button_create_event);
        dropdownEventType = view.findViewById(R.id.dropdown_event_type);

        setupStaticDropdowns();
        loadSoundsList();
        setupClickListeners();

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            int receivedId = getArguments().getInt("eventId", -1);
            if (receivedId != -1) {
                this.eventId = receivedId;
                loadEventData();
                getArguments().clear();
            } else {
                resetUiToDefaults();
            }
        } else {
            resetUiToDefaults();
        }
    }



    private void setupStaticDropdowns() {
        dropdownEventType.setAdapter(createAdapter(R.array.event_type_options));
        dropdownPriority.setAdapter(createAdapter(R.array.priority_options));
        dropdownSnooze.setAdapter(createAdapter(R.array.snooze_options));
        dropdownBackground.setAdapter(createAdapter(R.array.background_options));
    }

    private ArrayAdapter<CharSequence> createAdapter(int arrayId) {
        return ArrayAdapter.createFromResource(requireContext(), arrayId, android.R.layout.simple_spinner_dropdown_item);
    }

    private void loadSoundsList() {
        // We use a basic list since SoundProfileDao might not be fully set up yet
        // In a real app, you would query db here. For now, we use defaults.
        soundNamesList.clear();
        soundUrisList.clear();
        soundNamesList.add("Default Event Sound");
        soundUrisList.add(Settings.System.DEFAULT_NOTIFICATION_URI.toString());
        soundNamesList.add("Default Reminder Sound");
        soundUrisList.add(Settings.System.DEFAULT_ALARM_ALERT_URI.toString());
        soundNamesList.add("Default Birthday Sound");
        soundUrisList.add(Settings.System.DEFAULT_RINGTONE_URI.toString());
        soundNamesList.add("Select Custom Sound...");
        soundUrisList.add("PICK_ACTION");

        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, soundNamesList);
        dropdownSound.setAdapter(adapter);

        if (eventToEdit != null) {
            matchUriToNameForEdit(eventToEdit.getSoundUri());
        }
    }

    private void setupClickListeners() {
        editTextDateTime.setOnClickListener(v -> showDateTimePicker());
        buttonCreateEvent.setOnClickListener(v -> saveEvent());

        dropdownEventType.setOnItemClickListener((adapterView, view, position, id) -> {
            currentSelectedType = (String) adapterView.getItemAtPosition(position);
            updateDateTimeEditText();
            if ("Birthday".equalsIgnoreCase(currentSelectedType)) {
                currentSelectedSoundUri = android.provider.Settings.System.DEFAULT_RINGTONE_URI;
                dropdownSound.setText("Default Birthday Sound", false);
            } else if ("Reminder".equalsIgnoreCase(currentSelectedType)) {
                currentSelectedSoundUri = android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI;
                dropdownSound.setText("Default Reminder Sound", false);
            } else {
                currentSelectedSoundUri = android.provider.Settings.System.DEFAULT_NOTIFICATION_URI;
                dropdownSound.setText("Default Event Sound", false);
            }
        });

        dropdownSound.setOnItemClickListener((parent, view, position, id) -> {
            String selectedUriString = soundUrisList.get(position);
            if (selectedUriString.equals("PICK_ACTION")) {
                Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
                intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL);
                intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
                intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Notification Sound");
                soundPickerLauncher.launch(intent);
            } else {
                currentSelectedSoundUri = Uri.parse(selectedUriString);
            }
        });
    }

    private void loadEventData() {
        eventLiveData = eventDatabase.eventDao().getEventById(this.eventId);
        eventLiveData.observe(getViewLifecycleOwner(), event -> {
            if (event != null) {
                this.eventToEdit = event;
                populateUI(event);
            }
        });
    }

    private void populateUI(Event event) {
        buttonCreateEvent.setText("Update Event");
        currentSelectedType = event.getEventType();
        editTextTitle.setText(event.getTitle());
        editTextDescription.setText(event.getDescription());
        selectedDateTime.setTimeInMillis(event.getEventDateTime());
        updateDateTimeEditText();
        dropdownEventType.setText(event.getEventType(), false);
        dropdownPriority.setText(event.getPriority(), false);
        dropdownSnooze.setText(event.getSnoozeInterval(), false);
        dropdownBackground.setText(event.getNotificationBackground(), false);
        currentSelectedSoundUri = Uri.parse(event.getSoundUri());
        matchUriToNameForEdit(event.getSoundUri());
    }

    private void matchUriToNameForEdit(String soundUri) {
        if (soundUri == null || soundUri.isEmpty()) {
            dropdownSound.setText("Default Event Sound", false);
            return;
        }
        int index = soundUrisList.indexOf(soundUri);
        if (index != -1) {
            dropdownSound.setText(soundNamesList.get(index), false);
        } else {
            try {
                android.media.Ringtone ringtone = android.media.RingtoneManager.getRingtone(requireContext(), Uri.parse(soundUri));
                String name = ringtone.getTitle(requireContext());
                dropdownSound.setText(name, false);
            } catch (Exception e) {
                dropdownSound.setText("Custom Sound", false);
            }
        }
    }

    private void resetUiToDefaults() {
        currentSelectedType = "Event";
        buttonCreateEvent.setText("Create Event");
        editTextTitle.setText("");
        editTextDescription.setText("");
        editTextDateTime.setText("");
        dropdownEventType.setText("Event", false);
        dropdownPriority.setText("Medium Priority", false);
        dropdownSnooze.setText("5 minutes", false);
        dropdownBackground.setText("Blue (Default)", false);
        dropdownSound.setText("Default Event Sound", false);
        currentSelectedSoundUri = Settings.System.DEFAULT_NOTIFICATION_URI;
    }

    private void showDateTimePicker() {
        DatePickerDialog.OnDateSetListener dateSetListener = (view, year, month, dayOfMonth) -> {
            selectedDateTime.set(Calendar.YEAR, year);
            selectedDateTime.set(Calendar.MONTH, month);
            selectedDateTime.set(Calendar.DAY_OF_MONTH, dayOfMonth);
            if ("Birthday".equalsIgnoreCase(currentSelectedType)) {
                selectedDateTime.set(Calendar.HOUR_OF_DAY, 0);
                selectedDateTime.set(Calendar.MINUTE, 0);
                selectedDateTime.set(Calendar.SECOND, 0);
                selectedDateTime.set(Calendar.MILLISECOND, 0);
                updateDateTimeEditText();
            } else {
                TimePickerDialog.OnTimeSetListener timeSetListener = (timeView, hourOfDay, minute) -> {
                    selectedDateTime.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    selectedDateTime.set(Calendar.MINUTE, minute);
                    selectedDateTime.set(Calendar.SECOND, 0);
                    selectedDateTime.set(Calendar.MILLISECOND, 0);
                    updateDateTimeEditText();
                };
                new TimePickerDialog(requireContext(), timeSetListener,
                        selectedDateTime.get(Calendar.HOUR_OF_DAY),
                        selectedDateTime.get(Calendar.MINUTE), false).show();
            }
        };
        new DatePickerDialog(requireContext(), dateSetListener,
                selectedDateTime.get(Calendar.YEAR),
                selectedDateTime.get(Calendar.MONTH),
                selectedDateTime.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateDateTimeEditText() {
        SimpleDateFormat sdf;
        if ("Birthday".equalsIgnoreCase(currentSelectedType)) {
            sdf = new SimpleDateFormat("EEE, MMM dd, yyyy", Locale.getDefault());
        } else {
            sdf = new SimpleDateFormat("EEE, MMM dd, yyyy 'at' hh:mm a", Locale.getDefault());
        }
        editTextDateTime.setText(sdf.format(selectedDateTime.getTime()));
    }

    private void scheduleNotification(Event event) {
        AlarmManager alarmManager = (AlarmManager) requireContext().getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(requireContext(), AlarmReceiver.class);
        intent.putExtra("eventId", event.getId());
        intent.putExtra("title", event.getTitle());
        intent.putExtra("message", event.getDescription());
        intent.putExtra("soundUri", event.getSoundUri());
        intent.putExtra("snoozeInterval", event.getSnoozeInterval());
        intent.putExtra("priority", event.getPriority());

        // --- THIS PASSES THE CORRECT TYPE TO THE ALARM ---
        intent.putExtra("eventType", event.getEventType());

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                requireContext(), event.getId(), intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        if (alarmManager != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, event.getEventDateTime(), pendingIntent);
                    } else {
                        alarmManager.set(AlarmManager.RTC_WAKEUP, event.getEventDateTime(), pendingIntent);
                    }
                } else {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, event.getEventDateTime(), pendingIntent);
                }
            } catch (SecurityException e) { e.printStackTrace(); }
        }
    }

    private void syncToGoogleCalendar(Event localEvent) {
        new Thread(() -> {
            try {
                com.google.api.services.calendar.Calendar service = CalendarClient.getCalendarService(requireContext());
                if (service == null) return;

                com.google.api.services.calendar.model.Event googleEvent = new com.google.api.services.calendar.model.Event()
                        .setSummary(localEvent.getTitle())
                        .setDescription(localEvent.getDescription());

                if ("Birthday".equalsIgnoreCase(localEvent.getEventType())) {
                    // 1. Set special Birthday Type
                    googleEvent.setEventType("birthday");

                    // 2. Birthdays MUST be all-day events (spanning exactly 1 day)
                    SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                    String dateStr = dateFormat.format(new Date(localEvent.getEventDateTime()));

                    googleEvent.setStart(new EventDateTime().setDate(new DateTime(dateStr)));
                    // End date is technically the next day for all-day events
                    long nextDayMillis = localEvent.getEventDateTime() + 86400000;
                    googleEvent.setEnd(new EventDateTime().setDate(new DateTime(dateFormat.format(new Date(nextDayMillis)))));

                    // 3. Set Annual Recurrence
                    googleEvent.setRecurrence(Arrays.asList("RRULE:FREQ=YEARLY"));

                    // 4. Required visibility for birthdays
                    googleEvent.setVisibility("private");
                    googleEvent.setTransparency("transparent");
                } else {
                    // Standard Event/Reminder Logic
                    DateTime start = new DateTime(localEvent.getEventDateTime());
                    googleEvent.setStart(new EventDateTime().setDateTime(start));
                    googleEvent.setEnd(new EventDateTime().setDateTime(new DateTime(localEvent.getEventDateTime() + 3600000)));
                }

                service.events().insert("primary", googleEvent).execute();
                // ... UI update logic ...
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void saveEvent() {
        String title = editTextTitle.getText().toString().trim();
        String description = editTextDescription.getText().toString().trim();
        long dateTime = selectedDateTime.getTimeInMillis();
        String priority = dropdownPriority.getText().toString();
        String snooze = dropdownSnooze.getText().toString();
        String background = dropdownBackground.getText().toString();
        String eventType = dropdownEventType.getText().toString();
        String soundUri = currentSelectedSoundUri != null ? currentSelectedSoundUri.toString() : "";

        if (title.isEmpty()) {
            editTextTitle.setError("Title is required");
            return;
        }

        Event newEvent = new Event(title, description, dateTime, priority, snooze, background, soundUri, eventType);
        String typeLabel = (eventType != null && !eventType.isEmpty()) ? eventType : "Event";

        EventDatabase.databaseWriteExecutor.execute(() -> {
            if (eventToEdit != null) {
                // Update existing event
                newEvent.setId(eventToEdit.getId());
                eventDatabase.eventDao().update(newEvent);
                scheduleNotification(newEvent);

                // Trigger Google Sync for Update if enabled
                checkAndSyncToGoogle(newEvent);

                requireActivity().runOnUiThread(() -> {
                    Toast.makeText(requireContext(), typeLabel + " Updated!", Toast.LENGTH_SHORT).show();
                    NavHostFragment.findNavController(this).popBackStack(R.id.nav_events, false);
                });
            } else {
                // Create new event
                long newId = eventDatabase.eventDao().insert(newEvent);
                newEvent.setId((int) newId);
                scheduleNotification(newEvent);

                // Trigger Google Sync for New Event if enabled
                checkAndSyncToGoogle(newEvent);

                requireActivity().runOnUiThread(() -> {
                    Toast.makeText(requireContext(), typeLabel + " Created!", Toast.LENGTH_SHORT).show();
                    NavHostFragment.findNavController(this).popBackStack(R.id.nav_events, false);
                });
            }
        });
    }

    private void checkAndSyncToGoogle(Event event) {
        // 1. Check if the "General" toggle is ON in Settings
        android.content.SharedPreferences prefs = requireContext().getSharedPreferences("RemertSettings", Context.MODE_PRIVATE);
        boolean isSyncEnabled = prefs.getBoolean("calendar_sync", false);

        // 2. Check if a Google user is signed in
        com.google.android.gms.auth.api.signin.GoogleSignInAccount account =
                com.google.android.gms.auth.api.signin.GoogleSignIn.getLastSignedInAccount(requireContext());

        if (isSyncEnabled && account != null) {
            syncToGoogleCalendar(event);
        }
    }


    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (eventLiveData != null) eventLiveData.removeObservers(getViewLifecycleOwner());
    }
}