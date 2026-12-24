package com.example.safetyapp.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;

/** Tells when the usual layout does not fit: a phone on its side, a split screen, a small phone or large text. */
public final class WindowSize {

    private WindowSize() {
    }

    /** Too low to have everything in sight. What matters most then goes first. */
    public static boolean isLow(Context context) {
        return context.getResources().getConfiguration().screenHeightDp < 480;
    }

    /** @param dp the width that is needed with text of the normal size. Larger text needs more. */
    public static boolean isNarrowerThan(int dp, Context context) {
        Configuration window = context.getResources().getConfiguration();
        return window.screenWidthDp < dp * window.fontScale;
    }

    /** At the end of a row, a button takes room from the texts. In a narrow window it moves below them. */
    static void stackIfNarrow(View button, int texts) {
        if (!isNarrowerThan(380, button.getContext())) return;
        ViewGroup row = (ViewGroup) button.getParent();
        row.removeView(button);
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) button.getLayoutParams();
        params.setMarginStart(0);
        params.topMargin = Math.round(4 * button.getResources().getDisplayMetrics().density);
        ((ViewGroup) row.findViewById(texts)).addView(button);
    }
}
