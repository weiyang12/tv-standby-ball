package com.tv.autostandby;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

/** The only visible UI: a draggable ball with a countdown ring. */
public class FloatingBall extends View {

    public interface Callback {
        void onDrag(int dx, int dy);

        void onDragEnd();

        void onClick();

        void onLongClick();
    }

    private final Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect textBounds = new Rect();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private Callback callback;
    private String label = "--:--";
    private float progress = 1f;

    private float downX;
    private float downY;
    private float lastX;
    private float lastY;
    private boolean moved;
    private boolean longPressed;

    private final Runnable longPress = () -> {
        if (!moved) {
            longPressed = true;
            if (callback != null) {
                callback.onLongClick();
            }
        }
    };

    public FloatingBall(Context context) {
        super(context);
        background.setColor(Color.argb(215, 25, 28, 34));
        track.setColor(Color.argb(70, 255, 255, 255));
        track.setStyle(Paint.Style.STROKE);
        arc.setColor(Color.rgb(68, 138, 255));
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeCap(Paint.Cap.ROUND);
        text.setColor(Color.WHITE);
        text.setTextAlign(Paint.Align.CENTER);
    }

    public void setCallback(Callback callback) {
        this.callback = callback;
    }

    /** Update the countdown text and the remaining-time arc. */
    public void setCountdown(long remainingMillis, int intervalMillis) {
        long seconds = Math.max(0, remainingMillis / 1000L);
        long minutes = seconds / 60L;
        long hours = minutes / 60L;
        if (hours > 0) {
            label = hours + ":" + pad(minutes % 60) + ":" + pad(seconds % 60);
        } else {
            label = pad(minutes) + ":" + pad(seconds % 60);
        }
        progress = intervalMillis <= 0 ? 0f
                : Math.max(0f, Math.min(1f, (float) remainingMillis / intervalMillis));
        invalidate();
    }

    private static String pad(long value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(cx, cy) - 4f;
        if (radius <= 0) {
            return;
        }

        canvas.drawCircle(cx, cy, radius, background);

        float stroke = Math.max(4f, radius * 0.11f);
        track.setStrokeWidth(stroke);
        arc.setStrokeWidth(stroke);
        canvas.drawCircle(cx, cy, radius - stroke, track);
        if (progress > 0.001f) {
            canvas.drawArc(cx - radius + stroke, cy - radius + stroke,
                    cx + radius - stroke, cy + radius - stroke,
                    -90f, 360f * progress, false, arc);
        }

        float size = radius * 0.62f;
        text.setTextSize(size);
        text.getTextBounds(label, 0, label.length(), textBounds);
        float measured = textBounds.right - textBounds.left;
        float maxWidth = radius * 1.55f;
        if (measured > maxWidth) {
            text.setTextSize(size * maxWidth / measured);
            text.getTextBounds(label, 0, label.length(), textBounds);
        }
        canvas.drawText(label, cx, cy - (textBounds.top + textBounds.bottom) / 2f, text);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = event.getRawX();
                downY = lastY = event.getRawY();
                moved = false;
                longPressed = false;
                handler.postDelayed(longPress, 550L);
                return true;

            case MotionEvent.ACTION_MOVE: {
                float x = event.getRawX();
                float y = event.getRawY();
                float dx = x - lastX;
                float dy = y - lastY;
                lastX = x;
                lastY = y;
                if (!moved && Math.hypot(x - downX, y - downY) > 8f) {
                    moved = true;
                    handler.removeCallbacks(longPress);
                }
                if (moved && callback != null) {
                    callback.onDrag((int) dx, (int) dy);
                }
                return true;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPress);
                if (moved && callback != null) {
                    callback.onDragEnd();
                } else if (!moved && !longPressed && callback != null
                        && event.getActionMasked() == MotionEvent.ACTION_UP) {
                    callback.onClick();
                }
                return true;

            default:
                return true;
        }
    }
}
