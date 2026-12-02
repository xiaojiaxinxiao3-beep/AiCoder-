package aicoder.assist.lights;

import aicoder.assist.gfx.Color;

/** One batch of world drawing: everything put into {@link #triangles} during a frame is drawn at its end. */
public final class Renderer3D {
    public final MeshBuilder triangles = new MeshBuilder();

    /** A thin line, drawn as a strip that turns its flat side to the camera. */
    public void line(double x1, double y1, double z1, double x2, double y2, double z2, Color color) {
        double dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        double mx = (x1 + x2) / 2 - Scene.originX, my = (y1 + y2) / 2 - Scene.originY, mz = (z1 + z2) / 2 - Scene.originZ;
        double cx = dy * mz - dz * my, cy = dz * mx - dx * mz, cz = dx * my - dy * mx;
        double len = Math.sqrt(cx * cx + cy * cy + cz * cz);
        if (len < 1e-6) return;
        // About a pixel and a half wide at any distance
        double w = Math.max(0.004, Math.sqrt(mx * mx + my * my + mz * mz) * 0.0012) / len;
        cx *= w;
        cy *= w;
        cz *= w;
        MeshBuilder m = triangles;
        m.quad(m.vec3(x1 - cx, y1 - cy, z1 - cz).color(color).next(), m.vec3(x1 + cx, y1 + cy, z1 + cz).color(color).next(),
            m.vec3(x2 + cx, y2 + cy, z2 + cz).color(color).next(), m.vec3(x2 - cx, y2 - cy, z2 - cz).color(color).next());
    }
}
