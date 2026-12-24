package com.example.safetyapp.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat;

import com.example.safetyapp.R;

/**
 * The SOS button. A tap is a normal click. Holding it until the ring is full is reported
 * separately, for an SOS that should not wait for the countdown.
 */
public class SosButton extends View {

    private static final long HOLD_MS = 2_000;
    /** Shorter touches show no ring, so that it does not flicker on a tap. */
    private static final long TAP_MS = 200;

    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String text;
    private final float ringWidth;
    // Timed by the clock and not by an animation: with animations switched off in Android's
    // accessibility settings, an animation would end at once and send an SOS on every tap.
    private final Runnable holdDone = this::onHoldDone;
    private Runnable onHold;
    private long heldSince;
    private boolean active;

    public SosButton(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        text = context.getString(R.string.sos);
        ringWidth = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 8, getResources().getDisplayMetrics());
        int red = ContextCompat.getColor(context, R.color.sos);
        disc.setColor(red);
        halo.setColor(red);
        halo.setAlpha(40);
        ring.setColor(red);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(ringWidth);
        ring.setStrokeCap(Paint.Cap.ROUND);
        label.setColor(ContextCompat.getColor(context, R.color.on_sos));
        label.setTextAlign(Paint.Align.CENTER);
        label.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        label.setLetterSpacing(0.05f);
        setClickable(true);
        setFocusable(true);
        setContentDescription(context.getString(R.string.sos_button_description));
        ViewCompat.replaceAccessibilityAction(this, AccessibilityActionCompat.ACTION_LONG_CLICK,
                context.getString(R.string.sos_button_hold), (view, arguments) -> {
                    onHoldDone();
                    return true;
                });
    }

    public void setOnHoldListener(Runnable listener) {
        onHold = listener;
    }

    /** While an SOS runs, holding has no meaning: a touch only opens it. */
    public void setActive(boolean isActive) {
        active = isActive;
        invalidate();
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return "android.widget.Button";
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int size = Math.min(getDefaultSize(getSuggestedMinimumWidth(), widthSpec),
                getDefaultSize(getSuggestedMinimumHeight(), heightSpec));
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float center = getWidth() / 2f;
        float outer = center - ringWidth / 2;
        canvas.drawCircle(center, center, center, halo);
        float progress = active ? 1 : heldSince == 0 ? 0
                : (SystemClock.uptimeMillis() - heldSince - TAP_MS) / (float) (HOLD_MS - TAP_MS);
        if (progress > 0) {
            canvas.drawArc(center - outer, center - outer, center + outer, center + outer,
                    -90, 360 * Math.min(1, progress), false, ring);
        }
        float radius = center - 2.5f * ringWidth;
        canvas.drawCircle(center, center, isPressed() ? radius * 0.96f : radius, disc);
        label.setTextSize(radius * 0.6f);
        canvas.drawText(text, center, center - (label.ascent() + label.descent()) / 2, label);
        if (heldSince != 0) postInvalidateOnAnimation();
    }

    @SuppressLint("ClickableViewAccessibility") // A tap does call performClick(), below.
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true); // Do not scroll away under the finger.
                setPressed(true);
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if (!active) {
                    heldSince = SystemClock.uptimeMillis();
                    postDelayed(holdDone, HOLD_MS);
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (isPressed() && isOutside(event)) release();
                return true;
            case MotionEvent.ACTION_UP:
                boolean isTap = isPressed();
                release();
                if (isTap) performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                release();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        release();
    }

    private boolean isOutside(MotionEvent event) {
        return event.getX() < 0 || event.getY() < 0 || event.getX() > getWidth() || event.getY() > getHeight();
    }

    private void release() {
        removeCallbacks(holdDone);
        heldSince = 0;
        setPressed(false);
        invalidate();
    }

    private void onHoldDone() {
        release(); // So that lifting the finger is not a tap as well.
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        if (onHold != null) onHold.run();
    }
}
