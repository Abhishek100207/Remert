package com.example.remert;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.google.android.material.textfield.TextInputEditText;

public class ProfileFragment extends Fragment {

    private TextInputEditText nameInput, ageInput, genderInput, mobileInput, emailInput;
    private ImageView profileImage;
    private String currentImageUri = null;
    private EventDatabase db;

    // Photo Picker Launcher
    ActivityResultLauncher<PickVisualMediaRequest> pickMedia =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    currentImageUri = uri.toString();
                    profileImage.setImageURI(uri);
                    // Grant permission to read this URI in the future
                    requireContext().getContentResolver().takePersistableUriPermission(uri,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);
        db = EventDatabase.getDatabase(requireContext());

        profileImage = view.findViewById(R.id.img_profile_edit);
        nameInput = view.findViewById(R.id.input_name);
        ageInput = view.findViewById(R.id.input_age);
        genderInput = view.findViewById(R.id.input_gender);
        mobileInput = view.findViewById(R.id.input_mobile);
        emailInput = view.findViewById(R.id.input_email);
        Button saveBtn = view.findViewById(R.id.btn_save_profile);

        // Load existing data
        db.userDao().getUser().observe(getViewLifecycleOwner(), user -> {
            if (user != null) {
                nameInput.setText(user.name);
                ageInput.setText(user.age);
                genderInput.setText(user.gender);
                mobileInput.setText(user.mobile);
                emailInput.setText(user.email);
                if (user.imageUri != null) {
                    currentImageUri = user.imageUri;
                    profileImage.setImageURI(Uri.parse(user.imageUri));
                }
            }
        });

        // Click to pick image
        profileImage.setOnClickListener(v ->
                pickMedia.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));

        // Save Data
        saveBtn.setOnClickListener(v -> {
            String name = nameInput.getText().toString();
            String age = ageInput.getText().toString();
            String gender = genderInput.getText().toString();
            String mobile = mobileInput.getText().toString();
            String email = emailInput.getText().toString();

            User user = new User(name, age, gender, mobile, email, currentImageUri);

            EventDatabase.databaseWriteExecutor.execute(() -> {
                db.userDao().insert(user);
            });

            Toast.makeText(getContext(), "Profile Saved!", Toast.LENGTH_SHORT).show();
            // Go back to Settings
            getParentFragmentManager().popBackStack();
        });

        return view;
    }
}