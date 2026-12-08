package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

import java.util.Calendar;

/**
 * clock_flip: a large HH:MM:SS flip clock for the screensaver, readable from the sofa. Six digit cards and two colons;
 * a changing digit flips like a mechanical clock: the old top half falls, then the new bottom half closes. OtakuTV draws
 * the cards as glass (a translucent white over the screensaver's picture, lit along the top) instead of solid grey.
 * The view redraws only while a card is flipping. Ported from Mibox-Glass-TV (MIT, (c) 2026 Putut Januarto).
 */
public class FlipClockView extends View {

    private static final long FLIP_MS = 520L;
    private static final int CARD = 0x38FFFFFF;
    private static final int CARD_SHADE = 0x24FFFFFF;
    private static final int DIGIT = 0xFFF7F7F9;
    private static final int HINGE = 0x66000000;
    private static final int COLON = 0xCCFFFFFF;
    private static final int RIM = 0x66FFFFFF;

    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint digitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hingePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint colonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Camera camera = new Camera();
    private final Matrix matrix = new Matrix();
    private final RectF card = new RectF();
    private final Rect bounds = new Rect();

    private final char[] shown = new char[6];
    private final char[] previous = new char[6];
    private final long[] flipStart = new long[6];

    private float digitW = 200f, digitH = 290f, gapIn, gapColon, colonW, radius;
    private boolean running;

    private final Runnable second = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            updateTime(true);
            postDelayed(this, 1000L - (System.currentTimeMillis() % 1000L));   // on the next second's change
        }
    };

    public FlipClockView(Context context) {
        super(context);
        Typeface face;
        try {
            face = context.getResources().getFont(R.font.inter);
        } catch (RuntimeException e) {
            face = Typeface.DEFAULT_BOLD;
        }
        digitPaint.setTypeface(face);
        digitPaint.setFontVariationSettings("'wght' 600");
        digitPaint.setColor(DIGIT);
        digitPaint.setTextAlign(Paint.Align.CENTER);
        digitPaint.setShadowLayer(8f, 0f, 2f, 0x66000000);
        hingePaint.setColor(HINGE);
        colonPaint.setColor(COLON);
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setColor(RIM);
        updateTime(false);
    }

    /** Width of one digit card in pixels; every other size follows it. */
    public void setDigitWidth(float w) {
        digitW = w;
        digitH = w * 1.45f;
        gapIn = w * 0.07f;
        gapColon = w * 0.10f;
        colonW = w * 0.22f;
        radius = w * 0.09f;
        digitPaint.setTextSize(digitH * 0.80f);
        hingePaint.setStrokeWidth(Math.max(2f, digitH * 0.012f));
        rimPaint.setStrokeWidth(Math.max(1.5f, w * 0.008f));
        requestLayout();
        invalidate();
    }

    /** Total width for card width {@code w}: 6 cards, 3 gaps inside the pairs, 2 colons. */
    public static float widthFor(float w) {
        return 6f * w + 3f * (w * 0.07f) + 2f * (w * 0.22f + 2f * w * 0.10f);
    }

    public void start() {
        if (running) return;
        running = true;
        updateTime(false);
        removeCallbacks(second);
        postDelayed(second, 1000L - (System.currentTimeMillis() % 1000L));
    }

    public void stop() {
        running = false;
        removeCallbacks(second);
    }

    private void updateTime(boolean animate) {
        Calendar c = Calendar.getInstance();
        String s = String.format(java.util.Locale.ROOT, "%02d%02d%02d",
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND));
        long now = SystemClock.uptimeMillis();
        for (int i = 0; i < 6; i++) {
            char ch = s.charAt(i);
            if (shown[i] == ch) continue;
            previous[i] = shown[i] == 0 ? ch : shown[i];
            shown[i] = ch;
            flipStart[i] = animate ? now : 0L;
        }
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(Math.round(widthFor(digitW)), Math.round(digitH));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        boolean animating = false;
        float x = 0f;
        for (int i = 0; i < 6; i++) {
            float p = flipStart[i] == 0L ? 1f : Math.min(1f, (now - flipStart[i]) / (float) FLIP_MS);
            if (p < 1f) animating = true;
            drawDigit(canvas, x, i, ease(p));
            x += digitW;
            if (i == 1 || i == 3) {
                float r = colonW * 0.36f, cx = x + gapColon + colonW / 2f;
                canvas.drawCircle(cx, digitH * 0.33f, r, colonPaint);
                canvas.drawCircle(cx, digitH * 0.67f, r, colonPaint);
                x += gapColon * 2f + colonW;
            } else if (i % 2 == 0) {
                x += gapIn;
            }
        }
        if (animating) postInvalidateOnAnimation();
    }

    private static float ease(float p) {
        return p < 0.5f ? 2f * p * p : 1f - (float) Math.pow(-2f * p + 2f, 2) / 2f;
    }

    private void drawDigit(Canvas canvas, float x, int i, float p) {
        float mid = digitH / 2f;
        String now = String.valueOf(shown[i]);
        String old = String.valueOf(previous[i] == 0 ? shown[i] : previous[i]);
        if (p >= 1f) {
            half(canvas, x, now, true, CARD);
            half(canvas, x, now, false, CARD_SHADE);
        } else {
            // Behind: the new digit's top half, the old digit's bottom half.
            half(canvas, x, now, true, CARD);
            half(canvas, x, old, false, CARD_SHADE);
            // The flap turning on the middle hinge: the old top falls forward, then the new bottom closes.
            canvas.save();
            boolean top = p < 0.5f;
            float angle = top ? -180f * p : 180f * (1f - p);
            camera.save();
            camera.setLocation(0f, 0f, -digitH * 0.06f);
            camera.rotateX(angle);
            camera.getMatrix(matrix);
            camera.restore();
            float cx = x + digitW / 2f;
            matrix.preTranslate(-cx, -mid);
            matrix.postTranslate(cx, mid);
            canvas.concat(matrix);
            half(canvas, x, top ? old : now, top, top ? CARD : CARD_SHADE);
            canvas.restore();
        }
        card.set(x, 0f, x + digitW, digitH);
        canvas.drawRoundRect(card, radius, radius, rimPaint);
        canvas.drawLine(x, mid, x + digitW, mid, hingePaint);
    }

    /** The top or bottom half of one card with its digit. */
    private void half(Canvas canvas, float x, String digit, boolean top, int color) {
        float mid = digitH / 2f;
        canvas.save();
        if (top) canvas.clipRect(x, 0f, x + digitW, mid);
        else canvas.clipRect(x, mid, x + digitW, digitH);
        cardPaint.setColor(color);
        card.set(x, 0f, x + digitW, digitH);
        canvas.drawRoundRect(card, radius, radius, cardPaint);
        digitPaint.getTextBounds("0", 0, 1, bounds);
        canvas.drawText(digit, x + digitW / 2f, mid - bounds.exactCenterY(), digitPaint);
        canvas.restore();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }
}
