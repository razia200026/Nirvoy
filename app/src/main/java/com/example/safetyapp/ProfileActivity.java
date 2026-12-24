package com.example.safetyapp;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;

import com.canhub.cropper.CropImageContract;
import com.canhub.cropper.CropImageContractOptions;
import com.canhub.cropper.CropImageOptions;
import com.canhub.cropper.CropImageView;
import com.example.safetyapp.helper.PhoneNumbers;
import com.example.safetyapp.sos.SosStore;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.*;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;

public class ProfileActivity extends BaseActivity {

    private TextView usernameTextView, emailTextView;
    private TextView textName, textMobile, textEmail, textAddress;
    private EditText editName, editMobile, editAddress;
    private MaterialButton editProfileButton;
    private ProgressBar progressBar;
    private ImageView profileImageView, coverPhotoView;
    private com.google.android.material.floatingactionbutton.FloatingActionButton btnEditCover, btnEditProfilePic;

    private DatabaseReference userRef;
    private FirebaseUser currentUser;
    private boolean isEditing = false;
    private boolean isSelectingCoverPhoto = false;
    private ActivityResultLauncher<CropImageContractOptions> cropImageLauncher;
    /** The cropper offers the camera, but crashes if it is not allowed. Then only offer the gallery. */
    private final ActivityResultLauncher<String> cameraPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), this::openPhotoPicker);

    private String name = "";
    private String mobile = "";
    private String address = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupLayout(R.layout.activity_profile, "Profile", true, R.id.nav_home, false);

        // Initialize views
        usernameTextView = findViewById(R.id.username);
        emailTextView = findViewById(R.id.email);
        textName = findViewById(R.id.text_name);
        textMobile = findViewById(R.id.text_mobile);
        textEmail = findViewById(R.id.text_email);
        textAddress = findViewById(R.id.text_address);

        editName = findViewById(R.id.edit_name);
        editMobile = findViewById(R.id.edit_mobile);
        editAddress = findViewById(R.id.edit_address);

        editProfileButton = findViewById(R.id.btn_edit_profile);
        progressBar = findViewById(R.id.progressBar);
        profileImageView = findViewById(R.id.profile_image);
        coverPhotoView = findViewById(R.id.cover_photo);
        btnEditCover = findViewById(R.id.btn_edit_cover);
        btnEditProfilePic = findViewById(R.id.btn_edit_profile_pic);

        currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "User not logged in!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        userRef = FirebaseDatabase.getInstance().getReference("Users").child(currentUser.getUid());

        // Initialize crop image launcher
        cropImageLauncher = registerForActivityResult(
                new CropImageContract(),
                result -> {
                    if (result.isSuccessful()) {
                        Uri croppedUri = result.getUriContent();
                        if (croppedUri != null) {
                            if (isSelectingCoverPhoto) {
                                saveCoverPhotoToDatabase(croppedUri);
                            } else {
                                saveProfilePictureToDatabase(croppedUri);
                            }
                        }
                    } else {
                        Exception error = result.getError();
                        if (error != null) {
                            Toast.makeText(this, "Cropping error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    }
                }
        );

        // Set click listeners for profile and cover photo
        profileImageView.setOnClickListener(v -> changePhoto(false));
        btnEditProfilePic.setOnClickListener(v -> changePhoto(false));
        btnEditCover.setOnClickListener(v -> changePhoto(true));

        // Not before the details are here: saving empty fields would erase them.
        editProfileButton.setEnabled(false);
        loadProfile();

        editProfileButton.setOnClickListener(v -> {
            if (isEditing) {
                saveProfile();
            } else {
                enableEditing();
            }
        });

    }

    private void loadProfile() {
        progressBar.setVisibility(View.VISIBLE);
        userRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                progressBar.setVisibility(View.GONE);
                name = UserProfile.valueOf(snapshot, "name");
                mobile = UserProfile.valueOf(snapshot, "mobile");
                address = UserProfile.valueOf(snapshot, "address");
                if (name.isEmpty()) name = UserProfile.real(currentUser.getDisplayName());
                showDetails();
                editProfileButton.setEnabled(true);

                if (snapshot.exists()) {
                    String photoBase64 = snapshot.child("photoBase64").getValue(String.class);
                    String coverPhotoBase64 = snapshot.child("coverPhotoBase64").getValue(String.class);

                    // Load profile image if available
                    if (photoBase64 != null && !photoBase64.isEmpty()) {
                        try {
                            byte[] decodedBytes = Base64.decode(photoBase64, Base64.DEFAULT);
                            Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
                            profileImageView.setImageBitmap(bitmap);
                        } catch (Exception e) {
                            profileImageView.setImageResource(R.drawable.user_profile);
                        }
                    } else {
                        profileImageView.setImageResource(R.drawable.user_profile);
                    }

                    // Load cover photo if available
                    if (coverPhotoBase64 != null && !coverPhotoBase64.isEmpty()) {
                        try {
                            byte[] decodedBytes = Base64.decode(coverPhotoBase64, Base64.DEFAULT);
                            Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
                            coverPhotoView.setImageBitmap(bitmap);
                        } catch (Exception e) {
                            // Keep default gradient background
                        }
                    }
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(ProfileActivity.this, "Failed to load profile.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showDetails() {
        usernameTextView.setText(name.isEmpty() ? getString(R.string.profile_add_name) : name);
        emailTextView.setText(currentUser.getEmail());
        showDetail(textName, name);
        showDetail(textMobile, mobile);
        showDetail(textEmail, currentUser.getEmail()); // The one used to log in, so not editable here.
        showDetail(textAddress, address);
    }

    private void showDetail(TextView view, String value) {
        view.setText(value == null || value.isEmpty() ? getString(R.string.profile_not_set) : value);
    }

    private void setEditing(boolean editing) {
        isEditing = editing;
        editProfileButton.setText(editing ? "Save" : "Edit Profile");
        editProfileButton.setCompoundDrawablesWithIntrinsicBounds(editing ? R.drawable.ic_save : R.drawable.edit_24, 0, 0, 0);
        editProfileButton.setCompoundDrawablePadding(16);
        int visibility = editing ? View.VISIBLE : View.GONE;
        editName.setVisibility(visibility);
        editMobile.setVisibility(visibility);
        editAddress.setVisibility(visibility);
    }

    private void enableEditing() {
        setEditing(true);
        editName.setText(name);
        editMobile.setText(mobile);
        editAddress.setText(address);
    }

    private void saveProfile() {
        String typedMobile = editMobile.getText().toString().trim();
        String newMobile = typedMobile.isEmpty() ? "" : PhoneNumbers.normalize(this, typedMobile);
        if (newMobile == null) {
            editMobile.setError(getString(R.string.contact_bad_number));
            editMobile.requestFocus();
            return;
        }
        name = editName.getText().toString().trim();
        mobile = newMobile;
        address = editAddress.getText().toString().trim();

        // An empty value removes the entry, so details can also be cleared.
        HashMap<String, Object> changes = new HashMap<>();
        changes.put("name", name.isEmpty() ? null : name);
        changes.put("mobile", mobile.isEmpty() ? null : mobile);
        changes.put("address", address.isEmpty() ? null : address);
        // Without internet the changes are kept, and sent later. So only a refusal is worth a message.
        userRef.updateChildren(changes).addOnFailureListener(e -> {
            Toast.makeText(this, R.string.profile_not_saved, Toast.LENGTH_LONG).show();
            loadProfile();
        });
        SosStore.get(this).setUserName(name); // An SOS says who needs help.
        Toast.makeText(this, R.string.profile_updated, Toast.LENGTH_SHORT).show();
        setEditing(false);
        showDetails();
    }

    private void changePhoto(boolean cover) {
        isSelectingCoverPhoto = cover;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            openPhotoPicker(true);
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA);
        }
    }

    private void openPhotoPicker(boolean withCamera) {
        CropImageOptions options = new CropImageOptions();
        options.imageSourceIncludeGallery = true;
        options.imageSourceIncludeCamera = withCamera;
        options.aspectRatioX = isSelectingCoverPhoto ? 16 : 1;
        options.aspectRatioY = isSelectingCoverPhoto ? 9 : 1;
        options.cropShape = isSelectingCoverPhoto ? CropImageView.CropShape.RECTANGLE : CropImageView.CropShape.OVAL;
        options.activityTitle = isSelectingCoverPhoto ? "Crop Cover Photo" : "Crop Profile Picture";
        options.guidelines = CropImageView.Guidelines.ON;
        options.fixAspectRatio = true;
        options.outputCompressQuality = 80;
        options.activityMenuIconColor = 0xFFFFFFFF;
        options.allowRotation = true;
        options.allowFlipping = true;
        options.showCropOverlay = true;
        options.showProgressBar = true;
        options.autoZoomEnabled = true;
        cropImageLauncher.launch(new CropImageContractOptions(null, options));
    }

    private void saveProfilePictureToDatabase(Uri imageUri) {
        if (currentUser == null) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);

        try {
            // Read the image from URI
            InputStream inputStream = getContentResolver().openInputStream(imageUri);
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);

            // Compress and resize the image to reduce size
            Bitmap resizedBitmap = resizeBitmap(bitmap, 400, 400);

            // Convert to Base64
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 70, outputStream);
            byte[] imageBytes = outputStream.toByteArray();
            String base64Image = Base64.encodeToString(imageBytes, Base64.DEFAULT);

            // Save to Firebase Realtime Database
            userRef.child("photoBase64").setValue(base64Image)
                .addOnSuccessListener(aVoid -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(ProfileActivity.this, "Profile picture updated successfully", Toast.LENGTH_SHORT).show();

                    // Display the image
                    profileImageView.setImageBitmap(resizedBitmap);
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(ProfileActivity.this, "Failed to update profile picture: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });

            inputStream.close();
            outputStream.close();

        } catch (Exception e) {
            progressBar.setVisibility(View.GONE);
            Toast.makeText(this, "Failed to process image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void saveCoverPhotoToDatabase(Uri imageUri) {
        if (currentUser == null) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);

        try {
            // Read the image from URI
            InputStream inputStream = getContentResolver().openInputStream(imageUri);
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);

            // Compress and resize the image (wider for cover photo)
            Bitmap resizedBitmap = resizeBitmap(bitmap, 800, 400);

            // Convert to Base64
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 70, outputStream);
            byte[] imageBytes = outputStream.toByteArray();
            String base64Image = Base64.encodeToString(imageBytes, Base64.DEFAULT);

            // Save to Firebase Realtime Database
            userRef.child("coverPhotoBase64").setValue(base64Image)
                .addOnSuccessListener(aVoid -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(ProfileActivity.this, "Cover photo updated successfully", Toast.LENGTH_SHORT).show();

                    // Display the image
                    coverPhotoView.setImageBitmap(resizedBitmap);
                    coverPhotoView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(ProfileActivity.this, "Failed to update cover photo: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });

            inputStream.close();
            outputStream.close();

        } catch (Exception e) {
            progressBar.setVisibility(View.GONE);
            Toast.makeText(this, "Failed to process image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private Bitmap resizeBitmap(Bitmap bitmap, int maxWidth, int maxHeight) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        float scaleWidth = ((float) maxWidth) / width;
        float scaleHeight = ((float) maxHeight) / height;
        float scale = Math.min(scaleWidth, scaleHeight);

        int newWidth = Math.round(width * scale);
        int newHeight = Math.round(height * scale);

        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true);
    }
}
