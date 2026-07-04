package com.example.remert;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.Calendar;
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
    private int eventId = -1; // Default is -1 (new event)
    private Event eventToEdit;
    private LiveData<Event> eventLiveData;

    private String currentSelectedType = "Event";

    private ArrayAdapter<CharSequence> eventTypeAdapter;
    private ArrayAdapter<CharSequence> priorityAdapter;
    private ArrayAdapter<CharSequence> snoozeAdapter;
    private ArrayAdapter<CharSequence> soundAdapter;
    private ArrayAdapter<CharSequence> backgroundAdapter;


    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // Inflate the layout
        View view = inflater.inflate(R.layout.fragment_add_event, container, false);

        // Get database instance
        eventDatabase = EventDatabase.getDatabase(requireContext());

        // Find all the UI views by their IDs
        editTextTitle = view.findViewById(R.id.edit_text_title);
        editTextDescription = view.findViewById(R.id.edit_text_description);
        editTextDateTime = view.findViewById(R.id.edit_text_date_time);
        dropdownPriority = view.findViewById(R.id.dropdown_priority);
        dropdownSnooze = view.findViewById(R.id.dropdown_snooze);
        dropdownSound = view.findViewById(R.id.dropdown_sound);
        dropdownBackground = view.findViewById(R.id.dropdown_background);
        buttonCreateEvent = view.findViewById(R.id.button_create_event);
        dropdownEventType = view.findViewById(R.id.dropdown_event_type);

        // Setup the dropdown menus
        setupDropdownAdapters();
        // Setup click listeners
        setupClickListeners();

        return view;
    }

    // --- THIS METHOD CHECKS IF WE ARE IN "EDIT MODE" ---
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // --- THIS IS THE NEW, CLEANER LOGIC ---

        // We start "clean" thanks to onDestroyView().
        // Now, just check if we are receiving new arguments for an "Edit".
        if (getArguments() != null) {
            int receivedId = getArguments().getInt("eventId", -1);

            if (receivedId != -1) {
                // This is a real "Edit" navigation
                this.eventId = receivedId;
                loadEventData(); // This will populate the UI

                // Clear the arguments so they don't stick
                getArguments().clear();

            } else {
                // Arguments were present, but no eventId. Reset UI.
                resetUiToDefaults();
            }
        } else {
            // No arguments, definitely a "New Event". Reset UI.
            resetUiToDefaults();
        }
    }

    private void setupDropdownAdapters() {
        // 1. Create all adapters and store them in our new variables
        eventTypeAdapter = ArrayAdapter.createFromResource(requireContext(),
                R.array.event_type_options, android.R.layout.simple_spinner_dropdown_item);
        priorityAdapter = ArrayAdapter.createFromResource(requireContext(),
                R.array.priority_options, android.R.layout.simple_spinner_dropdown_item);
        snoozeAdapter = ArrayAdapter.createFromResource(requireContext(),
                R.array.snooze_options, android.R.layout.simple_spinner_dropdown_item);
        soundAdapter = ArrayAdapter.createFromResource(requireContext(),
                R.array.sound_options, android.R.layout.simple_spinner_dropdown_item);
        backgroundAdapter = ArrayAdapter.createFromResource(requireContext(),
                R.array.background_options, android.R.layout.simple_spinner_dropdown_item);

        // 2. Attach the adapters to the dropdowns
        dropdownEventType.setAdapter(eventTypeAdapter);
        dropdownPriority.setAdapter(priorityAdapter);
        dropdownSnooze.setAdapter(snoozeAdapter);
        dropdownSound.setAdapter(soundAdapter);
        dropdownBackground.setAdapter(backgroundAdapter);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        // This is the critical cleanup step.
        // If we are observing an event (eventLiveData is not null),
        // we MUST remove the observer when the view is destroyed.
        // This prevents the observer from re-firing with old data
        // when the view is re-created (like when switching tabs).
        if (eventLiveData != null) {
            eventLiveData.removeObservers(getViewLifecycleOwner());
        }

        // Reset all edit-mode variables when the view is destroyed.
        // This guarantees a clean slate for the next time.
        this.eventLiveData = null;
        this.eventToEdit = null;
        this.eventId = -1;
    }
    // --- NEW METHOD: LOADS THE EVENT FROM THE DATABASE ---
    private void loadEventData() {
        // Observe the event from the database using its ID
        eventLiveData = eventDatabase.eventDao().getEventById(this.eventId);
        eventLiveData.observe(getViewLifecycleOwner(), event -> {
            if (event != null) {
                this.eventToEdit = event; // Store this for the save button
                populateUI(event); // Fill the form with this event's data
            }
        });
    }


    // --- NEW METHOD: FILLS THE FORM WITH EVENT DATA ---

    private void populateUI(Event event) {
        // 1. Set logic and text fields
        buttonCreateEvent.setText("Update Event");
        currentSelectedType = event.getEventType();
        editTextTitle.setText(event.getTitle());
        editTextDescription.setText(event.getDescription());
        selectedDateTime.setTimeInMillis(event.getEventDateTime());
        updateDateTimeEditText();

        // This will now work. We are not touching the adapters.
        dropdownEventType.setText(event.getEventType(), false);
        dropdownPriority.setText(event.getPriority(), false);
        dropdownSnooze.setText(event.getSnoozeInterval(), false);
        dropdownSound.setText(event.getNotificationSound(), false);
        dropdownBackground.setText(event.getNotificationBackground(), false);
    }
    private void resetUiToDefaults() {
        currentSelectedType = "Reminder";
        buttonCreateEvent.setText("Create Event");
        editTextTitle.setText("");
        editTextDescription.setText("");
        editTextDateTime.setText("");

        // This will now work. We are not touching the adapters.
        dropdownEventType.setText("Reminder", false);
        dropdownPriority.setText("Medium Priority", false);
        dropdownSnooze.setText("5 minutes", false);
        dropdownSound.setText("Default Sound", false);
        dropdownBackground.setText("Blue (Default)", false);
    }
    private void setupClickListeners() {
        editTextDateTime.setOnClickListener(v -> showDateTimePicker());
        buttonCreateEvent.setOnClickListener(v -> saveEvent());

        // --- ADD THIS LISTENER HERE ---
        dropdownEventType.setOnItemClickListener((adapterView, view, position, id) -> {
            // Update our variable when the user selects a new type
            currentSelectedType = (String) adapterView.getItemAtPosition(position);
            // Also update the date/time text field, in case it was already set
            updateDateTimeEditText();
        });
    }
    private void showDateTimePicker() {
        // --- This is the new, smart version ---

        // 1. Create the Date Picker Listener
        DatePickerDialog.OnDateSetListener dateSetListener = (view, year, month, dayOfMonth) -> {
            selectedDateTime.set(Calendar.YEAR, year);
            selectedDateTime.set(Calendar.MONTH, month);
            selectedDateTime.set(Calendar.DAY_OF_MONTH, dayOfMonth);

            // 2. CHECK THE EVENT TYPE
            if (currentSelectedType.equals("Birthday")) {
                // IT'S A BIRTHDAY:
                // Don't show the Time Picker.
                // Set time to midnight (start of the day)
                selectedDateTime.set(Calendar.HOUR_OF_DAY, 0);
                selectedDateTime.set(Calendar.MINUTE, 0);
                selectedDateTime.set(Calendar.SECOND, 0);

                // Update the text field
                updateDateTimeEditText();

            } else {
                // IT'S A REMINDER OR EVENT:
                // Show the Time Picker as normal
                TimePickerDialog.OnTimeSetListener timeSetListener = (timeView, hourOfDay, minute) -> {
                    selectedDateTime.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    selectedDateTime.set(Calendar.MINUTE, minute);
                    updateDateTimeEditText();
                };

                new TimePickerDialog(requireContext(), timeSetListener,
                        selectedDateTime.get(Calendar.HOUR_OF_DAY),
                        selectedDateTime.get(Calendar.MINUTE), false).show();
            }
        };

        // 3. Show the Date Picker (this part is the same)
        new DatePickerDialog(requireContext(), dateSetListener,
                selectedDateTime.get(Calendar.YEAR),
                selectedDateTime.get(Calendar.MONTH),
                selectedDateTime.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateDateTimeEditText() {
        // --- This is the new, smart version ---

        SimpleDateFormat sdf;

        if (currentSelectedType.equals("Birthday")) {
            // Use the "Date Only" format
            sdf = new SimpleDateFormat("EEE, MMM dd, yyyy", Locale.getDefault());
        } else {
            // Use the "Date and Time" format
            sdf = new SimpleDateFormat("EEE, MMM dd, yyyy 'at' hh:mm a", Locale.getDefault());
        }

        // Set the text
        editTextDateTime.setText(sdf.format(selectedDateTime.getTime()));
    }

    // --- THIS METHOD IS NOW UPDATED FOR BOTH CREATE AND EDIT ---
    private void saveEvent() {
        // 1. Get all data from the form
        String title = editTextTitle.getText().toString().trim();
        String description = editTextDescription.getText().toString().trim();
        long dateTime = selectedDateTime.getTimeInMillis();
        String priority = dropdownPriority.getText().toString();
        String snooze = dropdownSnooze.getText().toString();
        String sound = dropdownSound.getText().toString();
        String background = dropdownBackground.getText().toString();
        String eventType = dropdownEventType.getText().toString();

        // 2. Validate data
        if (title.isEmpty()) {
            editTextTitle.setError("Title is required");
            editTextTitle.requestFocus();
            return;
        }
        if (editTextDateTime.getText().toString().isEmpty()) {
            editTextDateTime.setError("Date & Time is required");
            editTextDateTime.requestFocus();
            Toast.makeText(requireContext(), "Please select a date and time", Toast.LENGTH_SHORT).show();
            return;
        }

        // 3. CHECK: Are we UPDATING or CREATING?
        if (eventToEdit != null) {
            // --- UPDATE LOGIC ---
            // We are in Edit Mode, so update the existing event object
            eventToEdit.setTitle(title);
            eventToEdit.setDescription(description);
            eventToEdit.setEventDateTime(dateTime);
            eventToEdit.setPriority(priority);
            eventToEdit.setSnoozeInterval(snooze);
            eventToEdit.setNotificationSound(sound);
            eventToEdit.setNotificationBackground(background);
            eventToEdit.setEventType(eventType);

            // 4. Save to database
            EventDatabase.databaseWriteExecutor.execute(() -> {
                eventDatabase.eventDao().update(eventToEdit);

                // After saving, show success and go back
                requireActivity().runOnUiThread(() -> {
                    Toast.makeText(requireContext(), "Event Updated!", Toast.LENGTH_SHORT).show();
                    NavHostFragment.findNavController(this).navigateUp(); // Go back
                });
            });

        } else {
            // --- CREATE LOGIC (your old code) ---
            // 3. Create a new Event object
            Event newEvent = new Event();
            newEvent.setTitle(title);
            newEvent.setDescription(description);
            newEvent.setEventDateTime(dateTime);
            newEvent.setPriority(priority);
            newEvent.setSnoozeInterval(snooze);
            newEvent.setNotificationSound(sound);
            newEvent.setNotificationBackground(background);
            newEvent.setEventType(eventType);

            // 4. Save to database
            EventDatabase.databaseWriteExecutor.execute(() -> {
                eventDatabase.eventDao().insert(newEvent);

                // After saving, show success and go back
                requireActivity().runOnUiThread(() -> {
                    Toast.makeText(requireContext(), "Event Created!", Toast.LENGTH_SHORT).show();
                    NavHostFragment.findNavController(this).navigateUp(); // Go back
                });
            });
        }
    }
}