package com.example.auralens.ar;

import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import com.google.ar.core.Coordinates2d;
import com.google.ar.core.Frame;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

public class CameraBackgroundRenderer {
    private int textureId = -1;
    private int program;
    private FloatBuffer vertexBuffer;
    private FloatBuffer texBuffer;

    // Standard coordinates to stretch the camera across the whole screen
    private static final float[] QUAD_COORDS = {
            -1.0f, -1.0f,   1.0f, -1.0f,
            -1.0f,  1.0f,   1.0f,  1.0f
    };

    public void createOnGlThread() {
        // 1. Generate the Texture
        int[] textures = new int[1];
        GLES20.glGenTextures(1, textures, 0);
        textureId = textures[0];
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId);

        // 2. Setup Coordinate Buffers
        ByteBuffer bbVertex = ByteBuffer.allocateDirect(QUAD_COORDS.length * 4);
        bbVertex.order(ByteOrder.nativeOrder());
        vertexBuffer = bbVertex.asFloatBuffer();
        vertexBuffer.put(QUAD_COORDS).position(0);

        ByteBuffer bbTex = ByteBuffer.allocateDirect(QUAD_COORDS.length * 4);
        bbTex.order(ByteOrder.nativeOrder());
        texBuffer = bbTex.asFloatBuffer();

        // 3. Compile Basic Shaders
        String vertexShader = "attribute vec4 a_Position;\n" +
                "attribute vec2 a_TexCoord;\n" +
                "varying vec2 v_TexCoord;\n" +
                "void main() {\n" +
                "  gl_Position = a_Position;\n" +
                "  v_TexCoord = a_TexCoord;\n" +
                "}";

        String fragmentShader = "#extension GL_OES_EGL_image_external : require\n" +
                "precision mediump float;\n" +
                "varying vec2 v_TexCoord;\n" +
                "uniform samplerExternalOES u_Texture;\n" +
                "void main() {\n" +
                "  gl_FragColor = texture2D(u_Texture, v_TexCoord);\n" +
                "}";

        int vs = GLES20.glCreateShader(GLES20.GL_VERTEX_SHADER);
        GLES20.glShaderSource(vs, vertexShader);
        GLES20.glCompileShader(vs);

        int fs = GLES20.glCreateShader(GLES20.GL_FRAGMENT_SHADER);
        GLES20.glShaderSource(fs, fragmentShader);
        GLES20.glCompileShader(fs);

        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, vs);
        GLES20.glAttachShader(program, fs);
        GLES20.glLinkProgram(program);
    }

    public int getTextureId() {
        return textureId;
    }

    public void draw(Frame frame) {
        if (frame == null) return;

        // Ensure the camera image is rotated correctly for portrait/landscape
        frame.transformCoordinates2d(
                Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES, vertexBuffer,
                Coordinates2d.TEXTURE_NORMALIZED, texBuffer);

        GLES20.glUseProgram(program);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId);

        int posAttrib = GLES20.glGetAttribLocation(program, "a_Position");
        GLES20.glEnableVertexAttribArray(posAttrib);
        GLES20.glVertexAttribPointer(posAttrib, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer);

        int texAttrib = GLES20.glGetAttribLocation(program, "a_TexCoord");
        GLES20.glEnableVertexAttribArray(texAttrib);
        GLES20.glVertexAttribPointer(texAttrib, 2, GLES20.GL_FLOAT, false, 0, texBuffer);

        // Draw the camera frame!
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);

        GLES20.glDisableVertexAttribArray(posAttrib);
        GLES20.glDisableVertexAttribArray(texAttrib);
    }
}