package com.voxel.render;

import java.nio.FloatBuffer;

public class Matrix4 {
    public final float[] m = new float[16];
    private final float[] tmp = new float[16];

    public Matrix4() {
        identity();
    }

    public Matrix4 set(Matrix4 other) {
        System.arraycopy(other.m, 0, this.m, 0, 16);
        return this;
    }

    public Matrix4 identity() {
        m[0] = 1; m[4] = 0; m[8]  = 0; m[12] = 0;
        m[1] = 0; m[5] = 1; m[9]  = 0; m[13] = 0;
        m[2] = 0; m[6] = 0; m[10] = 1; m[14] = 0;
        m[3] = 0; m[7] = 0; m[11] = 0; m[15] = 1;
        return this;
    }

    // this = this * other (column-major post-multiply)
    public Matrix4 multiply(Matrix4 other) {
        float[] a = this.m;
        float[] b = other.m;
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                tmp[col * 4 + row] =
                    a[row]      * b[col * 4    ] +
                    a[row + 4]  * b[col * 4 + 1] +
                    a[row + 8]  * b[col * 4 + 2] +
                    a[row + 12] * b[col * 4 + 3];
            }
        }
        System.arraycopy(tmp, 0, this.m, 0, 16);
        return this;
    }

    public Matrix4 translate(float x, float y, float z) {
        m[12] += m[0] * x + m[4] * y + m[8]  * z;
        m[13] += m[1] * x + m[5] * y + m[9]  * z;
        m[14] += m[2] * x + m[6] * y + m[10] * z;
        m[15] += m[3] * x + m[7] * y + m[11] * z;
        return this;
    }

    public Matrix4 scale(float x, float y, float z) {
        m[0] *= x; m[1] *= x; m[2] *= x; m[3] *= x;
        m[4] *= y; m[5] *= y; m[6] *= y; m[7] *= y;
        m[8] *= z; m[9] *= z; m[10] *= z; m[11] *= z;
        return this;
    }

    public Matrix4 rotateX(float angleRad) {
        float c = (float) Math.cos(angleRad);
        float s = (float) Math.sin(angleRad);
        float t;
        t = m[4]; m[4] = t*c + m[8]*s; m[8] = -t*s + m[8]*c;
        t = m[5]; m[5] = t*c + m[9]*s; m[9] = -t*s + m[9]*c;
        t = m[6]; m[6] = t*c + m[10]*s; m[10] = -t*s + m[10]*c;
        t = m[7]; m[7] = t*c + m[11]*s; m[11] = -t*s + m[11]*c;
        return this;
    }

    public Matrix4 rotateY(float angleRad) {
        float c = (float) Math.cos(angleRad);
        float s = (float) Math.sin(angleRad);
        float t;
        t = m[0]; m[0] = t*c - m[8]*s; m[8] = t*s + m[8]*c;
        t = m[1]; m[1] = t*c - m[9]*s; m[9] = t*s + m[9]*c;
        t = m[2]; m[2] = t*c - m[10]*s; m[10] = t*s + m[10]*c;
        t = m[3]; m[3] = t*c - m[11]*s; m[11] = t*s + m[11]*c;
        return this;
    }

    public static void makeTranslate(Matrix4 out, float x, float y, float z) {
        out.identity();
        out.m[12] = x;
        out.m[13] = y;
        out.m[14] = z;
    }

    public static void makeScale(Matrix4 out, float x, float y, float z) {
        out.identity();
        out.m[0] = x;
        out.m[5] = y;
        out.m[10] = z;
    }

    public static void makeRotateX(Matrix4 out, float angleRad) {
        float c = (float) Math.cos(angleRad);
        float s = (float) Math.sin(angleRad);
        out.identity();
        out.m[5]  = c;
        out.m[6]  = s;
        out.m[9]  = -s;
        out.m[10] = c;
    }

    public static void makeRotateY(Matrix4 out, float angleRad) {
        float c = (float) Math.cos(angleRad);
        float s = (float) Math.sin(angleRad);
        out.identity();
        out.m[0]  = c;
        out.m[2]  = -s;
        out.m[8]  = s;
        out.m[10] = c;
    }

    public static void makeOrtho(Matrix4 out, float left, float right, float bottom, float top, float near, float far) {
        out.identity();
        out.m[0]  = 2.0f / (right - left);
        out.m[5]  = 2.0f / (top - bottom);
        out.m[10] = -2.0f / (far - near);
        out.m[12] = -(right + left) / (right - left);
        out.m[13] = -(top + bottom) / (top - bottom);
        out.m[14] = -(far + near) / (far - near);
    }

    public static void makePerspective(Matrix4 out, float fovY, float aspect, float zNear, float zFar) {
        float f = (float) (1.0 / Math.tan(fovY / 2.0));
        out.identity();
        out.m[0]  = f / aspect;
        out.m[5]  = -f;
        out.m[10] = (zFar + zNear) / (zFar - zNear);
        out.m[11] = -1.0f;
        out.m[14] = (2.0f * zFar * zNear) / (zFar - zNear);
        out.m[15] = 0;
    }

    public Matrix4 lookAt(float eyeX, float eyeY, float eyeZ,
                          float centerX, float centerY, float centerZ,
                          float upX, float upY, float upZ) {
        float fwdX = centerX - eyeX;
        float fwdY = centerY - eyeY;
        float fwdZ = centerZ - eyeZ;
        float len = (float)Math.sqrt(fwdX*fwdX + fwdY*fwdY + fwdZ*fwdZ);
        if (len > 0) { fwdX /= len; fwdY /= len; fwdZ /= len; }

        float rightX = fwdY * upZ - fwdZ * upY;
        float rightY = fwdZ * upX - fwdX * upZ;
        float rightZ = fwdX * upY - fwdY * upX;
        len = (float)Math.sqrt(rightX*rightX + rightY*rightY + rightZ*rightZ);
        if (len > 0) { rightX /= len; rightY /= len; rightZ /= len; }

        float uX = rightY * fwdZ - rightZ * fwdY;
        float uY = rightZ * fwdX - rightX * fwdZ;
        float uZ = rightX * fwdY - rightY * fwdX;

        m[0] = rightX;  m[4] = rightY;  m[8]  = rightZ;    m[12] = -(rightX*eyeX + rightY*eyeY + rightZ*eyeZ);
        m[1] = uX;      m[5] = uY;      m[9]  = uZ;        m[13] = -(uX*eyeX + uY*eyeY + uZ*eyeZ);
        m[2] = -fwdX;   m[6] = -fwdY;   m[10] = -fwdZ;     m[14] = fwdX*eyeX + fwdY*eyeY + fwdZ*eyeZ;
        m[3] = 0;       m[7] = 0;   m[11] = 0;      m[15] = 1;
        return this;
    }

    public boolean invert() {
        // Prototype only: invert() for raytracing
        float[] inv = new float[16];
        float det;
        inv[0] = m[5]  * (m[10] * m[15] - m[14] * m[11]) -
                 m[9]  * (m[6]  * m[15] - m[14] * m[7])  +
                 m[13] * (m[6]  * m[11] - m[10] * m[7]);
        inv[1] = -(m[1]  * (m[10] * m[15] - m[14] * m[11]) -
                   m[9]  * (m[2]  * m[15] - m[14] * m[3])  +
                   m[13] * (m[2]  * m[11] - m[10] * m[3]));
        inv[2] = m[1]  * (m[6] * m[15] - m[14] * m[7]) -
                 m[5]  * (m[2] * m[15] - m[14] * m[3])  +
                 m[13] * (m[2] * m[7]  - m[6]  * m[3]);
        inv[3] = -(m[1]  * (m[6] * m[11] - m[10] * m[7]) -
                   m[5]  * (m[2] * m[11] - m[10] * m[3])  +
                   m[9]  * (m[2] * m[7]  - m[6]  * m[3]));
        inv[4] = -(m[4]  * (m[10] * m[15] - m[14] * m[11]) -
                   m[8]  * (m[6]  * m[15] - m[14] * m[7])  +
                   m[12] * (m[6]  * m[11] - m[10] * m[7]));
        inv[5] = m[0]  * (m[10] * m[15] - m[14] * m[11]) -
                 m[8]  * (m[2]  * m[15] - m[14] * m[3])  +
                 m[12] * (m[2]  * m[11] - m[10] * m[3]);
        inv[6] = -(m[0]  * (m[6] * m[15] - m[14] * m[7]) -
                   m[4]  * (m[2] * m[15] - m[14] * m[3])  +
                   m[12] * (m[2] * m[7]  - m[6]  * m[3]));
        inv[7] = m[0]  * (m[6] * m[11] - m[10] * m[7]) -
                 m[4]  * (m[2] * m[11] - m[10] * m[3])  +
                 m[8]  * (m[2] * m[7]  - m[6]  * m[3]);
        inv[8] = m[4]  * (m[9] * m[15] - m[13] * m[11]) -
                 m[8]  * (m[5] * m[15] - m[13] * m[7])  +
                 m[12] * (m[5] * m[11] - m[9]  * m[7]);
        inv[9] = -(m[0]  * (m[9] * m[15] - m[13] * m[11]) -
                   m[8]  * (m[1] * m[15] - m[13] * m[3])  +
                   m[12] * (m[1] * m[11] - m[9]  * m[3]));
        inv[10] = m[0]  * (m[5] * m[15] - m[13] * m[7]) -
                  m[4]  * (m[1] * m[15] - m[13] * m[3])  +
                  m[12] * (m[1] * m[7]  - m[5]  * m[3]);
        inv[11] = -(m[0]  * (m[5] * m[11] - m[9] * m[7]) -
                    m[4]  * (m[1] * m[11] - m[9] * m[3])  +
                    m[8]  * (m[1] * m[7]  - m[5] * m[3]));
        inv[12] = -(m[4]  * (m[9] * m[14] - m[13] * m[10]) -
                    m[8]  * (m[5] * m[14] - m[13] * m[6])  +
                    m[12] * (m[5] * m[10] - m[9]  * m[6]));
        inv[13] = m[0]  * (m[9] * m[14] - m[13] * m[10]) -
                  m[8]  * (m[1] * m[14] - m[13] * m[2])  +
                  m[12] * (m[1] * m[10] - m[9]  * m[2]);
        inv[14] = -(m[0]  * (m[5] * m[14] - m[13] * m[6]) -
                    m[4]  * (m[1] * m[14] - m[13] * m[2])  +
                    m[12] * (m[1] * m[6]  - m[5]  * m[2]));
        inv[15] = m[0]  * (m[5] * m[10] - m[9] * m[6]) -
                  m[4]  * (m[1] * m[10] - m[9] * m[2])  +
                  m[8]  * (m[1] * m[6]  - m[5] * m[2]);
        det = m[0] * inv[0] + m[4] * inv[1] + m[8] * inv[2] + m[12] * inv[3];
        if (Math.abs(det) < 1e-12f) return false;
        det = 1.0f / det;
        for (int i = 0; i < 16; i++) m[i] = inv[i] * det;
        return true;
    }

    public void putInto(FloatBuffer buf) {
        buf.rewind();
        buf.put(m);
        buf.rewind();
    }
}
