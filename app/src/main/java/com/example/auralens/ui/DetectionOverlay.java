package com.example.auralens.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import com.example.auralens.detection.MobileNetDetector;

import java.util.ArrayList;
import java.util.List;

/**
 * DetectionOverlay — UPDATED
 *
 * Changes from original:
 *   • Box colour changes with distance:
 *       < 1.0 m  → RED   (danger — obstacle very close)
 *       1.0–2.5 m → YELLOW (caution)
 *       > 2.5 m  → GREEN  (safe)
 *       no depth → BLUE  (depth unavailable)
 *   • Label now shows "Chair  1.2m" — label + distance on same badge
 *   • Distance badge drawn below the box for readability
 */
public class DetectionOverlay extends View {

    private List<MobileNetDetector.Detection> detections = new ArrayList<>();
    private float scaleX = 1f;
    private float scaleY = 1f;

    // ── Paints ────────────────────────────────────────────────────────
    private final Paint boxPaintRed    = makeBoxPaint(Color.rgb(255, 82,  82));
    private final Paint boxPaintYellow = makeBoxPaint(Color.rgb(255, 215, 0));
    private final Paint boxPaintGreen  = makeBoxPaint(Color.rgb(105, 240, 174));
    private final Paint boxPaintBlue   = makeBoxPaint(Color.rgb(79,  195, 247));

    private final Paint textPaint;
    private final Paint badgePaintRed;
    private final Paint badgePaintYellow;
    private final Paint badgePaintGreen;
    private final Paint badgePaintBlue;

    // ── Constructors ──────────────────────────────────────────────────
    public DetectionOverlay(Context context) {
        super(context); init();
    }
    public DetectionOverlay(Context context, AttributeSet attrs) {
        super(context, attrs); init();
    }

    private void init() { /* paints already initialised inline above */ }

    {
        textPaint = new Paint();
        textPaint.setTextSize(38f);
        textPaint.setColor(Color.WHITE);
        textPaint.setStyle(Paint.Style.FILL);
        textPaint.setAntiAlias(true);
        textPaint.setFakeBoldText(true);
        textPaint.setShadowLayer(3f, 1f, 1f, Color.BLACK);

        badgePaintRed    = makeBadgePaint(Color.argb(210, 200,  0,  0));
        badgePaintYellow = makeBadgePaint(Color.argb(210, 180, 140,  0));
        badgePaintGreen  = makeBadgePaint(Color.argb(210,  20, 120,  60));
        badgePaintBlue   = makeBadgePaint(Color.argb(210,  20,  80, 160));
    }

    // ── Public API ────────────────────────────────────────────────────
    public void setDetections(List<MobileNetDetector.Detection> detections,
                              int imageWidth, int imageHeight) {
        this.detections = new ArrayList<>(detections);
        if (imageWidth > 0 && imageHeight > 0) {
            scaleX = (float) getWidth()  / imageWidth;
            scaleY = (float) getHeight() / imageHeight;
        }
        invalidate();
    }

    public void clear() {
        detections.clear();
        invalidate();
    }

    // ── Drawing ───────────────────────────────────────────────────────
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (detections.isEmpty()) return;

        for (MobileNetDetector.Detection d : detections) {
            drawDetection(canvas, d);
        }
    }

    private void drawDetection(Canvas canvas, MobileNetDetector.Detection d) {
        RectF box = d.getBoundingBox();
        float dist = d.getDistanceMeters();

        // Scale bounding box to view coordinates
        RectF scaled = new RectF(
            box.left   * scaleX,
            box.top    * scaleY,
            box.right  * scaleX,
            box.bottom * scaleY
        );

        // Choose colours based on distance
        Paint boxPaint;
        Paint badgePaint;
        if (dist < 0) {
            boxPaint  = boxPaintBlue;
            badgePaint = badgePaintBlue;
        } else if (dist < 1.0f) {
            boxPaint  = boxPaintRed;
            badgePaint = badgePaintRed;
        } else if (dist < 2.5f) {
            boxPaint  = boxPaintYellow;
            badgePaint = badgePaintYellow;
        } else {
            boxPaint  = boxPaintGreen;
            badgePaint = badgePaintGreen;
        }

        // Draw bounding box
        canvas.drawRoundRect(scaled, 8f, 8f, boxPaint);

        // Build label: "Chair  1.2m"
        String distLabel = d.getDistanceLabel();
        String label = distLabel.isEmpty()
            ? d.getLabel()
            : d.getLabel() + "   " + distLabel;

        // Measure text
        float textW  = textPaint.measureText(label);
        float textH  = textPaint.getTextSize();
        float padH   = 10f;
        float padW   = 14f;
        float badgeH = textH + padH * 2;
        float badgeW = textW + padW * 2;

        // Position badge above the box (or below if at top of screen)
        float badgeTop, badgeBottom;
        if (scaled.top > badgeH + 4f) {
            badgeBottom = scaled.top - 4f;
            badgeTop    = badgeBottom - badgeH;
        } else {
            badgeTop    = scaled.bottom + 4f;
            badgeBottom = badgeTop + badgeH;
        }
        float badgeLeft  = scaled.left;
        float badgeRight = badgeLeft + badgeW;

        // Keep badge within view bounds
        if (badgeRight > getWidth()) {
            badgeLeft  = getWidth()  - badgeW;
            badgeRight = getWidth();
        }

        // Draw badge background
        RectF badge = new RectF(badgeLeft, badgeTop, badgeRight, badgeBottom);
        canvas.drawRoundRect(badge, 6f, 6f, badgePaint);

        // Draw label text
        canvas.drawText(label,
            badgeLeft + padW,
            badgeBottom - padH,
            textPaint);

        // If distance is very close, draw pulsing inner highlight
        if (dist >= 0 && dist < 0.8f) {
            Paint warn = new Paint(boxPaint);
            warn.setStrokeWidth(6f);
            warn.setAlpha(180);
            canvas.drawRoundRect(new RectF(
                scaled.left  + 4, scaled.top    + 4,
                scaled.right - 4, scaled.bottom - 4),
                6f, 6f, warn);
        }
    }

    // ── Paint factories ───────────────────────────────────────────────
    private static Paint makeBoxPaint(int color) {
        Paint p = new Paint();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5f);
        p.setColor(color);
        p.setAntiAlias(true);
        return p;
    }

    private static Paint makeBadgePaint(int color) {
        Paint p = new Paint();
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setAntiAlias(true);
        return p;
    }
}
