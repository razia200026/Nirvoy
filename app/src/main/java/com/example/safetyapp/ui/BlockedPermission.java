package com.example.safetyapp.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

import com.example.safetyapp.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** For a permission that Android no longer asks for. Then only the page about the app helps. */
final class BlockedPermission {

    private BlockedPermission() {
    }

    /** @param title what the permission is called there */
    static void explain(Context context, String title) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.setup_blocked)
                .setMessage(context.getString(R.string.setup_blocked_steps, title))
                .setPositiveButton(R.string.setup_open_app_info, (dialog, which) -> openAppInfo(context))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    static void openAppInfo(Context context) {
        context.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.getPackageName(), null)));
    }
}
