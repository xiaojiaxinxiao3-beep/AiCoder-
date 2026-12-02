package aicoder.assist.lights;

import aicoder.assist.gfx.Color;

import java.util.Arrays;

/** Colored triangles in world coordinates, collected for one frame. Shaped like Meteor's so the light modules read the same. */
public final class MeshBuilder {
    public float[] xyz = new float[3 * 4096];
    public int[] argb = new int[4096];
    public int[] indices = new int[3 * 8192];
    public int vertices, indexCount;
    private double x, y, z;
    private int color;

    public void clear() {
        vertices = indexCount = 0;
    }

    public void ensureCapacity(int vertexCount, int indexCount) {
    }

    public void ensureQuadCapacity() {
    }

    public MeshBuilder vec3(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    public MeshBuilder color(Color c) {
        color = clamp(c.a) << 24 | clamp(c.r) << 16 | clamp(c.g) << 8 | clamp(c.b);
        return this;
    }

    public int next() {
        if (vertices == argb.length) {
            argb = Arrays.copyOf(argb, vertices * 2);
            xyz = Arrays.copyOf(xyz, vertices * 6);
        }
        xyz[vertices * 3] = (float) (x - Scene.originX);
        xyz[vertices * 3 + 1] = (float) (y - Scene.originY);
        xyz[vertices * 3 + 2] = (float) (z - Scene.originZ);
        argb[vertices] = color;
        return vertices++;
    }

    public void triangle(int a, int b, int c) {
        if (indexCount + 3 > indices.length) indices = Arrays.copyOf(indices, indices.length * 2);
        indices[indexCount++] = a;
        indices[indexCount++] = b;
        indices[indexCount++] = c;
    }

    public void quad(int a, int b, int c, int d) {
        triangle(a, b, c);
        triangle(a, c, d);
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : Math.min(v, 255);
    }
}
