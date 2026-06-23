package com.example.auralens.detection;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.util.Log;

import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.support.common.FileUtil;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MobileNetDetector {
    private static final String TAG = "MobileNetDetector";
    private static final String MODEL_FILE = "mobilenet_v3.tflite";
    private static final String LABELS_FILE = "labels.txt";
    private static final int INPUT_SIZE = 300;
    private static final int NUM_DETECTIONS = 10;
    private static final float CONFIDENCE_THRESHOLD = 0.50f;

    private Interpreter interpreter;
    private List<String> labels;
    private int numThreads = 2;
    private boolean isQuantized = true;

    private float[][][] outputLocations;
    private float[][] outputClasses;
    private float[][] outputScores;
    private float[] numDetectionsArray;

    public MobileNetDetector(Context context) throws IOException { this(context, 2); }

    public MobileNetDetector(Context context, int numThreads) throws IOException {
        this.numThreads = numThreads;
        MappedByteBuffer modelFile = FileUtil.loadMappedFile(context, MODEL_FILE);
        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(numThreads);
        interpreter = new Interpreter(modelFile, options);
        int inputType = interpreter.getInputTensor(0).dataType().byteSize();
        isQuantized = (inputType == 1);
        labels = loadLabels(context);
        outputLocations = new float[1][NUM_DETECTIONS][4];
        outputClasses = new float[1][NUM_DETECTIONS];
        outputScores = new float[1][NUM_DETECTIONS];
        numDetectionsArray = new float[1];
        Log.d(TAG, "MobileNetV3 initialized! quantized=" + isQuantized + " labels=" + labels.size());
    }

    private List<String> loadLabels(Context context) throws IOException {
        List<String> list = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(context.getAssets().open(LABELS_FILE)))) {
            String line;
            while ((line = r.readLine()) != null) list.add(line.trim());
        }
        return list;
    }

    public List<Detection> detect(Bitmap bitmap) {
        if (interpreter == null) return new ArrayList<>();
        ByteBuffer input = isQuantized ? preprocessImageQuantized(bitmap) : preprocessImageFloat(bitmap);
        Object[] inputs = {input};
        Map<Integer, Object> outputs = new HashMap<>();
        outputs.put(0, outputLocations);
        outputs.put(1, outputClasses);
        outputs.put(2, outputScores);
        outputs.put(3, numDetectionsArray);
        try {
            interpreter.runForMultipleInputsOutputs(inputs, outputs);
        } catch (Exception e) {
            Log.e(TAG, "Inference error", e);
            return new ArrayList<>();
        }
        return postProcess(bitmap.getWidth(), bitmap.getHeight());
    }

    private ByteBuffer preprocessImageQuantized(Bitmap bitmap) {
        Bitmap resized = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true);
        ByteBuffer buffer = ByteBuffer.allocateDirect(INPUT_SIZE * INPUT_SIZE * 3);
        buffer.order(ByteOrder.nativeOrder());
        int[] pixels = new int[INPUT_SIZE * INPUT_SIZE];
        resized.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);
        for (int pixel : pixels) {
            buffer.put((byte) ((pixel >> 16) & 0xFF));
            buffer.put((byte) ((pixel >> 8)  & 0xFF));
            buffer.put((byte) (pixel         & 0xFF));
        }
        return buffer;
    }

    private ByteBuffer preprocessImageFloat(Bitmap bitmap) {
        Bitmap resized = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true);
        ByteBuffer buffer = ByteBuffer.allocateDirect(4 * INPUT_SIZE * INPUT_SIZE * 3);
        buffer.order(ByteOrder.nativeOrder());
        int[] pixels = new int[INPUT_SIZE * INPUT_SIZE];
        resized.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);
        for (int pixel : pixels) {
            buffer.putFloat(((pixel >> 16) & 0xFF) / 255.0f);
            buffer.putFloat(((pixel >> 8)  & 0xFF) / 255.0f);
            buffer.putFloat((pixel         & 0xFF) / 255.0f);
        }
        return buffer;
    }

    private List<Detection> postProcess(int imgW, int imgH) {
        List<Detection> list = new ArrayList<>();
        int count = Math.min((int) numDetectionsArray[0], NUM_DETECTIONS);
        for (int i = 0; i < count; i++) {
            float score = outputScores[0][i];
            if (score < CONFIDENCE_THRESHOLD) continue;
            float top    = outputLocations[0][i][0];
            float left   = outputLocations[0][i][1];
            float bottom = outputLocations[0][i][2];
            float right  = outputLocations[0][i][3];
            float x1 = Math.max(0, Math.min(left   * imgW, imgW));
            float y1 = Math.max(0, Math.min(top    * imgH, imgH));
            float x2 = Math.max(0, Math.min(right  * imgW, imgW));
            float y2 = Math.max(0, Math.min(bottom * imgH, imgH));
            RectF bbox = new RectF(x1, y1, x2, y2);
            int classId = (int) outputClasses[0][i] + 1; // COCO is 1-indexed
            String label = (classId >= 0 && classId < labels.size()) ? labels.get(classId) : "Unknown";
            list.add(new Detection(bbox, label, score, classId, -1f));
        }
        list.sort((a, b) -> Float.compare(b.getConfidence(), a.getConfidence()));
        return list;
    }

    public void setNumThreads(int threads) { this.numThreads = threads; }

    public void close() {
        if (interpreter != null) { interpreter.close(); interpreter = null; }
    }

    // ── Detection ─────────────────────────────────────────────────────
    public static class Detection {
        private final RectF  boundingBox;
        private final String label;
        private final float  confidence;
        private final int    classId;
        private final float  distanceMeters; // -1f = unknown

        public Detection(RectF boundingBox, String label, float confidence,
                         int classId, float distanceMeters) {
            this.boundingBox    = boundingBox;
            this.label          = label;
            this.confidence     = confidence;
            this.classId        = classId;
            this.distanceMeters = distanceMeters;
        }

        /** Legacy 4-arg constructor — distance unknown. */
        public Detection(RectF boundingBox, String label, float confidence, int classId) {
            this(boundingBox, label, confidence, classId, -1f);
        }

        /** Returns a copy of this detection with distance set. */
        public Detection withDistance(float metres) {
            return new Detection(boundingBox, label, confidence, classId, metres);
        }

        public RectF  getBoundingBox()    { return boundingBox; }
        public String getLabel()          { return label; }
        public float  getConfidence()     { return confidence; }
        public int    getClassId()        { return classId; }
        public float  getDistanceMeters() { return distanceMeters; }

        /** Short overlay label: "1.2m" / "~6m" / "" */
        public String getDistanceLabel() {
            if (distanceMeters < 0) return "";
            return distanceMeters < 5f
                ? String.format(java.util.Locale.US, "%.1fm", distanceMeters)
                : String.format(java.util.Locale.US, "~%.0fm", distanceMeters);
        }

        /** Voice phrase: "1.2 metres" / "30 centimetres" / "about 6 metres" */
        public String getDistanceSpeech() {
            if (distanceMeters < 0) return "";
            if (distanceMeters < 1.0f) return Math.round(distanceMeters * 100) + " centimetres";
            if (distanceMeters < 5.0f) return String.format(java.util.Locale.US, "%.1f metres", distanceMeters);
            return String.format(java.util.Locale.US, "about %.0f metres", distanceMeters);
        }

        @Override
        public String toString() {
            return distanceMeters >= 0
                ? String.format("%s %.2f @ %.2fm", label, confidence, distanceMeters)
                : String.format("%s %.2f", label, confidence);
        }
    }
}
