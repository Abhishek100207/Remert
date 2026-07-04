package com.example.remert;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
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
    private boolean isCalendarMode = false;

    public interface OnItemMenuClickListener {
        void onEditClick(Event event);
        void onRemoveClick(Event event);
        void onCheckBoxClick(Event event);
    }

    private OnItemMenuClickListener menuClickListener;

    public void setOnItemMenuClickListener(OnItemMenuClickListener listener) {
        this.menuClickListener = listener;
    }

    public void setCalendarMode(boolean isCalendarMode) {
        this.isCalendarMode = isCalendarMode;
    }

    @NonNull
    @Override
    public EventViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_event, parent, false);
        return new EventViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull EventViewHolder holder, int position) {
        Event currentEvent = eventList.get(position);

        holder.textViewTitle.setText(currentEvent.getTitle());
        holder.textViewDateTime.setText(sdf.format(currentEvent.getEventDateTime()));

        // --- ICON LOGIC ---
        String type = currentEvent.getEventType();
        if (type == null) type = "";

        // Convert to lowercase for checking
        String typeLower = type.trim().toLowerCase();

        if (typeLower.contains("birthday")) {
            // Ensure you have R.drawable.ic_baseline_cake_24
            holder.iconEventType.setImageResource(R.drawable.ic_baseline_cake_24);
        } else if (typeLower.contains("reminder")) {
            // Ensure you have R.drawable.ic_baseline_notifications_24
            holder.iconEventType.setImageResource(R.drawable.ic_baseline_notifications_24);
        } else {
            // Default Event Icon
            holder.iconEventType.setImageResource(R.drawable.ic_baseline_event_24);
        }

        // --- CHECKBOX LOGIC (Keep exactly as is) ---
        if (currentEvent.isCompleted()) {
            holder.checkBoxDone.setVisibility(View.GONE);
            holder.optionsMenuButton.setVisibility(View.VISIBLE);
            holder.textViewTitle.setAlpha(0.5f);
            holder.optionsMenuButton.setOnClickListener(view -> showCompletedPopupMenu(view, currentEvent));
        } else {
            holder.textViewTitle.setAlpha(1.0f);
            holder.checkBoxDone.setVisibility(View.VISIBLE);
            holder.optionsMenuButton.setVisibility(View.VISIBLE);
            holder.optionsMenuButton.setOnClickListener(view -> showPopupMenu(view, currentEvent));
            holder.checkBoxDone.setOnCheckedChangeListener(null);
            holder.checkBoxDone.setChecked(false);
            holder.checkBoxDone.setOnClickListener(v -> {
                if (holder.checkBoxDone.isChecked() && menuClickListener != null) {
                    menuClickListener.onCheckBoxClick(currentEvent);
                }
            });
        }
    }

    // (Keep helper methods: showCompletedPopupMenu, showPopupMenu, getItemCount, setEvents, getEventAt, removeEventImmediate)
    // ...
    private void showCompletedPopupMenu(View view, Event event) {
        PopupMenu popup = new PopupMenu(view.getContext(), view);
        popup.getMenuInflater().inflate(R.menu.event_item_menu, popup.getMenu());
        popup.getMenu().findItem(R.id.menu_edit).setVisible(false);
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.menu_remove) {
                if (menuClickListener != null) menuClickListener.onRemoveClick(event);
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void showPopupMenu(View view, Event event) {
        PopupMenu popup = new PopupMenu(view.getContext(), view);
        popup.getMenuInflater().inflate(R.menu.event_item_menu, popup.getMenu());
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.menu_edit) {
                if (menuClickListener != null) menuClickListener.onEditClick(event);
                return true;
            } else if (item.getItemId() == R.id.menu_remove) {
                if (menuClickListener != null) menuClickListener.onRemoveClick(event);
                return true;
            }
            return false;
        });
        popup.show();
    }

    @Override
    public int getItemCount() { return eventList.size(); }

    public void setEvents(List<Event> events) {
        if (events != null) this.eventList = new ArrayList<>(events);
        else this.eventList = new ArrayList<>();
        notifyDataSetChanged();
    }

    public Event getEventAt(int position) { return eventList.get(position); }

    class EventViewHolder extends RecyclerView.ViewHolder {
        private TextView textViewTitle, textViewDateTime;
        private ImageButton optionsMenuButton;
        private ImageView iconEventType;
        private CheckBox checkBoxDone;

        public EventViewHolder(@NonNull View itemView) {
            super(itemView);
            textViewTitle = itemView.findViewById(R.id.text_view_event_title);
            textViewDateTime = itemView.findViewById(R.id.text_view_event_datetime);
            optionsMenuButton = itemView.findViewById(R.id.button_options_menu);
            iconEventType = itemView.findViewById(R.id.icon_event_type);
            checkBoxDone = itemView.findViewById(R.id.checkbox_done);
        }
    }
}