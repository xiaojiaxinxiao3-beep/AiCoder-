package aicoder.lights;

import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.renderer.Renderer3D;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.ColorSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.util.math.Vec3d;

/**
 * A colored haze over the distance, with motes of light drifting in it. The haze is a few see-through
 * walls around you, one behind the other: whatever is further away is seen through more of them, so it
 * takes more of the color, the way real haze thickens with distance. The motes only exist far off; walk
 * towards one and it fades before you reach it.
 */
public class ColorHaze extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<SettingColor> color1 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-1")
        .description("First color. The two shade into each other around the horizon.")
        .defaultValue(new SettingColor(255, 120, 200, 255))
        .build()
    );

    private final Setting<SettingColor> color2 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-2")
        .description("Second color.")
        .defaultValue(new SettingColor(110, 170, 255, 255))
        .build()
    );

    private final Setting<Double> intensity = sgGeneral.add(new DoubleSetting.Builder()
        .name("intensity")
        .description("How thick the color is. Low is a faint wash; high is solid and saturated.")
        .defaultValue(1.4)
        .range(0.2, 5)
        .sliderRange(0.2, 4)
        .build()
    );

    private final Setting<Double> start = sgGeneral.add(new DoubleSetting.Builder()
        .name("start")
        .description("How far away the haze and the motes begin, in blocks.")
        .defaultValue(24)
        .range(6, 200)
        .sliderRange(6, 120)
        .build()
    );

    private final Setting<Double> haze = sgGeneral.add(new DoubleSetting.Builder()
        .name("haze")
        .description("How strong the haze itself is. 0 leaves only the motes.")
        .defaultValue(1)
        .range(0, 3)
        .sliderRange(0, 3)
        .build()
    );

    private final Setting<Integer> motes = sgGeneral.add(new IntSetting.Builder()
        .name("motes")
        .description("How many motes of light drift in the distance. 0 leaves only the haze.")
        .defaultValue(220)
        .range(0, 1200)
        .sliderRange(0, 800)
        .build()
    );

    private final Setting<Double> moteSize = sgGeneral.add(new DoubleSetting.Builder()
        .name("mote-size")
        .description("Size of each mote, in blocks.")
        .defaultValue(0.45)
        .range(0.1, 3)
        .sliderRange(0.1, 2)
        .build()
    );

    private final Setting<Boolean> tintFog = sgGeneral.add(new BoolSetting.Builder()
        .name("change-fog")
        .description("Changes the game's own fog to a blend of the two colors, so the far edge of the world and the horizon take it too.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Double> fogBrightness = sgGeneral.add(new DoubleSetting.Builder()
        .name("fog-brightness")
        .description("How bright the changed fog is. Lower suits a dark sky.")
        .defaultValue(0.6)
        .range(0, 1)
        .sliderRange(0, 1)
        .visible(tintFog::get)
        .build()
    );

    private static final int LAYERS = 5, SIDES = 48;

    private final Color tmp = new Color(), bottom0 = new Color(), mid0 = new Color(), bottom1 = new Color(), mid1 = new Color(), clear = new Color();
    private double time;

    public ColorHaze() {
        super(LightsAddon.CATEGORY, "color-haze", "A haze in two colors over the distance, with motes of light drifting in it.");
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.player == null) return;
        time += Math.min(0.1, event.frameTime);
        Glow.frame();
        Glow.strength = intensity.get();

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        double far = mc.gameRenderer.getFarPlaneDistance();
        double near = Math.min(start.get(), far * 0.3), end = Math.max(near + 16, Math.min(far * 0.6, mc.gameRenderer.getViewDistanceBlocks() * 1.1));
        Renderer3D r = event.depthRenderer;
        Color a = color1.get(), b = color2.get();

        if (haze.get() > 0) {
            for (int layer = 0; layer < LAYERS; layer++) {
                double radius = near + (end - near) * layer / (double) (LAYERS - 1);
                // Tall enough to cover the horizon from here, thinning out towards the sky
                double rise = radius * 0.55, sink = radius * 0.5, strength = 0.085 * haze.get();
                for (int i = 0; i < SIDES; i++) {
                    double t0 = i / (double) SIDES, t1 = (i + 1) / (double) SIDES;
                    double a0 = Math.PI * 2 * t0, a1 = Math.PI * 2 * t1;
                    double x0 = cam.x + Math.cos(a0) * radius, z0 = cam.z + Math.sin(a0) * radius, x1 = cam.x + Math.cos(a1) * radius, z1 = cam.z + Math.sin(a1) * radius;
                    Glow.mix(bottom0, a, b, tone(t0, layer), strength);
                    Glow.mix(bottom1, a, b, tone(t1, layer), strength);
                    Glow.mix(mid0, a, b, tone(t0, layer), strength * 0.9);
                    Glow.mix(mid1, a, b, tone(t1, layer), strength * 0.9);
                    clear.set(bottom0);
                    clear.a = 0;
                    // Even below and a little above eye level, then fading out upwards
                    Glow.quad(r, x0, cam.y - sink, z0, bottom0, x0, cam.y + rise * 0.25, z0, mid0, x1, cam.y + rise * 0.25, z1, mid1, x1, cam.y - sink, z1, bottom1);
                    Glow.quad(r, x0, cam.y + rise * 0.25, z0, mid0, x0, cam.y + rise, z0, clear, x1, cam.y + rise, z1, clear, x1, cam.y + rise * 0.25, z1, mid1);
                }
            }
        }

        int count = motes.get();
        if (count == 0) return;
        // The motes live in a box that repeats in every direction, so there are always some around wherever you go
        double box = end * 2, size = moteSize.get();
        for (int i = 0; i < count; i++) {
            double h1 = hash(i * 3 + 1), h2 = hash(i * 3 + 2), h3 = hash(i * 3 + 3), h4 = hash(i * 7 + 5);
            double wx = h1 * box + Math.sin(time * 0.13 + h4 * 40) * 2.5 + time * 0.25 * (h2 - 0.5);
            double wy = h2 * box * 0.35 + time * (0.15 + 0.35 * h3) + Math.sin(time * 0.4 + h1 * 30) * 0.8;
            double wz = h3 * box + Math.cos(time * 0.11 + h4 * 55) * 2.5 + time * 0.25 * (h1 - 0.5);
            double dx = wrap(wx - cam.x, box), dy = wrap(wy - cam.y, box * 0.35) + box * 0.06, dz = wrap(wz - cam.z, box);
            double flat = Math.sqrt(dx * dx + dz * dz);
            if (flat < near || flat > end) continue;

            // Nothing close by; full a little further out; gone again at the far edge
            double edge = Glow.clamp01((flat - near) / (near * 0.5 + 4)) * Glow.clamp01((end - flat) / (end * 0.15));
            double twinkle = 0.55 + 0.45 * Math.sin(time * (0.8 + 1.6 * h4) + h1 * 50);
            double glow = edge * twinkle;
            if (glow <= 0.02) continue;

            // Further motes are drawn larger so they do not shrink to nothing
            double s = size * (0.6 + 0.8 * h4) * (0.7 + flat / 60);
            double x = cam.x + dx, y = cam.y + dy, z = cam.z + dz;
            Glow.mix(tmp, a, b, h2, 1);
            Glow.dot(r, x, y, z, s * 2.6, tmp, 0.22 * glow);
            Glow.dot(r, x, y, z, s, Glow.milk(clear, tmp, 0.55, 1), 0.8 * glow);
        }
    }

    /** The color of the game's own fog while this is on, or null to leave it alone. */
    org.joml.Vector4f fogColor() {
        if (!tintFog.get()) return null;
        Color a = color1.get(), b = color2.get();
        float light = (float) (double) fogBrightness.get();
        return new org.joml.Vector4f((a.r + b.r) / 510f * light, (a.g + b.g) / 510f * light, (a.b + b.b) / 510f * light, 1);
    }

    /** Which of the two colors a stretch of the horizon leans to. It turns slowly, and each wall is offset from the last. */
    private double tone(double around, int layer) {
        return 0.5 + 0.5 * Math.sin(Math.PI * 2 * around + time * 0.05 + layer * 0.9);
    }

    /** {@code v} moved by whole multiples of {@code size} into -size/2..size/2. */
    private static double wrap(double v, double size) {
        v = v % size;
        if (v < -size / 2) v += size;
        else if (v > size / 2) v -= size;
        return v;
    }

    /** A fixed number 0..1 for each whole number. */
    private static double hash(int n) {
        int x = n * 0x9E3779B1;
        x ^= x >>> 15;
        x *= 0x85EBCA77;
        x ^= x >>> 13;
        return (x & 0xFFFFFF) / (double) 0x1000000;
    }
}
