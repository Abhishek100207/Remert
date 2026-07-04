package com.example.remert; // Check your package name
import com.example.remert.EventsFragmentDirections;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

public class EventsFragment extends Fragment implements EventAdapter.OnItemMenuClickListener {

    private EventDatabase eventDatabase;
    private RecyclerView recyclerView;
    private EventAdapter adapter;
    private LinearLayout emptyStateLayout; // The "No events yet" layout

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_events, container, false);

        // Get database instance
        eventDatabase = EventDatabase.getDatabase(requireContext());

        // Find views
        recyclerView = view.findViewById(R.id.recycler_view_events);
        emptyStateLayout = view.findViewById(R.id.layout_empty_state);

        // Setup the RecyclerView
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new EventAdapter();
        adapter.setOnItemMenuClickListener(this);
        recyclerView.setAdapter(adapter);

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
        EventDatabase.databaseWriteExecutor.execute(() -> {
            eventDatabase.eventDao().delete(event);
        });

        // Show Snackbar with Undo
        Snackbar.make(recyclerView, "Event removed", Snackbar.LENGTH_LONG)
                .setAction("UNDO", v -> {
                    EventDatabase.databaseWriteExecutor.execute(() -> {
                        eventDatabase.eventDao().insert(event);
                    });
                })
                .show();
    }

    private void observeEvents() {
        eventDatabase.eventDao().getAllEvents().observe(getViewLifecycleOwner(), new Observer<List<Event>>() {
            @Override
            public void onChanged(List<Event> allEvents) {
                // --- THIS IS THE NEW LOGIC ---
                // 1. Filter the list we just received from the database
                List<Event> filteredEvents = filterEventsForDisplay(allEvents);

                // 2. Give the *filtered* list to the adapter
                adapter.setEvents(filteredEvents);
                // --- END OF NEW LOGIC ---

                // Show/hide the empty state (this logic is the same)
                if (filteredEvents == null || filteredEvents.isEmpty()) {
                    recyclerView.setVisibility(View.GONE);
                    emptyStateLayout.setVisibility(View.VISIBLE);
                } else {
                    recyclerView.setVisibility(View.VISIBLE);
                    emptyStateLayout.setVisibility(View.GONE);
                }
            }
        });
    }
    private void setupSwipeToDelete() {
        // Get the icon and background
        Drawable deleteIcon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_baseline_delete_24);
        ColorDrawable swipeBackground = new ColorDrawable(ContextCompat.getColor(requireContext(), R.color.colorDeleteRed));

        ItemTouchHelper.SimpleCallback simpleCallback = new ItemTouchHelper.SimpleCallback(
                0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {

            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                return false; // We don't need drag-and-drop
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

            // --- THIS IS THE UPGRADED onChildDraw METHOD FOR ROUNDED CORNERS ---
            @Override
            public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder,
                                    float dX, float dY, int actionState, boolean isCurrentlyActive) {

                // Get the item view
                View itemView = viewHolder.itemView;

                // --- THIS FIXES THE "STICKY ICON" BUG ---
                // We only draw if the view is actively being swiped (dX is not 0)
                if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && dX != 0) {

                    // --- 1. DEFINE THE ROUNDED RECTANGLE PATH ---
                    // We need a path to "clip" the canvas, so our drawing stays rounded
                    Path clipPath = new Path();
                    RectF rectF = new RectF(itemView.getLeft(), itemView.getTop(), itemView.getRight(), itemView.getBottom());

                    // Get the corner radius from our theme (16dp). We convert dp to pixels.
                    float cornerRadiusPx = 16 * getResources().getDisplayMetrics().density;

                    // Create an array for all 8 corner values (x, y for each 4 corners)
                    float[] radii = {
                            cornerRadiusPx, cornerRadiusPx, // Top Left
                            cornerRadiusPx, cornerRadiusPx, // Top Right
                            cornerRadiusPx, cornerRadiusPx, // Bottom Right
                            cornerRadiusPx, cornerRadiusPx  // Bottom Left
                    };
                    clipPath.addRoundRect(rectF, radii, Path.Direction.CW); // CW = Clockwise

                    // Save the canvas state
                    c.save();
                    // Apply the rounded clip "mask"
                    c.clipPath(clipPath);

                    // --- 2. Draw the Red Background (it will be clipped) ---
                    if (dX > 0) { // Swiping to the right
                        swipeBackground.setBounds(itemView.getLeft(), itemView.getTop(),
                                itemView.getLeft() + ((int) dX), itemView.getBottom());
                    } else if (dX < 0) { // Swiping to the left
                        swipeBackground.setBounds(itemView.getRight() + ((int) dX),
                                itemView.getTop(), itemView.getRight(), itemView.getBottom());
                    }
                    swipeBackground.draw(c);

                    // --- 3. Calculate Icon Position and Scale (for Zoom) ---
                    int iconHeight = deleteIcon.getIntrinsicHeight();
                    int iconWidth = deleteIcon.getIntrinsicWidth();
                    int iconMargin = (itemView.getHeight() - iconHeight) / 2;
                    float swipeThreshold = itemView.getWidth() * 0.3f;
                    float scale = Math.min(Math.abs(dX) / swipeThreshold, 1.0f);
                    int scaledHeight = (int) (iconHeight * scale);
                    int scaledWidth = (int) (iconWidth * scale);
                    int iconTop = itemView.getTop() + (itemView.getHeight() - scaledHeight) / 2;
                    int iconBottom = iconTop + scaledHeight;

                    if (dX > 0) { // Swiping right
                        int iconLeft = itemView.getLeft() + iconMargin;
                        int iconRight = iconLeft + scaledWidth;
                        deleteIcon.setBounds(iconLeft, iconTop, iconRight, iconBottom);
                    } else { // Swiping left
                        int iconRight = itemView.getRight() - iconMargin;
                        int iconLeft = iconRight - scaledWidth;
                        deleteIcon.setBounds(iconLeft, iconTop, iconRight, iconBottom);
                    }

                    // --- 4. Set Fade (Alpha) and Draw Icon (it will also be clipped) ---
                    deleteIcon.setAlpha((int) (scale * 255)); // Fades in
                    deleteIcon.draw(c);

                    // --- 5. Restore canvas to its original state ---
                    c.restore();
                }

                // Let the helper draw the item as it's being swiped
                // This MUST be called last
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
            }
        };

        // Attach the swipe helper to the RecyclerView
        new ItemTouchHelper(simpleCallback).attachToRecyclerView(recyclerView);
    }

    // --- ADD THIS ENTIRE NEW METHOD ---
    private List<Event> filterEventsForDisplay(List<Event> allEvents) {
        // 1. Create a new, empty list for our filtered results.
        List<Event> filteredList = new ArrayList<>();

        // 2. Get today's date and calculate "tomorrow".
        Calendar tomorrow = Calendar.getInstance();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1); // Advance the date by 1 day.

        int tomorrowMonth = tomorrow.get(Calendar.MONTH);
        int tomorrowDay = tomorrow.get(Calendar.DAY_OF_MONTH);

        // 3. Create a Calendar object we can reuse for checking events.
        Calendar eventCal = Calendar.getInstance();

        // 4. Loop through every event from the database.
        for (Event event : allEvents) {
            String eventType = event.getEventType();

            if (eventType == null) {
                // Failsafe for very old data
                eventType = "Reminder";
            }

            switch (eventType) {
                case "Event":
                case "Reminder":
                    // It's an Event or Reminder, so always add it to the list.
                    filteredList.add(event);
                    break;

                case "Birthday":
                    // It's a Birthday, so we must check the date.

                    // Set our reusable Calendar to the event's date.
                    eventCal.setTimeInMillis(event.getEventDateTime());
                    int eventMonth = eventCal.get(Calendar.MONTH);
                    int eventDay = eventCal.get(Calendar.DAY_OF_MONTH);

                    // Check if the birthday's Month and Day match "tomorrow".
                    if (eventMonth == tomorrowMonth && eventDay == tomorrowDay) {
                        // This birthday is tomorrow! Add it to the list.
                        filteredList.add(event);
                    }
                    // If the birthday is not tomorrow, we do nothing (it's skipped).
                    break;
            }
        }

        // 5. Return the new list that contains *only* the events we want.
        return filteredList;
    }
}