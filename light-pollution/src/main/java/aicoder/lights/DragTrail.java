package aicoder.lights;

import aicoder.lights.mixin.DrawContextAccessor;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import meteordevelopment.meteorclient.settings.ColorSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * In a chest or any other inventory screen, the item you are carrying on the cursor leaves a tail behind
 * it like a shooting star. It is drawn by the screen itself, just before the carried item, so the item
 * stays on top of its own tail.
 */
public class DragTrail extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<SettingColor> color1 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-1")
        .description("Color next to the item.")
        .defaultValue(new SettingColor(120, 220, 255, 255))
        .build()
    );

    private final Setting<SettingColor> color2 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-2")
        .description("Color the tail fades into.")
        .defaultValue(new SettingColor(200, 120, 255, 255))
        .build()
    );

    private final Setting<Double> intensity = sgGeneral.add(new DoubleSetting.Builder()
        .name("intensity")
        .description("How thick the color is. Low is a faint wash; high is solid and saturated.")
        .defaultValue(1.8)
        .range(0.2, 5)
        .sliderRange(0.2, 4)
        .build()
    );

    private final Setting<Double> length = sgGeneral.add(new DoubleSetting.Builder()
        .name("length")
        .description("How long the tail lasts, in seconds.")
        .defaultValue(0.4)
        .range(0.05, 2)
        .sliderRange(0.1, 1.2)
        .build()
    );

    private final Setting<Double> width = sgGeneral.add(new DoubleSetting.Builder()
        .name("width")
        .description("How wide the tail is next to the item, in GUI pixels.")
        .defaultValue(8)
        .range(1, 24)
        .sliderRange(2, 16)
        .build()
    );

    /** One batch of quads handed to the game's GUI renderer, positions in GUI units. */
    private record Mesh(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2f pose, float[] xy, int[] argb, int vertices,
                        ScreenRect scissorArea, ScreenRect bounds) implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer consumer) {
            for (int i = 0; i < vertices; i++) consumer.vertex(pose, xy[i * 2], xy[i * 2 + 1]).color(argb[i]);
        }
    }

    private static DragTrail instance;

    private final ArrayDeque<double[]> points = new ArrayDeque<>();
    private final Color tmp = new Color(), tmp2 = new Color();
    private float[] xy = new float[4096];
    private int[] argb = new int[2048];
    private int vertices;
    private float minX, minY, maxX, maxY;

    public DragTrail() {
        super(LightsAddon.CATEGORY, "drag-trail", "The item on your cursor in an inventory screen leaves a shooting-star tail.");
    }

    @Override
    public void onDeactivate() {
        points.clear();
    }

    /** From the inventory screen's own drawing, each frame. */
    public static void draw(DrawContext context, boolean carrying) {
        if (instance == null) instance = Modules.get().get(DragTrail.class);
        if (instance == null) return;
        if (!instance.isActive()) {
            instance.points.clear();
            return;
        }
        instance.frame(context, carrying);
    }

    private void frame(DrawContext context, boolean carrying) {
        double now = System.nanoTime() / 1e9, life = length.get();
        if (carrying) {
            // The mouse in GUI units, with the fraction the screen's own whole numbers drop
            double scale = mc.getWindow().getScaledWidth() / (double) Math.max(1, mc.getWindow().getWidth());
            double x = mc.mouse.getX() * scale, y = mc.mouse.getY() * scale;
            double[] last = points.peekFirst();
            if (last == null || Math.abs(last[0] - x) + Math.abs(last[1] - y) > 0.3) points.addFirst(new double[]{x, y, now});
            else last[2] = now;
        }
        while (!points.isEmpty() && now - points.peekLast()[2] > life) points.removeLast();
        if (points.size() < 2) return;

        Glow.strength = intensity.get();
        vertices = 0;
        minX = minY = Float.MAX_VALUE;
        maxX = maxY = -Float.MAX_VALUE;
        Color a = color1.get(), b = color2.get();
        double w = width.get();

        // Haze first, then the body, then a pale core: three passes over the same path, each narrower
        strip(now, life, w * 1.9, a, b, 0.45, 0.16, 1.9);
        strip(now, life, w, a, b, 0.0, 0.62, 1.3);
        strip(now, life, w * 0.32, a, b, 0.8, 0.5, 1.1);

        // A soft pool of light under the item itself
        double[] head = points.peekFirst();
        if (carrying) {
            disc(head[0], head[1], w * 1.9, Glow.milk(tmp, a, 0.3, 0.3));
            disc(head[0], head[1], w * 1.0, Glow.milk(tmp, a, 0.7, 0.35));
        }
        if (vertices == 0) return;

        Matrix3x2f pose = new Matrix3x2f(context.getMatrices());
        int left = (int) Math.floor(minX), top = (int) Math.floor(minY);
        ScreenRect bounds = new ScreenRect(left, top, (int) Math.ceil(maxX) - left, (int) Math.ceil(maxY) - top).transformEachVertex(pose);
        ((DrawContextAccessor) context).lights$getState().addSimpleElement(
            new Mesh(RenderPipelines.GUI, TextureSetup.empty(), pose, Arrays.copyOf(xy, vertices * 2), Arrays.copyOf(argb, vertices), vertices, null, bounds));
    }

    /** One pass along the path: full color down the middle, nothing at either edge, narrowing and fading with age. */
    private void strip(double now, double life, double half, Color a, Color b, double milk, double strength, double fadePower) {
        double px = 0, py = 0, pw = 0, sx = 0, sy = 0, psx = 0, psy = 0;
        int pc = 0, index = 0;
        double[] before = null;
        Object[] all = points.toArray();
        for (Object o : all) {
            double[] p = (double[]) o;
            double age = Glow.clamp01((now - p[2]) / life);
            double[] next = index + 1 < all.length ? (double[]) all[index + 1] : p, prev = before == null ? p : before;
            double dx = next[0] - prev[0], dy = next[1] - prev[1], len = Math.sqrt(dx * dx + dy * dy);
            if (len > 1e-4) {
                sx = -dy / len;
                sy = dx / len;
            }
            double wHere = half * Math.pow(1 - age, 0.8);
            Glow.mix(tmp2, a, b, age * 1.2, 1);
            int c = argb(Glow.milk(tmp, tmp2, milk, strength * Math.pow(1 - age, fadePower)));
            if (index > 0) {
                int clear0 = pc & 0xFFFFFF, clear1 = c & 0xFFFFFF;
                quad(px - psx * pw, py - psy * pw, clear0, px, py, pc, p[0], p[1], c, p[0] - sx * wHere, p[1] - sy * wHere, clear1);
                quad(px, py, pc, px + psx * pw, py + psy * pw, clear0, p[0] + sx * wHere, p[1] + sy * wHere, clear1, p[0], p[1], c);
            }
            px = p[0];
            py = p[1];
            pw = wHere;
            psx = sx;
            psy = sy;
            pc = c;
            before = p;
            index++;
        }
    }

    private void disc(double x, double y, double radius, Color color) {
        final int steps = 16;
        int center = argb(color), edge = center & 0xFFFFFF;
        for (int i = 0; i < steps; i++) {
            double a0 = Math.PI * 2 * i / steps, a1 = Math.PI * 2 * (i + 1) / steps;
            double x0 = x + Math.cos(a0) * radius, y0 = y + Math.sin(a0) * radius, x1 = x + Math.cos(a1) * radius, y1 = y + Math.sin(a1) * radius;
            // The GUI draws quads only: a triangle is a quad with its last corner repeated
            quad(x, y, center, x0, y0, edge, x1, y1, edge, x1, y1, edge);
        }
    }

    private static int argb(Color c) {
        return c.a << 24 | c.r << 16 | c.g << 8 | c.b;
    }

    private void quad(double x1, double y1, int c1, double x2, double y2, int c2, double x3, double y3, int c3, double x4, double y4, int c4) {
        // The GUI pipeline drops quads that wind the wrong way round, so each is put in the order the game's own use
        double area = x1 * y2 - x2 * y1 + x2 * y3 - x3 * y2 + x3 * y4 - x4 * y3 + x4 * y1 - x1 * y4;
        vertex(x1, y1, c1);
        if (area <= 0) {
            vertex(x2, y2, c2);
            vertex(x3, y3, c3);
            vertex(x4, y4, c4);
        } else {
            vertex(x4, y4, c4);
            vertex(x3, y3, c3);
            vertex(x2, y2, c2);
        }
    }

    private void vertex(double x, double y, int color) {
        if (vertices == argb.length) {
            argb = Arrays.copyOf(argb, argb.length * 2);
            xy = Arrays.copyOf(xy, xy.length * 2);
        }
        float fx = (float) x, fy = (float) y;
        xy[vertices * 2] = fx;
        xy[vertices * 2 + 1] = fy;
        argb[vertices++] = color;
        if (fx < minX) minX = fx;
        if (fy < minY) minY = fy;
        if (fx > maxX) maxX = fx;
        if (fy > maxY) maxY = fy;
    }
}
