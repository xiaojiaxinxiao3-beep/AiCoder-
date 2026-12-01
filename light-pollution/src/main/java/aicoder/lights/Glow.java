package aicoder.lights;

import meteordevelopment.meteorclient.renderer.MeshBuilder;
import meteordevelopment.meteorclient.renderer.Renderer3D;
import meteordevelopment.meteorclient.utils.render.color.Color;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/**
 * Shared drawing for the light modules. Everything is plain colored triangles in the world. The frosted
 * glass look is made the only way that allows: a milky, low-opacity body, edges that feather out to
 * nothing, and a thin brighter rim. Nothing behind a shape is actually blurred.
 */
public final class Glow {
    private Glow() {
    }

    private static final Color C1 = new Color(), C2 = new Color(), C3 = new Color(), C4 = new Color();
    private static final Vector3f RIGHT = new Vector3f(), UP = new Vector3f();
    private static double camX, camY, camZ;

    /**
     * How thick the color is laid on, set by each module from its own setting before it draws. 1 is a light
     * wash; higher makes every shape more solid and less washed out with white.
     */
    public static double strength = 1;

    /** Call once per frame before any billboard or ribbon: reads where the camera is and which way it faces. */
    public static void frame() {
        Camera camera = mc.gameRenderer.getCamera();
        Quaternionf q = camera.getRotation();
        RIGHT.set(1, 0, 0).rotate(q);
        UP.set(0, 1, 0).rotate(q);
        Vec3d p = camera.getCameraPos();
        camX = p.x;
        camY = p.y;
        camZ = p.z;
    }

