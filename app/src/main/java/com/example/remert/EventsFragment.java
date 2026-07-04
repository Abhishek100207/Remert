package com.example.remert;

import androidx.core.app.NotificationManagerCompat;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;

import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class EventsFragment extends Fragment implements EventAdapter.OnItemMenuClickListener {

    @Override
    public void onCheckBoxClick(Event event) {
        // 1. Visually mark as complete immediately
        event.setCompleted(true);

        // 2. Stop Sound & Notification (in case it's currently ringing)
        if (getContext() != null) {
            androidx.core.app.NotificationManagerCompat.from(getContext()).cancel(event.getId());
            getContext().stopService(new android.content.Intent(getContext(), RingtoneService.class));

            // Optional: Cancel future alarm if it was repeating,
            // but for now we just stop the current noise.
            cancelAlarm(event);
        }

        // 3. Update Database (Moves it to history/Calendar)
        EventDatabase.databaseWriteExecutor.execute(() -> {
            eventDatabase.eventDao().update(event);
        });

        // 4. UI Feedback
        com.google.android.material.snackbar.Snackbar.make(
                recyclerView, "Event moved to history", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT
        ).show();
    }

    private EventDatabase eventDatabase;
    private RecyclerView recyclerView;
    private EventAdapter adapter;
    private LinearLayout emptyStateLayout; // The "No events yet" layout
    private TextView dateTextView;
    private Handler dateUpdateHandler;
    private Runnable dateUpdateRunnable;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_events, container, false);

        // Get database instance
        eventDatabase = EventDatabase.getDatabase(requireContext());

        // Find views
        recyclerView = view.findViewById(R.id.recycler_view_events);
        emptyStateLayout = view.findViewById(R.id.layout_empty_state);
        dateTextView = view.findViewById(R.id.live_clock_date);

        // Setup date display with dd/mm/yy format
        setupDateDisplay();

        // Setup the RecyclerView
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new EventAdapter();
        adapter.setOnItemMenuClickListener(this);
        recyclerView.setAdapter(adapter);

        // --- FIX 1: ADD FAB CLICK LISTENER ---
        // This makes the "+" button actually work!
        FloatingActionButton fab = view.findViewById(R.id.fab_add_event);
        fab.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.actionNavEventsToNavAddEvent)
        );

        // Observe the database
        observeEvents();

        setupSwipeToDelete();
        return view;
    }

    @Override
    public void onEditClick(Event event) {
        Bundle bundle = new Bundle();
        bundle.putInt("eventId", event.getId());
        NavHostFragment.findNavController(this).navigate(R.id.actionNavEventsToNavAddEvent, bundle);
    }

    @Override
    public void onRemoveClick(Event event) {
        // 1. Cancel Alarm
        cancelAlarm(event);

        // 2. Clear Notification & Sound
        androidx.core.app.NotificationManagerCompat.from(requireContext()).cancel(event.getId());
        requireContext().stopService(new android.content.Intent(requireContext(), RingtoneService.class));

        // 3. Delete from DB
        EventDatabase.databaseWriteExecutor.execute(() -> {
            eventDatabase.eventDao().delete(event);
        });

        // --- NEW: Dynamic Message ---
        String typeLabel = (event.getEventType() != null) ? event.getEventType() : "Event";
        String message = typeLabel + " marked as done";

        // 4. Show Snackbar
        Snackbar.make(recyclerView, message, Snackbar.LENGTH_LONG)
                .setAction("UNDO", v -> {
                    EventDatabase.databaseWriteExecutor.execute(() -> {
                        eventDatabase.eventDao().insert(event);
                        // Ideally, re-schedule alarm here if needed
                    });
                })
                .show();
    }

    // --- ADD THIS HELPER METHOD ---
    private void cancelAlarm(Event event) {
        android.app.AlarmManager alarmManager = (android.app.AlarmManager) requireContext().getSystemService(android.content.Context.ALARM_SERVICE);

        android.content.Intent intent = new android.content.Intent(requireContext(), AlarmReceiver.class);
        // We don't need extras to cancel, just the matching class and ID

        android.app.PendingIntent pendingIntent = android.app.PendingIntent.getBroadcast(
                requireContext(),
                event.getId(), // ID MUST MATCH
                intent,
                android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_NO_CREATE
        );

        if (alarmManager != null && pendingIntent != null) {
            alarmManager.cancel(pendingIntent);
            pendingIntent.cancel();
        }
    }

    private void observeEvents() {
        eventDatabase.eventDao().getUpcomingEvents().observe(getViewLifecycleOwner(), events -> {
            if (events == null || events.isEmpty()) {
                recyclerView.setVisibility(View.GONE);
                emptyStateLayout.setVisibility(View.VISIBLE);
            } else {
                recyclerView.setVisibility(View.VISIBLE);
                emptyStateLayout.setVisibility(View.GONE);
                adapter.setEvents(events);
            }
        });
    }

    private void setupSwipeToDelete() {
        // Get the icon and background
        Drawable deleteIcon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_baseline_delete_24); // Make sure you have this icon or change it!
        // Fallback icon if delete icon is missing
        if (deleteIcon == null) deleteIcon = ContextCompat.getDrawable(requireContext(), android.R.drawable.ic_menu_delete);

        ColorDrawable swipeBackground = new ColorDrawable(ContextCompat.getColor(requireContext(), R.color.colorDeleteRed));

        ItemTouchHelper.SimpleCallback simpleCallback = new ItemTouchHelper.SimpleCallback(
                0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {

            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                Event eventToDelete = adapter.getEventAt(position);

                // Delete from database
                EventDatabase.databaseWriteExecutor.execute(() -> {
                    eventDatabase.eventDao().delete(eventToDelete);
                });

                // Show Snackbar with Undo
                Snackbar.make(recyclerView, "Event deleted", Snackbar.LENGTH_LONG)
                        .setAction("UNDO", v -> {
                            EventDatabase.databaseWriteExecutor.execute(() -> {
                                eventDatabase.eventDao().insert(eventToDelete);
                            });
                        })
                        .show();
            }

            @Override
            public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder,
                                    float dX, float dY, int actionState, boolean isCurrentlyActive) {

                View itemView = viewHolder.itemView;

                if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && dX != 0) {
                    Path clipPath = new Path();
                    RectF rectF = new RectF(itemView.getLeft(), itemView.getTop(), itemView.getRight(), itemView.getBottom());
                    float cornerRadiusPx = 16 * getResources().getDisplayMetrics().density;

                    float[] radii = {
                            cornerRadiusPx, cornerRadiusPx,
                            cornerRadiusPx, cornerRadiusPx,
                            cornerRadiusPx, cornerRadiusPx,
                            cornerRadiusPx, cornerRadiusPx
                    };
                    clipPath.addRoundRect(rectF, radii, Path.Direction.CW);

                    c.save();
                    c.clipPath(clipPath);

                    if (dX > 0) {
                        swipeBackground.setBounds(itemView.getLeft(), itemView.getTop(),
                                itemView.getLeft() + ((int) dX), itemView.getBottom());
                    } else if (dX < 0) {
                        swipeBackground.setBounds(itemView.getRight() + ((int) dX),
                                itemView.getTop(), itemView.getRight(), itemView.getBottom());
                    }
                    swipeBackground.draw(c);

                    // Draw Icon logic (simplified for null safety)
                    Drawable icon = ContextCompat.getDrawable(requireContext(), android.R.drawable.ic_menu_delete);
                    if (icon != null) {
                        int iconHeight = icon.getIntrinsicHeight();
                        int iconWidth = icon.getIntrinsicWidth();
                        int iconMargin = (itemView.getHeight() - iconHeight) / 2;
                        int iconTop = itemView.getTop() + (itemView.getHeight() - iconHeight) / 2;
                        int iconBottom = iconTop + iconHeight;

                        if (dX > 0) {
                            int iconLeft = itemView.getLeft() + iconMargin;
                            int iconRight = iconLeft + iconWidth;
                            icon.setBounds(iconLeft, iconTop, iconRight, iconBottom);
                        } else {
                            int iconRight = itemView.getRight() - iconMargin;
                            int iconLeft = iconRight - iconWidth;
                            icon.setBounds(iconLeft, iconTop, iconRight, iconBottom);
                        }
                        icon.draw(c);
                    }
                    c.restore();
                }
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
            }
        };

        new ItemTouchHelper(simpleCallback).attachToRecyclerView(recyclerView);
    }

    private void setupDateDisplay() {
        if (dateTextView == null) return;

        dateUpdateHandler = new Handler(Looper.getMainLooper());
        dateUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                if (dateTextView != null) {
                    SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yy", Locale.getDefault());
                    dateTextView.setText(sdf.format(Calendar.getInstance().getTime()));
                }
                if (dateUpdateHandler != null) {
                    dateUpdateHandler.postDelayed(this, 60000); // Update every minute
                }
            }
        };

        // Initial update
        dateUpdateRunnable.run();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (dateUpdateHandler != null && dateUpdateRunnable != null) {
            dateUpdateHandler.removeCallbacks(dateUpdateRunnable);
        }
    }

    private List<Event> filterEventsForDisplay(List<Event> allEvents) {
        List<Event> filteredList = new ArrayList<>();
        Calendar tomorrow = Calendar.getInstance();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);

        int tomorrowMonth = tomorrow.get(Calendar.MONTH);
        int tomorrowDay = tomorrow.get(Calendar.DAY_OF_MONTH);
        Calendar eventCal = Calendar.getInstance();

        for (Event event : allEvents) {
            String eventType = event.getEventType();
            if (eventType == null) eventType = "Reminder";

            switch (eventType) {
                case "Event":
                case "Reminder":
                    filteredList.add(event);
                    break;
                case "Birthday":
                    eventCal.setTimeInMillis(event.getEventDateTime());
                    int eventMonth = eventCal.get(Calendar.MONTH);
                    int eventDay = eventCal.get(Calendar.DAY_OF_MONTH);
                    if (eventMonth == tomorrowMonth && eventDay == tomorrowDay) {
                        filteredList.add(event);
                    }
                    break;
            }
        }
        return filteredList;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 1. Calculate the robust 30-day time window using Calendar
        long startTime = System.currentTimeMillis();

// Calculate the end time precisely 30 days from now
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(startTime);
        calendar.add(Calendar.DAY_OF_YEAR, 30); // Add exactly 30 days
        long endTime = calendar.getTimeInMillis();

// 2. Fetch data using the new filtered query
// FIX: Using requireContext() to resolve 'cannot find symbol variable context'
        LiveData<List<Event>> filteredEvents = EventDatabase.getDatabase(requireContext())
                .eventDao()
                .getEventsForNext30Days(startTime, endTime);

// 3. Observe the filteredEvents LiveData
        filteredEvents.observe(getViewLifecycleOwner(), events -> {
            // This block is what updates your UI.
            // Ensure your adapter's submitList method is called here:
            // adapter.submitList(events);
        });
    }

}