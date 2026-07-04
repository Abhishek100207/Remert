package com.example.remert;

import android.content.Context;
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

    @Override
    public void onCheckBoxClick(Event event) {
        // Leave empty. Calendar view doesn't use the checkbox.
    }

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

        eventListAdapter = new EventAdapter();
        eventListAdapter.setCalendarMode(true);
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

    @Override
    public void onEditClick(Event event) {
        Bundle bundle = new Bundle();
        bundle.putInt("eventId", event.getId());
        NavHostFragment.findNavController(this).navigate(R.id.nav_add_event, bundle);
    }

    @Override
    public void onRemoveClick(Event event) {
        deleteEvent(event);
    }

    private void setupSwipeToDelete() {
        ItemTouchHelper.SimpleCallback simpleCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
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

    private void loadAllEventsForDots() {
        EventDatabase.databaseWriteExecutor.execute(() -> {
            List<Event> allEvents = eventDatabase.eventDao().getAllEventsSync();

            eventsMap.clear();
            for (Event event : allEvents) {
                LocalDate date = Instant.ofEpochMilli(event.getEventDateTime())
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate();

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

                    if (day.getDate().equals(selectedDate)) {
                        textView.setBackgroundResource(R.drawable.calendar_selected_bg);
                        textView.setTextColor(ContextCompat.getColor(context, R.color.white));
                    } else if (day.getDate().equals(today)) {
                        container.todayUnderline.setVisibility(View.VISIBLE);
                        textView.setTextColor(ContextCompat.getColor(context, R.color.cyan_blue));
                    } else {
                        textView.setTextColor(defaultDayColor);
                    }
                } else {
                    textView.setVisibility(View.INVISIBLE);
                    container.todayUnderline.setVisibility(View.GONE);
                    dotContainer.removeAllViews();
                }
            }
        });

        calendarView.setMonthScrollListener(calendarMonth -> {
            updateHeader(calendarMonth.getYearMonth());
            return null;
        });

        updateHeader(currentMonth);

        arrowPrev.setOnClickListener(v -> {
            calendarView.scrollToMonth(calendarView.findFirstVisibleMonth().getYearMonth().minusMonths(1));
        });

        arrowNext.setOnClickListener(v -> {
            calendarView.scrollToMonth(calendarView.findFirstVisibleMonth().getYearMonth().plusMonths(1));
        });

        observeDailyEvents(selectedDate);
    }

    private void updateHeader(YearMonth yearMonth) {
        String monthName = yearMonth.getMonth().getDisplayName(TextStyle.FULL, Locale.getDefault());
        String year = String.valueOf(yearMonth.getYear());
        calendarMonthText.setText(String.format("%s %s", monthName, year));

        boolean isSelectedMonth = yearMonth.equals(YearMonth.from(selectedDate));
        for (int i = 0; i < legendViews.size(); i++) {
            TextView legendText = legendViews.get(i);
            DayOfWeek dayOfWeek = DayOfWeek.MONDAY.plus(i);

            if (isSelectedMonth && dayOfWeek == selectedDate.getDayOfWeek()) {
                legendText.setBackgroundResource(R.drawable.calendar_selected_bg);
                legendText.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));
            } else {
                legendText.setBackground(null);
                legendText.setTextColor(defaultLegendColor);
            }
        }
    }

    class DayViewContainer extends ViewContainer {
        TextView textView;
        LinearLayout dotContainer;
        CalendarDay day;
        View todayUnderline;

        public DayViewContainer(@NonNull View view) {
            super(view);
            textView = view.findViewById(R.id.calendar_day_text);
            dotContainer = view.findViewById(R.id.calendar_dot_container);
            todayUnderline = view.findViewById(R.id.today_underline);

            view.setOnClickListener(v -> {
                if (day.getPosition() == DayPosition.MonthDate) {
                    LocalDate oldDate = selectedDate;
                    selectedDate = day.getDate();

                    calendarView.notifyDateChanged(day.getDate());
                    if (oldDate != null) {
                        calendarView.notifyDateChanged(oldDate);
                    }

                    YearMonth visibleMonth = calendarView.findFirstVisibleMonth().getYearMonth();
                    updateHeader(visibleMonth);

                    observeDailyEvents(selectedDate);
                }
            });
        }
    }

    private void drawDots(LinearLayout container, List<Event> events) {
        int maxDots = 3;
        for (int i = 0; i < events.size() && i < maxDots; i++) {
            Event event = events.get(i);
            View dotView = dotInflater.inflate(R.layout.calendar_day_dot, container, false);
            GradientDrawable dotBackground = (GradientDrawable) dotView.getBackground();
            switch (event.getEventType()) {
                case "Birthday":
                    dotBackground.setColor(ContextCompat.getColor(requireContext(), R.color.colorDotBirthday));
                    break;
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
            if (events != null) {
                events.sort((e1, e2) -> {
                    if (e1.isCompleted() == e2.isCompleted()) {
                        return Long.compare(e1.getEventDateTime(), e2.getEventDateTime());
                    }
                    return Boolean.compare(e1.isCompleted(), e2.isCompleted());
                });
            }

            eventListAdapter.setEvents(events);

            if (events == null || events.isEmpty()) {
                recyclerView.setVisibility(View.GONE);
                emptyStateLayout.setVisibility(View.VISIBLE);
            } else {
                recyclerView.setVisibility(View.VISIBLE);
                emptyStateLayout.setVisibility(View.GONE);
            }
        });
    }
}
