

package com.example.auralens.utils;
import androidx.camera.core.ExperimentalGetImage;

import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.media.Image;

import androidx.camera.core.ImageProxy;

import java.nio.ByteBuffer;

/**
 * Utility class for image processing
 * Handles RGBA format from CameraX
 */

public class ImageUtils {

    /**
     * Convert ImageProxy to Bitmap
     * Handles RGBA_8888 format from CameraX
     */   @ExperimentalGetImage
    public static Bitmap imageProxyToBitmap(ImageProxy imageProxy) {
        Image image = imageProxy.getImage();
        if (image == null) {
            return null;
        }

        // For RGBA format, we only have 1 plane
        Image.Plane[] planes = image.getPlanes();
        if (planes.length == 0) {
            return null;
        }

        ByteBuffer buffer = planes[0].getBuffer();
        int pixelStride = planes[0].getPixelStride();
        int rowStride = planes[0].getRowStride();
        int rowPadding = rowStride - pixelStride * image.getWidth();

        // Create bitmap
        int width = image.getWidth();
        int height = image.getHeight();
        Bitmap bitmap = Bitmap.createBitmap(
                width + rowPadding / pixelStride,
                height,
                Bitmap.Config.ARGB_8888
        );

        bitmap.copyPixelsFromBuffer(buffer);

        // Crop if needed (remove padding)
        if (rowPadding != 0) {
            bitmap = Bitmap.createBitmap(bitmap, 0, 0, width, height);
        }

        return bitmap;
    }

    /**
     * Rotate bitmap by specified degrees
     */
    public static Bitmap rotateBitmap(Bitmap bitmap, int rotationDegrees) {
        if (bitmap == null || rotationDegrees == 0) {
            return bitmap;
        }

        Matrix matrix = new Matrix();
        matrix.postRotate(rotationDegrees);

        return Bitmap.createBitmap(bitmap, 0, 0,
                bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }

    /**
     * Resize bitmap to target size while maintaining aspect ratio
     */
    public static Bitmap resizeBitmap(Bitmap bitmap, int targetWidth, int targetHeight) {
        if (bitmap == null) {
            return null;
        }
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true);
    }

    /**
     * Crop bitmap to center square
     */
    public static Bitmap cropCenterSquare(Bitmap bitmap) {
        if (bitmap == null) {
            return null;
        }

        int dimension = Math.min(bitmap.getWidth(), bitmap.getHeight());
        int x = (bitmap.getWidth() - dimension) / 2;
        int y = (bitmap.getHeight() - dimension) / 2;

        return Bitmap.createBitmap(bitmap, x, y, dimension, dimension);
    }
}