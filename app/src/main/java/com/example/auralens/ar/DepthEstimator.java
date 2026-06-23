package com.example.auralens.ar;

import android.graphics.RectF;
import android.media.Image;
import android.util.Log;

import com.google.ar.core.Frame;
import com.google.ar.core.exceptions.NotYetAvailableException;

import java.nio.ShortBuffer;

public class DepthEstimator {

    private static final String TAG           = "DepthEstimator";
    private static final int    SAMPLE_RADIUS = 4;
    private static final short  INVALID_DEPTH = 0;

    // ── Acquire depth data on the GL thread ───────────────────────────
    // Call this on the GL thread right after frame = arCoreManager.update().
    // Returns a DepthData snapshot, or null if depth not yet available.
    public static class DepthData {
        final short[] pixels;
        final int     width;
        final int     height;
        DepthData(short[] pixels, int width, int height) {
            this.pixels = pixels; this.width = width; this.height = height;
        }
    }

    public DepthData acquireDepthData(Frame frame) {
        if (frame == null) return null;
        try {
            Image img = frame.acquireDepthImage16Bits();
            int w = img.getWidth();
            int h = img.getHeight();
            ShortBuffer buf = img.getPlanes()[0].getBuffer().asShortBuffer();
            short[] pixels = new short[buf.remaining()];
            buf.get(pixels);
            img.close();
            return new DepthData(pixels, w, h);
        } catch (NotYetAvailableException e) {
            return null; // normal at startup
        } catch (Exception e) {
            Log.w(TAG, "acquireDepthData failed: " + e.getMessage());
            return null;
        }
    }

    // ── Sample distance from pre-acquired depth data ──────────────────
    public float getDistanceMetres(DepthData depth, RectF boxInPortraitSpace,
                                   int portraitW, int portraitH) {
        if (depth == null) return -1f;

        // Box centre in portrait space
        float portCx = (boxInPortraitSpace.left + boxInPortraitSpace.right)  / 2f;
        float portCy = (boxInPortraitSpace.top  + boxInPortraitSpace.bottom) / 2f;

        // Depth image is landscape. Reverse 90° CW rotation to get landscape coords.
        // portrait (px, py) → landscape (py, portraitW - px)
        float landCx = portCy;
        float landCy = portraitW - portCx;
        int   landW  = portraitH; // landscape width  = portrait height
        int   landH  = portraitW; // landscape height = portrait width

        // Scale to depth image space
        float sx = (float) depth.width  / landW;
        float sy = (float) depth.height / landH;
        int   dx = Math.round(landCx * sx);
        int   dy = Math.round(landCy * sy);

        return sampleMedian(depth, dx, dy);
    }

    private float sampleMedian(DepthData depth, int cx, int cy) {
        int   count   = 0;
        int[] samples = new int[(2 * SAMPLE_RADIUS + 1) * (2 * SAMPLE_RADIUS + 1)];

        for (int dy = -SAMPLE_RADIUS; dy <= SAMPLE_RADIUS; dy++) {
            for (int dx = -SAMPLE_RADIUS; dx <= SAMPLE_RADIUS; dx++) {
                int px = cx + dx, py = cy + dy;
                if (px < 0 || px >= depth.width || py < 0 || py >= depth.height) continue;
                int mm = Short.toUnsignedInt(depth.pixels[py * depth.width + px]);
                if (mm == 0) continue;
                samples[count++] = mm;
            }
        }

        if (count == 0) return -1f;

        // Insertion sort (fast for small N)
        for (int i = 1; i < count; i++) {
            int key = samples[i], j = i - 1;
            while (j >= 0 && samples[j] > key) { samples[j + 1] = samples[j]; j--; }
            samples[j + 1] = key;
        }

        return samples[count / 2] / 1000f; // mm → metres
    }
}