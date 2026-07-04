package com.example.remert;

import android.app.Activity;
import android.content.Intent;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;

public class NotificationSoundFragment extends Fragment {

    private EventDatabase db;
    private SoundAdapter adapter;
    private Uri tempSelectedUri; // Holds the URI while user is typing name

    // 1. Launcher to Open System Ringtone Picker
    ActivityResultLauncher<Intent> ringtoneLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    tempSelectedUri = result.getData().getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
                    if (tempSelectedUri != null) {
                        showNameDialog(); // Step 2: Ask for a name
                    }
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_notification_sound, container, false);
        db = EventDatabase.getDatabase(requireContext());

        RecyclerView recyclerView = view.findViewById(R.id.recycler_sounds);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new SoundAdapter();
        recyclerView.setAdapter(adapter);

        // Load saved sounds
        db.soundProfileDao().getAllSoundProfiles().observe(getViewLifecycleOwner(), sounds -> {
            adapter.setSounds(sounds);
        });

        // Add Sound Button
        view.findViewById(R.id.fab_add_sound).setOnClickListener(v -> openSystemRingtonePicker());

        return view;
    }

    private void openSystemRingtonePicker() {
        Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Tone for Remert");
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false);
        ringtoneLauncher.launch(intent);
    }

    private void showNameDialog() {
        final EditText input = new EditText(getContext());
        input.setHint("e.g., Morning Alarm");

        new MaterialAlertDialogBuilder(requireContext(), R.style.RemertAlertDialogTheme)
                .setTitle("Name this Sound")
                .setView(input)
                .setPositiveButton("Save", (dialog, which) -> {
                    String name = input.getText().toString();
                    if (!name.isEmpty()) {
                        saveSoundToDb(name, tempSelectedUri.toString());
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void saveSoundToDb(String name, String uri) {
        EventDatabase.databaseWriteExecutor.execute(() -> {
            db.soundProfileDao().insert(new SoundProfile(name, uri));
        });
        Toast.makeText(getContext(), "Sound Saved!", Toast.LENGTH_SHORT).show();
    }

    // --- Simple Internal Adapter Class ---
    private class SoundAdapter extends RecyclerView.Adapter<SoundAdapter.SoundViewHolder> {
        private List<SoundProfile> sounds = new ArrayList<>();

        void setSounds(List<SoundProfile> sounds) {
            this.sounds = sounds;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public SoundViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_sound, parent, false);
            return new SoundViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull SoundViewHolder holder, int position) {
            SoundProfile current = sounds.get(position);
            holder.nameText.setText(current.soundName);
            holder.deleteBtn.setOnClickListener(v -> {
                EventDatabase.databaseWriteExecutor.execute(() -> db.soundProfileDao().delete(current));
            });
        }

        @Override
        public int getItemCount() { return sounds.size(); }

        class SoundViewHolder extends RecyclerView.ViewHolder {
            TextView nameText;
            ImageView deleteBtn;
            SoundViewHolder(View itemView) {
                super(itemView);
                nameText = itemView.findViewById(R.id.text_sound_name);
                deleteBtn = itemView.findViewById(R.id.btn_delete_sound);
            }
        }
    }
}