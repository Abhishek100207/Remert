package com.example.remert;

import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.bumptech.glide.Glide;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

public class SettingsFragment extends Fragment {

    private ImageView profileImage;
    private TextView userNameText;
    private EventDatabase db;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_settings, container, false);
        db = EventDatabase.getDatabase(requireContext());

        profileImage = view.findViewById(R.id.img_profile);
        userNameText = view.findViewById(R.id.text_user_name);

        syncUserProfile();
        createNotificationChannel();

        // --- NAVIGATION LISTENERS ---
        view.findViewById(R.id.btn_profile).setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_settings_to_profile));
        view.findViewById(R.id.btn_theme).setOnClickListener(v -> showThemeDialog());
        view.findViewById(R.id.btn_notification).setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_settings_to_sound));

        MaterialSwitch syncSwitch = view.findViewById(R.id.switch_calendar_sync);
        android.content.SharedPreferences prefs = requireContext().getSharedPreferences("RemertSettings", Context.MODE_PRIVATE);

        if (syncSwitch != null) {
            // Set the initial state based on saved preferences
            syncSwitch.setChecked(prefs.getBoolean("calendar_sync", false));

            // Handle the user toggling the switch
            syncSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
                // Save the choice to memory
                prefs.edit().putBoolean("calendar_sync", isChecked).apply();

                if (isChecked) {
                    // Check if user is logged in before promising a sync
                    if (com.google.android.gms.auth.api.signin.GoogleSignIn.getLastSignedInAccount(requireContext()) == null) {
                        Toast.makeText(getContext(), "Please sign in to Google first!", Toast.LENGTH_LONG).show();
                        syncSwitch.setChecked(false);
                    } else {
                        Toast.makeText(getContext(), "Events will now sync to Gmail", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        // --- DND SWITCH LOGIC ---
        MaterialSwitch dndSwitch = view.findViewById(R.id.switch_dnd);
        boolean isDndActive = prefs.getBoolean("dnd_active", true);
        dndSwitch.setChecked(isDndActive);

        dndSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                prefs.edit().putBoolean("dnd_active", true).apply();
                Toast.makeText(getContext(), "Remert will stay silent in DND mode", Toast.LENGTH_SHORT).show();
            } else {
                showDndWarningDialog(dndSwitch, prefs);
            }
        });

        // --- MISC ---
        View.OnClickListener comingSoonClick = v -> Toast.makeText(getContext(), "Coming Soon!", Toast.LENGTH_SHORT).show();
        view.findViewById(R.id.btn_about).setOnClickListener(comingSoonClick);
        view.findViewById(R.id.btn_faq).setOnClickListener(comingSoonClick);

        return view;
    }

    private void syncUserProfile() {
        GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(requireContext());

        if (account != null) {
            userNameText.setText(account.getDisplayName());
            if (account.getPhotoUrl() != null) {
                Glide.with(this)
                        .load(account.getPhotoUrl())
                        .circleCrop()
                        .placeholder(R.drawable.ic_profile)
                        .into(profileImage);
            }
        } else {
            db.userDao().getUser().observe(getViewLifecycleOwner(), user -> {
                if (user != null) {
                    if (user.name != null) userNameText.setText(user.name);
                    if (user.imageUri != null) profileImage.setImageURI(Uri.parse(user.imageUri));
                }
            });
        }
    }

    private void showDndWarningDialog(MaterialSwitch dndSwitch, android.content.SharedPreferences prefs) {
        new MaterialAlertDialogBuilder(requireContext(), R.style.RemertAlertDialogTheme)
                .setTitle("Add to DND Exceptions")
                .setMessage("To let Remert ring while DND is On:\n\n1. Open DND Settings.\n2. Tap 'Apps'.\n3. Add Remert.")
                .setPositiveButton("Go to Settings", (dialog, which) -> {
                    prefs.edit().putBoolean("dnd_active", false).apply();
                    startActivity(new Intent("android.settings.ZEN_MODE_SETTINGS"));
                })
                .setNegativeButton("Cancel", (dialog, which) -> dndSwitch.setChecked(true))
                .show();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = requireContext().getSystemService(NotificationManager.class);
            android.app.NotificationChannel channel = new android.app.NotificationChannel(
                    "remert_high_priority", "High Priority Events", NotificationManager.IMPORTANCE_HIGH);
            channel.setBypassDnd(true);
            nm.createNotificationChannel(channel);
        }
    }

    private void showThemeDialog() {
        String[] themes = {"Light", "Dark", "System Default"};
        int currentMode = AppCompatDelegate.getDefaultNightMode();
        int checkedItem = (currentMode == AppCompatDelegate.MODE_NIGHT_NO) ? 0 :
                (currentMode == AppCompatDelegate.MODE_NIGHT_YES) ? 1 : 2;

        new MaterialAlertDialogBuilder(requireContext(), R.style.RemertAlertDialogTheme)
                .setTitle("Select App Theme")
                .setSingleChoiceItems(themes, checkedItem, (dialog, which) -> {
                    int mode = (which == 0) ? AppCompatDelegate.MODE_NIGHT_NO :
                            (which == 1) ? AppCompatDelegate.MODE_NIGHT_YES :
                                    AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
                    AppCompatDelegate.setDefaultNightMode(mode);
                    dialog.dismiss();
                    requireActivity().recreate();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
} // End of Class