package com.example.remert;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.kizitonwose.calendar.core.CalendarDay;
import com.kizitonwose.calendar.core.CalendarMonth;
import com.kizitonwose.calendar.core.DayPosition;
import com.kizitonwose.calendar.view.CalendarView;
import com.kizitonwose.calendar.view.MonthDayBinder;
import com.kizitonwose.calendar.view.ViewContainer;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CalendarFragment extends Fragment implements EventAdapter.OnItemMenuClickListener {

    // --- (All your existing member variables are the same) ---
    private EventDatabase eventDatabase;
    private EventAdapter eventListAdapter;
    private final Map<LocalDate, List<Event>> eventsMap = new HashMap<>();
    private LiveData<List<Event>> dailyEventsObserver;
    private LocalDate selectedDate = LocalDate.now();
    private final LocalDate today = LocalDate.now();

    private CalendarView calendarView;
    private RecyclerView recyclerView;
    private LinearLayout emptyStateLayout;
    private LayoutInflater dotInflater;

    private int defaultDayColor;
    private int defaultLegendColor;

    private TextView calendarMonthText;
    private ImageButton arrowPrev;
    private ImageButton arrowNext;
    private List<TextView> legendViews = new ArrayList<>();


    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_calendar, container, false);

        eventDatabase = EventDatabase.getDatabase(requireContext());
        dotInflater = LayoutInflater.from(requireContext());

        calendarView = view.findViewById(R.id.calendar_view);
        recyclerView = view.findViewById(R.id.recycler_view_calendar_events);
        emptyStateLayout = view.findViewById(R.id.layout_calendar_empty_state);

        // --- NEW: Manually find all header views ---
        // We find them from the main "view" object using the ID we <include>d
        View header = view.findViewById(R.id.calendar_header);
        calendarMonthText = header.findViewById(R.id.calendar_month_text);
        arrowPrev = header.findViewById(R.id.calendar_arrow_prev);
        arrowNext = header.findViewById(R.id.calendar_arrow_next);
        legendViews.add(header.findViewById(R.id.legend_1));
        legendViews.add(header.findViewById(R.id.legend_2));
        legendViews.add(header.findViewById(R.id.legend_3));
        legendViews.add(header.findViewById(R.id.legend_4));
        legendViews.add(header.findViewById(R.id.legend_5));
        legendViews.add(header.findViewById(R.id.legend_6));
        legendViews.add(header.findViewById(R.id.legend_7));
        // --- END OF NEW CODE ---

        // Setup RecyclerView
        eventListAdapter = new EventAdapter();
        eventListAdapter.setOnItemMenuClickListener(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(eventListAdapter);

        setupSwipeToDelete();
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        loadAllEventsForDots();
    }

    // --- (onEditClick, onRemoveClick, setupSwipeToDelete, deleteEvent are all unchanged) ---
    @Override
    public void onEditClick(Event event) {
        Bundle bundle = new Bundle();
        bundle.putInt("eventId", event.getId());
        NavHostFragment.findNavController(this).navigate(R.id.nav_add_event, bundle);
    }
    @Override
    public void onRemoveClick(Event event) { deleteEvent(event); }
    private void setupSwipeToDelete() {
        ItemTouchHelper.SimpleCallback simpleCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) { return false; }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                if (position != RecyclerView.NO_POSITION) {
                    deleteEvent(eventListAdapter.getEventAt(position));
                }
            }
        };
        new ItemTouchHelper(simpleCallback).attachToRecyclerView(recyclerView);
    }
    private void deleteEvent(Event event) {
        EventDatabase.databaseWriteExecutor.execute(() -> eventDatabase.eventDao().delete(event));
        Snackbar.make(recyclerView, "Event deleted", Snackbar.LENGTH_LONG)
                .setAction("UNDO", v -> EventDatabase.databaseWriteExecutor.execute(() -> eventDatabase.eventDao().insert(event)))
                .show();
        loadAllEventsForDots();
    }

    // --- (loadAllEventsForDots is unchanged) ---
    private void loadAllEventsForDots() {
        EventDatabase.databaseWriteExecutor.execute(() -> {
            List<Event> allEvents = eventDatabase.eventDao().getAllEventsList();
            eventsMap.clear();
            for (Event event : allEvents) {
                LocalDate date = Instant.ofEpochMilli(event.getEventDateTime()).atZone(ZoneId.systemDefault()).toLocalDate();
                List<Event> eventsForThisDay = eventsMap.getOrDefault(date, new ArrayList<>());
                eventsForThisDay.add(event);
                eventsMap.put(date, eventsForThisDay);
            }
            if (getActivity() != null) {
                getActivity().runOnUiThread(this::setupCalendar);
            }
        });
    }

    private void setupCalendar() {
        Context context = requireContext();
        android.util.TypedValue typedValue = new android.util.TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.textColorPrimary, typedValue, true);
        defaultDayColor = ContextCompat.getColor(context, typedValue.resourceId);
        defaultLegendColor = defaultDayColor;
        YearMonth currentMonth = YearMonth.now();
        YearMonth startMonth = currentMonth.minusMonths(1200);
        YearMonth endMonth = currentMonth.plusMonths(1200);
        DayOfWeek firstDayOfWeek = DayOfWeek.MONDAY;

        calendarView.setup(startMonth, endMonth, firstDayOfWeek);
        calendarView.scrollToMonth(currentMonth);


        // --- DAY BINDER (Unchanged) ---
        calendarView.setDayBinder(new MonthDayBinder<DayViewContainer>() {
            @NonNull
            @Override
            public DayViewContainer create(@NonNull View view) {
                return new DayViewContainer(view);
            }
            @Override
            public void bind(@NonNull DayViewContainer container, CalendarDay day) {
                container.day = day;
                TextView textView = container.textView;
                LinearLayout dotContainer = container.dotContainer;

                // --- RESET THE DAY ---
                textView.setBackground(null);
                container.todayUnderline.setVisibility(View.GONE);
                dotContainer.removeAllViews();

                textView.setText(String.valueOf(day.getDate().getDayOfMonth()));

                if (day.getPosition() == DayPosition.MonthDate) {
                    textView.setVisibility(View.VISIBLE);

                    List<Event> events = eventsMap.get(day.getDate());
                    if (events != null && !events.isEmpty()) {
                        drawDots(dotContainer, events);
                    }

                    // --- THIS IS THE CORRECTED LOGIC ---
                    if (day.getDate().equals(selectedDate)) {
                        // 1. SELECTED DAY
                        textView.setBackgroundResource(R.drawable.calendar_selected_bg);
                        textView.setTextColor(ContextCompat.getColor(context, R.color.white));
                    } else if (day.getDate().equals(today)) {
                        // 2. "TODAY" (but not selected)
                        container.todayUnderline.setVisibility(View.VISIBLE);
                        textView.setTextColor(ContextCompat.getColor(context, R.color.cyan_blue));
                    } else {
                        // 3. NORMAL DAY (THIS IS THE FIX)
                        // We must set the color back to the default
                        textView.setTextColor(defaultDayColor);
                    }
                    // --- END OF FIX ---

                } else {
                    // This is an "out-date". Hide it.
                    textView.setVisibility(View.INVISIBLE);
                    container.todayUnderline.setVisibility(View.GONE);
                    dotContainer.removeAllViews();
                }
            }
        });

        // --- NEW: Manual Header Update Logic ---
        // This runs every time the calendar scrolls to a new month.
        calendarView.setMonthScrollListener(calendarMonth -> {
            updateHeader(calendarMonth.getYearMonth());
            return null; // Required for Kotlin compatibility
        });

        // --- NEW: Set up the initial header text ---
        updateHeader(currentMonth);

        // --- NEW: Set up arrow click listeners ---
        arrowPrev.setOnClickListener(v -> {
            calendarView.scrollToMonth(calendarView.findFirstVisibleMonth().getYearMonth().minusMonths(1));
        });
        arrowNext.setOnClickListener(v -> {
            calendarView.scrollToMonth(calendarView.findFirstVisibleMonth().getYearMonth().plusMonths(1));
        });

        // --- DELETED: The entire setMonthHeaderBinder block is gone ---

        observeDailyEvents(selectedDate);
    }

    // --- NEW: Helper method to update all header views ---
    private void updateHeader(YearMonth yearMonth) {
        // Set Month Title
        String monthName = yearMonth.getMonth().getDisplayName(TextStyle.FULL, Locale.getDefault());
        String year = String.valueOf(yearMonth.getYear());
        calendarMonthText.setText(String.format("%s %s", monthName, year));

        // Handle Week Day Highlights
        boolean isSelectedMonth = yearMonth.equals(YearMonth.from(selectedDate));
        for (int i = 0; i < legendViews.size(); i++) {
            TextView legendText = legendViews.get(i);
            DayOfWeek dayOfWeek = DayOfWeek.MONDAY.plus(i);

            if (isSelectedMonth && dayOfWeek == selectedDate.getDayOfWeek()) {
                legendText.setBackgroundResource(R.drawable.calendar_selected_bg);
                legendText.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));
            } else {
                // --- THIS IS THE FIX ---
                legendText.setBackground(null);
                // We must set the color back to the default
                legendText.setTextColor(defaultLegendColor);
                // --- END OF FIX ---
            }
        }
    }
    }

    // --- (DayViewContainer is simplified, MonthViewContainer is DELETED) ---
    // Helper Classes and Methods
    // Helper Classes and Methods
    class DayViewContainer extends ViewContainer {
        TextView textView;
        LinearLayout dotContainer;
        CalendarDay day;
        View todayUnderline; // <-- It's declared here

        public DayViewContainer(@NonNull View view) {
            super(view);
            textView = view.findViewById(R.id.calendar_day_text);
            dotContainer = view.findViewById(R.id.calendar_dot_container);

            // --- THIS IS THE MISSING LINE ---
            todayUnderline = view.findViewById(R.id.today_underline);
            // --- END OF FIX ---

            view.setOnClickListener(v -> {
                if (day.getPosition() == DayPosition.MonthDate) {
                    LocalDate oldDate = selectedDate;
                    selectedDate = day.getDate();

                    calendarView.notifyDateChanged(day.getDate());
                    if (oldDate != null) {
                        calendarView.notifyDateChanged(oldDate);
                    }

                    // Refresh the MONTH HEADERS
                    calendarView.notifyMonthChanged(YearMonth.from(day.getDate()));
                    if (oldDate != null && !YearMonth.from(oldDate).equals(YearMonth.from(day.getDate()))) {
                        calendarView.notifyMonthChanged(YearMonth.from(oldDate));
                    }

                    observeDailyEvents(selectedDate);
                }
            });
        }
    } // <-- THIS IS THE *ONLY* CLOSING BRACE. THE EXTRA ONE IS GONE.

    // --- (MonthViewContainer class is completely deleted) ---

    // --- (drawDots and observeDailyEvents are unchanged) ---
    private void drawDots(LinearLayout container, List<Event> events) {
        int maxDots = 3;
        for (int i = 0; i < events.size() && i < maxDots; i++) {
            Event event = events.get(i);
            View dotView = dotInflater.inflate(R.layout.calendar_day_dot, container, false);
            GradientDrawable dotBackground = (GradientDrawable) dotView.getBackground();
            switch (event.getEventType()) {
                case "Birthday":
                    dotBackground.setColor(ContextCompat.getColor(requireContext(), R.color.colorDotBirthday));
                    break;`
                case "Event":
                    dotBackground.setColor(ContextCompat.getColor(requireContext(), R.color.colorDotEvent));
                    break;
                default:
                    dotBackground.setColor(ContextCompat.getColor(requireContext(), R.color.colorDotReminder));
                    break;
            }
            container.addView(dotView);
        }
    }
    private void observeDailyEvents(LocalDate date) {
        long startOfDay = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long endOfDay = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();

        if (dailyEventsObserver != null) {
            dailyEventsObserver.removeObservers(getViewLifecycleOwner());
        }
        dailyEventsObserver = eventDatabase.eventDao().getEventsForDay(startOfDay, endOfDay);
        dailyEventsObserver.observe(getViewLifecycleOwner(), events -> {
            eventListAdapter.setEvents(events);
            if (events.isEmpty()) {
                recyclerView.setVisibility(View.GONE);
                emptyStateLayout.setVisibility(View.VISIBLE);
            } else {
                recyclerView.setVisibility(View.VISIBLE);
                emptyStateLayout.setVisibility(View.GONE);
            }
        });
    }