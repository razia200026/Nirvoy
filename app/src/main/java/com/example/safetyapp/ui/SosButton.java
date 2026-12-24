package com.example.safetyapp.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.Build;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.ColorUtils;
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
    /** While an SOS runs, a ring leaves the button this often. */
    private static final long PULSE_MS = 2_400;
    /** The parts of the button, compared to the whole view. */
    private static final float DISC = 0.70f;
    private static final float INNER_HALO = 0.85f;

    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String text;
    // Timed by the clock and not by an animation: with animations switched off in Android's
    // accessibility settings, an animation would end at once and send an SOS on every tap.
    private final Runnable holdDone = this::onHoldDone;
    private Runnable onHold;
    private long heldSince;
    private boolean active;

    public SosButton(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        text = context.getString(R.string.sos);
        int red = ContextCompat.getColor(context, R.color.sos);
        halo.setColor(red);
        ring.setColor(red);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(7 * getResources().getDisplayMetrics().density);
        ring.setStrokeCap(Paint.Cap.ROUND);
        label.setColor(ContextCompat.getColor(context, R.color.on_sos));
        label.setTextAlign(Paint.Align.CENTER);
        label.setTypeface(ResourcesCompat.getFont(context, R.font.figtree_bold));
        label.setLetterSpacing(0.04f);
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
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        if (width == 0) return;
        float center = width / 2f;
        float radius = center * DISC;
        int dark = ContextCompat.getColor(getContext(), R.color.sos_dark);
        // Light from above, and a soft shadow below: the button looks like one that can be pressed.
        disc.setShader(new RadialGradient(center, center - radius * 0.9f, radius * 2,
                new int[]{ContextCompat.getColor(getContext(), R.color.sos_light), halo.getColor() | 0xFF000000, dark},
                new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
        shadow.setShader(new RadialGradient(center, center + radius * 0.10f, radius * 1.16f,
                new int[]{ColorUtils.setAlphaComponent(dark, 130), ColorUtils.setAlphaComponent(dark, 110),
                        ColorUtils.setAlphaComponent(dark, 0)},
                new float[]{0, 0.82f, 1}, Shader.TileMode.CLAMP));
        label.setTextSize(radius * 0.62f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float center = getWidth() / 2f;
        float held = heldSince == 0 ? 0
                : Math.min(1, (SystemClock.uptimeMillis() - heldSince - TAP_MS) / (float) (HOLD_MS - TAP_MS));

        halo.setAlpha(22);
        canvas.drawCircle(center, center, center, halo);
        halo.setAlpha(34);
        canvas.drawCircle(center, center, center * INNER_HALO, halo);
        if (active) drawPulse(canvas, center);

        float radius = center * DISC * (isPressed() ? 0.96f : 1);
        canvas.drawCircle(center, center + radius * 0.10f, radius * 1.16f, shadow);
        canvas.drawCircle(center, center, radius, disc);
        canvas.drawText(text, center, center - (label.ascent() + label.descent()) / 2, label);

        if (held > 0) {
            float outer = center - ring.getStrokeWidth() / 2;
            canvas.drawArc(center - outer, center - outer, center + outer, center + outer, -90, 360 * held, false, ring);
        }
        if (heldSince != 0) postInvalidateOnAnimation();
    }

    /** A ring that grows out of the button and fades. */
    private void drawPulse(Canvas canvas, float center) {
        boolean isAnimated = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled();
        float progress = isAnimated ? SystemClock.uptimeMillis() % PULSE_MS / (float) PULSE_MS : 0.5f;
        float outer = center - ring.getStrokeWidth() / 2;
        ring.setAlpha(Math.round(200 * (1 - progress)));
        canvas.drawCircle(center, center, center * DISC + (outer - center * DISC) * progress, ring);
        ring.setAlpha(255);
        if (isAnimated) postInvalidateOnAnimation();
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
