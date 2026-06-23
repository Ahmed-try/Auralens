package com.example.auralens.ar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * ARRenderer – A lightweight Canvas-based directional arrow overlay.
 *
 * Placed on top of the GLSurfaceView in activity_navigation.xml.
 * Call setArrowAngle(degrees) to rotate the arrow toward the next waypoint.
 * Call setDistanceText(text) to update the distance label inside the arrow.
 * Call setVisible(boolean) to show/hide.
 */
public class ARRenderer extends View {

    private Paint arrowPaint;
    private Paint glowPaint;
    private Paint textPaint;
    private Paint circlePaint;

    private float arrowAngleDeg = 0f;   // 0 = straight up / forward
    private String distanceLabel = "";
    private boolean arrowVisible = false;

    public ARRenderer(Context context) {
        super(context);
        init();
    }

    public ARRenderer(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public ARRenderer(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        // Outer glow / shadow
        glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        glowPaint.setColor(Color.parseColor("#4400CCFF"));
        glowPaint.setStyle(Paint.Style.FILL);
        glowPaint.setShadowLayer(30f, 0f, 0f, Color.parseColor("#8800CCFF"));

        // Arrow fill
        arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        arrowPaint.setColor(Color.parseColor("#00CCFF"));
        arrowPaint.setStyle(Paint.Style.FILL);
        arrowPaint.setShadowLayer(12f, 0f, 4f, Color.parseColor("#CC00AAFF"));

        // Background circle
        circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        circlePaint.setColor(Color.parseColor("#CC000000"));
        circlePaint.setStyle(Paint.Style.FILL);

        // Distance text
        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(38f);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);

        setLayerType(LAYER_TYPE_SOFTWARE, null); // needed for shadow layer
    }

    // ─── Public API ─────────────────────────────────────────────────

    /** Angle in degrees: 0 = forward, 90 = turn right, -90 = turn left */
    public void setArrowAngle(float degrees) {
        this.arrowAngleDeg = degrees;
        invalidate();
    }

    public void setDistanceText(String label) {
        this.distanceLabel = label;
        invalidate();
    }

    public void setArrowVisible(boolean visible) {
        this.arrowVisible = visible;
        invalidate();
    }

    // ─── Drawing ─────────────────────────────────────────────────────

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!arrowVisible) return;

        int cx = getWidth()  / 2;
        int cy = getHeight() / 2;
        float radius = Math.min(getWidth(), getHeight()) * 0.28f;

        // Background circle
        canvas.drawCircle(cx, cy, radius + 10, circlePaint);

        // Rotate canvas for arrow direction
        canvas.save();
        canvas.rotate(arrowAngleDeg, cx, cy);

        // Draw arrow
        Path arrow = buildArrowPath(cx, cy, radius);
        canvas.drawPath(arrow, glowPaint);
        canvas.drawPath(arrow, arrowPaint);

        canvas.restore();

        // Distance label (not rotated)
        if (!distanceLabel.isEmpty()) {
            canvas.drawText(distanceLabel, cx, cy + radius + 56, textPaint);
        }
    }

    /**
     * Builds a upward-pointing arrow centered on (cx, cy) with given radius.
     */
    private Path buildArrowPath(float cx, float cy, float r) {
        Path p = new Path();

        float tipY    = cy - r * 0.85f;   // arrowhead tip
        float midY    = cy - r * 0.10f;   // transition point head→shaft
        float baseY   = cy + r * 0.75f;   // bottom of shaft
        float headHW  = r * 0.55f;        // half-width of arrowhead
        float shaftHW = r * 0.22f;        // half-width of shaft

        p.moveTo(cx,              tipY);
        p.lineTo(cx + headHW,     midY);
        p.lineTo(cx + shaftHW,    midY);
        p.lineTo(cx + shaftHW,    baseY);
        p.lineTo(cx - shaftHW,    baseY);
        p.lineTo(cx - shaftHW,    midY);
        p.lineTo(cx - headHW,     midY);
        p.close();

        return p;
    }
}