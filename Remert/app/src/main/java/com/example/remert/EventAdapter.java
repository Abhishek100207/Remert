package com.example.remert; // Check your package name

import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class EventAdapter extends RecyclerView.Adapter<EventAdapter.EventViewHolder> {

    private List<Event> eventList = new ArrayList<>();
    private SimpleDateFormat sdf = new SimpleDateFormat("EEE, MMM dd, yyyy", Locale.getDefault());

    @NonNull
    @Override
    public EventViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // Create the view for the row
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_event, parent, false);
        return new EventViewHolder(itemView);
    }

    public interface OnItemMenuClickListener {
        void onEditClick(Event event);
        void onRemoveClick(Event event);
    }

    private OnItemMenuClickListener menuClickListener;
    public void setOnItemMenuClickListener(OnItemMenuClickListener listener) {
        this.menuClickListener = listener;
    }


    @Override
    public void onBindViewHolder(@NonNull EventViewHolder holder, int position) {
        // Get the event for this row
        Event currentEvent = eventList.get(position);

        // "Bind" the data to the text views
        holder.textViewTitle.setText(currentEvent.getTitle());
        holder.textViewDateTime.setText(sdf.format(currentEvent.getEventDateTime()));

        // --- ADD THIS NEW LOGIC FOR THE ICON ---
        if (currentEvent.getEventType() != null) {
            // Use a switch statement to set the correct icon
            switch (currentEvent.getEventType()) {
                case "Birthday":
                    holder.iconEventType.setImageResource(R.drawable.ic_baseline_cake_24);
                    break;
                case "Event":
                    holder.iconEventType.setImageResource(R.drawable.ic_baseline_event_24);
                    break;
                case "Reminder":
                default: // Default to reminder (bell)
                    holder.iconEventType.setImageResource(R.drawable.ic_baseline_notifications_24);
                    break;
            }
        } else {
            // Fallback for any older data that might have a null type
            holder.iconEventType.setImageResource(R.drawable.ic_baseline_notifications_24);
        }

        // Set the click listener for the 3-dot menu (this is your existing code)
        holder.optionsMenuButton.setOnClickListener(view -> {
            showPopupMenu(view, currentEvent);
        });
    }
    private void showPopupMenu(View view, Event event) {
        PopupMenu popup = new PopupMenu(view.getContext(), view);
        popup.getMenuInflater().inflate(R.menu.event_item_menu, popup.getMenu());
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.menu_edit) {
                if (menuClickListener != null) {
                    menuClickListener.onEditClick(event);
                }
                return true;
            } else if (item.getItemId() == R.id.menu_remove) {
                if (menuClickListener != null) {
                    menuClickListener.onRemoveClick(event);
                }
                return true;
            }
            return false;
        });
        popup.show();
    }

    @Override
    public int getItemCount() {
        return eventList.size();
    }

    // This method lets our Fragment update the list of events
    public void setEvents(List<Event> events) {
        this.eventList = events;
        notifyDataSetChanged(); // Tell the adapter to refresh the list

    }

    public Event getEventAt(int position) {
        return eventList.get(position);
    }
    // This "ViewHolder" class just finds the TextViews inside our row layout
    class EventViewHolder extends RecyclerView.ViewHolder {
        private TextView textViewTitle;
        private TextView textViewDateTime;
        private ImageButton optionsMenuButton;
        private ImageView iconEventType;

        public EventViewHolder(@NonNull View itemView) {
            super(itemView);
            textViewTitle = itemView.findViewById(R.id.text_view_event_title);
            textViewDateTime = itemView.findViewById(R.id.text_view_event_datetime);
            optionsMenuButton = itemView.findViewById(R.id.button_options_menu);
            iconEventType = itemView.findViewById(R.id.icon_event_type);
        }
    }
}