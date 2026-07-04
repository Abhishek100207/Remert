package com.example.remert;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class HomeFragment extends Fragment implements EventAdapter.OnItemMenuClickListener {

    private EventDatabase eventDatabase;
    private EventAdapter adapter;
    private RecyclerView recyclerView;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // Ensure you are inflating the correct layout file that contains your RecyclerView
        View view = inflater.inflate(R.layout.fragment_calendar, container, false);

        recyclerView = view.findViewById(R.id.recycler_view_calendar_events);

        // Setup Adapter for HOME mode
        adapter = new EventAdapter();
        adapter.setCalendarMode(false); // Enable Checkboxes
        adapter.setOnItemMenuClickListener(this);

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);

        eventDatabase = EventDatabase.getDatabase(requireContext());

        // --- CRITICAL FIX: OBSERVE 'getUpcomingEvents' ---
        // Do NOT use getAllEvents(). That will show completed items.
        // getUpcomingEvents() uses the "WHERE isCompleted = 0" filter.
        eventDatabase.eventDao().getUpcomingEvents().observe(getViewLifecycleOwner(), events -> {
            adapter.setEvents(events);
        });

        return view;
    }

    // Bridge to MainActivity
    @Override
    public void onCheckBoxClick(Event event) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).onCheckBoxClick(event);
        }
    }

    @Override
    public void onEditClick(Event event) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).onEditClick(event);
        }
    }

    @Override
    public void onRemoveClick(Event event) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).onRemoveClick(event);
        }
    }
}