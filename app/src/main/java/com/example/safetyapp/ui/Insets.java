package com.example.safetyapp.ui;

import android.view.View;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsCompat.Type;

/** Android draws apps behind its own bars. This keeps the content clear of them. */
public final class Insets {

    private Insets() {
    }

    /** Adds room for the status and navigation bar, a camera cut-out and the keyboard. */
    public static void pad(View view) {
        int left = view.getPaddingLeft();
        int top = view.getPaddingTop();
        int right = view.getPaddingRight();
        int bottom = view.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            androidx.core.graphics.Insets used =
                    insets.getInsets(Type.systemBars() | Type.displayCutout() | Type.ime());
            v.setPadding(left + used.left, top + used.top, right + used.right, bottom + used.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }
}
