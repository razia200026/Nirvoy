package com.example.safetyapp.ui;

import android.Manifest;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.canhub.cropper.CropImageContract;
import com.canhub.cropper.CropImageContractOptions;
import com.canhub.cropper.CropImageOptions;
import com.canhub.cropper.CropImageView;
import com.example.safetyapp.R;
import com.example.safetyapp.account.Account;
import com.example.safetyapp.account.UserProfile;
import com.example.safetyapp.helper.PhoneNumbers;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Map;

/** The user's own details, including medical ones to show to a helper. */
public class ProfileFragment extends Fragment {

    private static final String TAG = "ProfileFragment";
    private static final String PHOTO = "photoBase64";
    private static final String[] BLOOD_GROUPS = {"", "A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"};
    private static final int PHOTO_SIZE = 400;

    private final ActivityResultLauncher<CropImageContractOptions> cropper = registerForActivityResult(
            new CropImageContract(), result -> {
                if (result.isSuccessful() && result.getUriContent() != null) savePhoto(result.getUriContent());
            });
    /** The cropper offers the camera, but crashes if it is not allowed. Then only offer the gallery. */
    private final ActivityResultLauncher<String> cameraPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), this::pickPhoto);

    private final ValueEventListener listener = new ValueEventListener() {
        @Override
        public void onDataChange(@NonNull DataSnapshot details) {
            show(details);
        }

        @Override
        public void onCancelled(@NonNull DatabaseError error) {
            // After logging out this is expected.
            if (Account.current() != null) show(R.string.profile_not_loaded);
        }
    };

    /** Each field goes by its place below Users/{uid}. */
    private final SyncedFields fields = new SyncedFields();
    private TextInputLayout mobileField;
    private ShapeableImageView photo;
    private String shownPhoto;
    /** Null if nobody is signed in. */
    private DatabaseReference account;

    public ProfileFragment() {
        super(R.layout.fragment_profile);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        mobileField = view.findViewById(R.id.field_mobile);
        photo = view.findViewById(R.id.img_photo);
        shownPhoto = null;
        fields.add("name", view.findViewById(R.id.et_name));
        fields.add("mobile", view.findViewById(R.id.et_mobile));
        fields.add("address", view.findViewById(R.id.et_address));
        fields.add("medical/bloodGroup", view.findViewById(R.id.et_blood));
        fields.add("medical/allergies", view.findViewById(R.id.et_allergies));
        fields.add("medical/conditions", view.findViewById(R.id.et_conditions));
        fields.add("medical/medicines", view.findViewById(R.id.et_medicines));
        fields.restoreState(savedInstanceState);
        photo.setOnClickListener(v -> askAboutPhoto());
        view.findViewById(R.id.btn_save_profile).setOnClickListener(v -> save());
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        // Not earlier: when Android puts back the chosen group, the list would shrink to just that one.
        ((MaterialAutoCompleteTextView) requireView().findViewById(R.id.et_blood)).setSimpleItems(BLOOD_GROUPS);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        fields.saveState(state);
    }

    @Override
    public void onStart() {
        super.onStart();
        FirebaseUser user = Account.current();
        if (user == null) return;
        ((TextView) requireView().findViewById(R.id.tv_profile_email))
                .setText(user.isAnonymous() ? getString(R.string.profile_guest) : user.getEmail());
        account = Account.data(user.getUid());
        account.addValueEventListener(listener); // The details can also change on another phone.
    }

    @Override
    public void onStop() {
        super.onStop();
        if (account != null) account.removeEventListener(listener);
    }

    private void show(DataSnapshot details) {
        for (String key : fields.keys()) {
            String value = UserProfile.valueOf(details, key);
            FirebaseUser user = Account.current();
            if (key.equals("name") && value.isEmpty() && user != null) {
                value = UserProfile.real(user.getDisplayName()); // From Google. An SOS uses it as well.
            }
            fields.onStored(key, value);
        }
        showPhoto(UserProfile.valueOf(details, PHOTO));
    }

    private void save() {
        String typedMobile = fields.textOf("mobile");
        String mobile = typedMobile.isEmpty() ? "" : PhoneNumbers.normalize(requireContext(), typedMobile);
        mobileField.setError(mobile == null ? getString(R.string.contact_bad_number) : null);
        if (mobile == null) {
            mobileField.requestFocus();
            return;
        }
        fields.setText("mobile", mobile);
        write(fields.changes());
        show(R.string.saved);
    }

    /** Without internet the changes are kept, and sent later. So only a refusal is worth a message. */
    private void write(Map<String, Object> changes) {
        if (account == null) return;
        Context app = requireContext().getApplicationContext();
        String failure = getString(R.string.saved_on_phone_only);
        account.updateChildren(changes)
                .addOnFailureListener(e -> Toast.makeText(app, failure, Toast.LENGTH_LONG).show());
    }

    private void askAboutPhoto() {
        if (shownPhoto == null || shownPhoto.isEmpty()) {
            cameraPermission.launch(Manifest.permission.CAMERA);
            return;
        }
        ChoiceDialog.show(requireContext(), R.string.profile_photo_title,
                new int[]{R.drawable.icon_camera, R.drawable.icon_delete},
                new int[]{R.string.profile_photo, R.string.profile_photo_remove}, which -> {
                    if (which == 0) cameraPermission.launch(Manifest.permission.CAMERA);
                    else write(Collections.singletonMap(PHOTO, null));
                });
    }

    private void pickPhoto(boolean withCamera) {
        CropImageOptions options = new CropImageOptions();
        options.imageSourceIncludeGallery = true;
        options.imageSourceIncludeCamera = withCamera;
        options.cropShape = CropImageView.CropShape.OVAL;
        options.guidelines = CropImageView.Guidelines.ON;
        options.fixAspectRatio = true;
        options.outputRequestWidth = PHOTO_SIZE;
        options.outputRequestHeight = PHOTO_SIZE;
        options.activityTitle = getString(R.string.profile_photo);
        cropper.launch(new CropImageContractOptions(null, options));
    }

    private void savePhoto(Uri cropped) {
        try (InputStream in = requireContext().getContentResolver().openInputStream(cropped)) {
            Bitmap image = BitmapFactory.decodeStream(in);
            if (image == null) throw new IOException("Not an image");
            float scale = Math.min(1, PHOTO_SIZE / (float) Math.max(image.getWidth(), image.getHeight()));
            Bitmap small = Bitmap.createScaledBitmap(image, Math.round(image.getWidth() * scale),
                    Math.round(image.getHeight() * scale), true);
            ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
            small.compress(Bitmap.CompressFormat.JPEG, 70, jpeg);
            // Shown by the listener, like any other change.
            write(Collections.singletonMap(PHOTO, Base64.encodeToString(jpeg.toByteArray(), Base64.DEFAULT)));
        } catch (IOException e) {
            Log.e(TAG, "Photo not used", e);
            show(R.string.profile_photo_failed);
        }
    }

    private void showPhoto(String encoded) {
        if (encoded.equals(shownPhoto)) return;
        shownPhoto = encoded;
        Bitmap image = decode(encoded);
        int padding = image != null ? 0 : getResources().getDimensionPixelSize(R.dimen.photo_padding);
        photo.setContentPadding(padding, padding, padding, padding);
        if (image != null) photo.setImageBitmap(image);
        else photo.setImageResource(R.drawable.icon_person);
        photo.setImageTintList(image != null ? null : ColorStateList.valueOf(
                MaterialColors.getColor(photo, com.google.android.material.R.attr.colorOnPrimaryContainer)));
    }

    /** @return null if there is no photo, or none that can be shown */
    @Nullable
    private static Bitmap decode(String encoded) {
        try {
            byte[] image = Base64.decode(encoded, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(image, 0, image.length);
        } catch (IllegalArgumentException e) {
            Log.w(TAG, "The stored photo is unreadable", e);
            return null;
        }
    }

    private void show(int message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
    }
}
