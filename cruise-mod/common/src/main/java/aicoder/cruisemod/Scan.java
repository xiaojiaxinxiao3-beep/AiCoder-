package aicoder.cruisemod;

import java.util.ArrayList;
import java.util.List;

/**
 * A back-and-forth sweep of a rectangle, so that a map mod records the whole area as the chunks load.
 *
 * <p>Passes run along the longer side and are {@code gap} chunks apart. The route is a list of points; a "leg" is the
 * straight line from one point to the next. Steering aims at a point a little ahead on the current leg rather than at
 * its end, which pulls the player back onto the line after each turn instead of cutting the corner.
 */
public class Scan {
    /** How far ahead on the leg to aim, in blocks. */
    private static final double LOOKAHEAD = 64;
    /** A leg counts as flown this close to its end. */
    private static final double ARRIVE = 12;

    /** Radius of the circle flown over the last point once the scan is done. */
    private static final double HOLD_RADIUS = 200;

    private final List<double[]> points = new ArrayList<>();
    private int leg;
    private boolean finished;

    /**
     * @param corner which corner to start from: bit 0 = far end of the x range, bit 1 = far end of the z range
     * @param fromX,fromZ where the player is; the first leg leads from here to the first corner
     */
    public Scan(Config config, int corner, double fromX, double fromZ, int startLeg) {
        int minX = Math.min(config.scanX1, config.scanX2), maxX = Math.max(config.scanX1, config.scanX2);
        int minZ = Math.min(config.scanZ1, config.scanZ2), maxZ = Math.max(config.scanZ1, config.scanZ2);
        double spacing = Math.max(1, config.scanGap) * 16.0;

        boolean alongX = maxX - minX >= maxZ - minZ; // passes run along the longer side
        boolean farX = (corner & 1) != 0, farZ = (corner & 2) != 0;

        // "across" is the axis the passes are spaced on, "along" the axis they run on
        double acrossStart = alongX ? (farZ ? maxZ : minZ) : (farX ? maxX : minX);
        double acrossEnd = alongX ? (farZ ? minZ : maxZ) : (farX ? minX : maxX);
        double alongStart = alongX ? (farX ? maxX : minX) : (farZ ? maxZ : minZ);
        double alongEnd = alongX ? (farX ? minX : maxX) : (farZ ? minZ : maxZ);

        double width = Math.abs(acrossEnd - acrossStart);
        double sign = Math.signum(acrossEnd - acrossStart);

        List<Double> offsets = new ArrayList<>();
        for (double offset = 0; offset <= width; offset += spacing) offsets.add(offset);
        // Whatever is left past the last pass is narrower than one gap; give it a pass of its own when it is more than half
        if (width - offsets.get(offsets.size() - 1) > spacing / 2) offsets.add(width);

        points.add(new double[]{fromX, fromZ});

        boolean forward = true;
        for (double offset : offsets) {
            double across = acrossStart + sign * offset;
            double a = forward ? alongStart : alongEnd, b = forward ? alongEnd : alongStart;

            points.add(alongX ? new double[]{a, across} : new double[]{across, a});
            points.add(alongX ? new double[]{b, across} : new double[]{across, b});
            forward = !forward;
        }

        leg = Math.max(0, Math.min(startLeg, legCount() - 1));
    }

    /** The corner of the rectangle nearest to the player, encoded as the constructor expects. */
    public static int nearestCorner(Config config, double x, double z) {
        int minX = Math.min(config.scanX1, config.scanX2), maxX = Math.max(config.scanX1, config.scanX2);
        int minZ = Math.min(config.scanZ1, config.scanZ2), maxZ = Math.max(config.scanZ1, config.scanZ2);

        int corner = 0;
        if (Math.abs(x - maxX) < Math.abs(x - minX)) corner |= 1;
        if (Math.abs(z - maxZ) < Math.abs(z - minZ)) corner |= 2;
        return corner;
    }

    public int legCount() {
        return points.size() - 1;
    }

    public int leg() {
        return leg;
    }

    public boolean finished() {
        return finished;
    }

    /** Number of passes over the area (each pass is one leg, with a short connecting leg between passes). */
    public int passCount() {
        return (points.size() - 1) / 2;
    }

    /** Pass being flown, counted from 1; 0 while still on the way to the first corner. */
    public int pass() {
        return (leg + 1) / 2;
    }

    /** Length of the whole route from the current position on, in blocks. */
    public double remaining(double x, double z) {
        if (finished) return 0;

        double[] end = points.get(leg + 1);
        double total = Math.hypot(end[0] - x, end[1] - z);
        for (int i = leg + 1; i < legCount(); i++) total += legLength(i);
        return total;
    }

    private double legLength(int i) {
        double[] a = points.get(i), b = points.get(i + 1);
        return Math.hypot(b[0] - a[0], b[1] - a[1]);
    }

    /**
     * Moves on to the next leg when this one is flown and returns the yaw to steer to.
     *
     * @return yaw in Minecraft's convention (0 = south, 90 = west)
     */
    public float steer(double x, double z) {
        while (!finished) {
            double[] a = points.get(leg), b = points.get(leg + 1);
            double length = legLength(leg);

            // How far along the leg the player is, measured on the leg itself
            double progress = length < 1e-6 ? length : ((x - a[0]) * (b[0] - a[0]) + (z - a[1]) * (b[1] - a[1])) / length;

            if (progress >= length - ARRIVE) {
                if (leg + 1 >= legCount()) finished = true;
                else leg++;
                continue;
            }

            double aim = Math.min(length, Math.max(0, progress) + LOOKAHEAD);
            double targetX = a[0] + (b[0] - a[0]) * aim / length;
            double targetZ = a[1] + (b[1] - a[1]) * aim / length;
            return yawTo(targetX - x, targetZ - z);
        }

        // Done: circle the last point, wide enough that the turn costs next to no speed
        double[] last = points.get(points.size() - 1);
        double dx = x - last[0], dz = z - last[1];
        double distance = Math.hypot(dx, dz);
        if (distance < 1) return yawTo(1, 0);

        // Along the circle, leaning in or out by up to 60 degrees to get back onto it
        double lean = Math.max(-60, Math.min(60, (distance - HOLD_RADIUS) * 0.5));
        double tangent = Math.atan2(dz, dx) + Math.PI / 2 + Math.toRadians(lean);
        return yawTo(Math.cos(tangent), Math.sin(tangent));
    }

    private static float yawTo(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }
}