    public static double clamp01(double v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    /** Fast start, slow finish. */
    public static double easeOut(double t) {
        t = 1 - clamp01(t);
        return 1 - t * t * t;
    }

    /** {@code a} towards {@code b} by {@code t}, with the opacity (0..1) multiplied onto the mixed alpha. */
    public static Color mix(Color out, Color a, Color b, double t, double opacity) {
        t = clamp01(t);
        out.r = (int) Math.round(a.r + (b.r - a.r) * t);
        out.g = (int) Math.round(a.g + (b.g - a.g) * t);
        out.b = (int) Math.round(a.b + (b.b - a.b) * t);
        out.a = (int) Math.round((a.a + (b.a - a.a) * t) * clamp01(opacity * strength));
        return out;
    }

    /** The color pushed towards white, the way frosted glass washes out what is behind it. */
    public static Color milk(Color out, Color c, double amount, double opacity) {
        // Laid on thick, the color itself should come through rather than the white
        if (strength > 1) amount /= Math.sqrt(strength);
        out.r = (int) Math.round(c.r + (255 - c.r) * amount);
        out.g = (int) Math.round(c.g + (255 - c.g) * amount);
        out.b = (int) Math.round(c.b + (255 - c.b) * amount);
        out.a = (int) Math.round(c.a * clamp01(opacity * strength));
        return out;
    }

    public static void quad(Renderer3D r, double x1, double y1, double z1, Color c1, double x2, double y2, double z2, Color c2,
                            double x3, double y3, double z3, Color c3, double x4, double y4, double z4, Color c4) {
        MeshBuilder m = r.triangles;
        m.ensureQuadCapacity();
        m.quad(m.vec3(x1, y1, z1).color(c1).next(), m.vec3(x2, y2, z2).color(c2).next(), m.vec3(x3, y3, z3).color(c3).next(), m.vec3(x4, y4, z4).color(c4).next());
    }

    /**
     * A soft round light that always faces the camera: solid in the middle, gone at the edge.
     * {@code opacity} multiplies the color's own alpha.
     */
    public static void dot(Renderer3D r, double x, double y, double z, double radius, Color color, double opacity) {
        if (radius <= 0 || opacity <= 0) return;
        final int steps = 14;
        MeshBuilder m = r.triangles;
        m.ensureCapacity(steps + 2, steps * 3);

        C1.set(color);
        C1.a = (int) Math.round(color.a * clamp01(opacity * strength));
        C2.set(color);
        C2.a = 0;

        int center = m.vec3(x, y, z).color(C1).next();
        int first = -1, last = -1;
        for (int i = 0; i < steps; i++) {
            double a = Math.PI * 2 * i / steps, c = Math.cos(a) * radius, s = Math.sin(a) * radius;
            int v = m.vec3(x + RIGHT.x * c + UP.x * s, y + RIGHT.y * c + UP.y * s, z + RIGHT.z * c + UP.z * s).color(C2).next();
            if (first < 0) first = v;
            else m.triangle(center, last, v);
            last = v;
        }
        m.triangle(center, last, first);
    }

    /**
     * A ribbon through the given points that turns its flat side to the camera, like a comet tail. Point 0
     * is the head. Each point has a half width and a color; across the ribbon the color is full in the
     * middle and fades to nothing at both edges.
     */
    public static void ribbon(Renderer3D r, double[] xs, double[] ys, double[] zs, double[] halfWidths, Color[] colors, int count) {
        if (count < 2) return;
        MeshBuilder m = r.triangles;
        m.ensureCapacity(count * 3, (count - 1) * 12);

        int pl = -1, pc = -1, pr = -1;
        double sx = 0, sy = 0, sz = 0;
        for (int i = 0; i < count; i++) {
            int a = Math.max(0, i - 1), b = Math.min(count - 1, i + 1);
            double dx = xs[b] - xs[a], dy = ys[b] - ys[a], dz = zs[b] - zs[a];
            double vx = camX - xs[i], vy = camY - ys[i], vz = camZ - zs[i];
            double cx = dy * vz - dz * vy, cy = dz * vx - dx * vz, cz = dx * vy - dy * vx;
            double len = Math.sqrt(cx * cx + cy * cy + cz * cz);
            if (len > 1e-6) {
                sx = cx / len;
                sy = cy / len;
                sz = cz / len;
            }
            double w = halfWidths[i];
            C2.set(colors[i]);
            C2.a = 0;
            int l = m.vec3(xs[i] - sx * w, ys[i] - sy * w, zs[i] - sz * w).color(C2).next();
            int c = m.vec3(xs[i], ys[i], zs[i]).color(colors[i]).next();
            int rr = m.vec3(xs[i] + sx * w, ys[i] + sy * w, zs[i] + sz * w).color(C2).next();
            if (i > 0) {
                m.quad(pl, pc, c, l);
                m.quad(pc, pr, rr, c);
            }
            pl = l;
            pc = c;
            pr = rr;
        }
    }

    /** Picks the color at a point of a ring. */
    public interface RingPaint {
        /** {@code angle} runs 0..1 around the ring. Write the color for the inner or outer edge there into {@code out}. */
        void color(Color out, double angle, boolean outer);
    }

    /**
     * One band of a ring around a center, on the plane spanned by the unit vectors U and V, with N as the
     * plane's up. The band runs from {@code inner} to {@code outer} (for a square these are half the side
     * lengths), and each edge can be lifted along N: equal radii with different lifts make a wall.
     * {@code sides} is 4 for a square or many for a circle.
     */
    public static void band(Renderer3D r, double cx, double cy, double cz, double ux, double uy, double uz, double vx, double vy, double vz,
                            double inner, double outer, double innerLift, double outerLift, double nx, double ny, double nz, int sides, RingPaint paint) {
        if (outer <= 0) return;
        inner = Math.max(0, inner);
        // A square's corners sit further out than its sides
        double reach = sides == 4 ? Math.sqrt(2) : 1, turn = sides == 4 ? Math.PI / 4 : 0;
        // Every side is cut into pieces so a color that changes around the ring changes smoothly
        int pieces = sides == 4 ? 8 : 1, total = sides * pieces;

        double px = 0, py = 0, pz = 0, qx = 0, qy = 0, qz = 0;
        for (int i = 0; i <= total; i++) {
            int side = i / pieces;
            double f = (i % pieces) / (double) pieces;
            double a0 = turn + Math.PI * 2 * side / sides, a1 = turn + Math.PI * 2 * (side + 1) / sides;
            double c = Math.cos(a0) + (Math.cos(a1) - Math.cos(a0)) * f, s = Math.sin(a0) + (Math.sin(a1) - Math.sin(a0)) * f;
            if (sides != 4) {
                c = Math.cos(a0);
                s = Math.sin(a0);
            }
            c *= reach;
            s *= reach;
            double ix = cx + (ux * c + vx * s) * inner + nx * innerLift, iy = cy + (uy * c + vy * s) * inner + ny * innerLift, iz = cz + (uz * c + vz * s) * inner + nz * innerLift;
            double ox = cx + (ux * c + vx * s) * outer + nx * outerLift, oy = cy + (uy * c + vy * s) * outer + ny * outerLift, oz = cz + (uz * c + vz * s) * outer + nz * outerLift;
            if (i > 0) {
                double t0 = (i - 1) / (double) total, t1 = i / (double) total;
                paint.color(C1, t0, false);
                paint.color(C2, t0, true);
                paint.color(C3, t1, true);
                paint.color(C4, t1, false);
                quad(r, px, py, pz, C1, qx, qy, qz, C2, ox, oy, oz, C3, ix, iy, iz, C4);
            }
            px = ix;
            py = iy;
            pz = iz;
            qx = ox;
            qy = oy;
            qz = oz;
        }
    }
}
