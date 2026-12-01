package aicoder.lights;

import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.renderer.Renderer3D;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Points of light circle you, each dragging a tail like a shooting star. Their orbits are tied to you
 * loosely: stand still and they ring you evenly spaced, pick up speed and they fall behind and have to catch up.
 * They are drawn in the world, so they show in first person as well as third.
 */
public class MeteorOrbit extends Module {
    private static final int MAX = 8, HISTORY = 96;

    private static final int[][] DEFAULTS = {
        {90, 220, 255, 190, 110, 255}, {255, 120, 200, 255, 220, 120}, {120, 255, 190, 80, 160, 255}, {255, 255, 255, 120, 200, 255},
        {255, 150, 90, 255, 80, 140}, {170, 130, 255, 90, 230, 255}, {255, 230, 130, 120, 255, 170}, {255, 110, 110, 190, 110, 255},
    };

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgColors = settings.createGroup("Colors");

    private final Setting<Integer> count = sgGeneral.add(new IntSetting.Builder()
        .name("count")
        .description("How many lights circle you.")
        .defaultValue(3)
        .range(1, MAX)
        .sliderRange(1, MAX)
        .build()
    );

    private final Setting<Double> intensity = sgGeneral.add(new DoubleSetting.Builder()
        .name("intensity")
        .description("How thick the color is. Low is a faint wash; high is solid and saturated.")
        .defaultValue(1.5)
        .range(0.2, 5)
        .sliderRange(0.2, 4)
        .build()
    );

    private final Setting<Double> radius = sgGeneral.add(new DoubleSetting.Builder()
        .name("radius")
        .description("How far from you they circle, in blocks.")
        .defaultValue(1.15)
        .range(0.5, 5)
        .sliderRange(0.5, 3)
        .build()
    );

    private final Setting<Double> speed = sgGeneral.add(new DoubleSetting.Builder()
        .name("speed")
        .description("Turns around you per second.")
        .defaultValue(0.7)
        .range(0.05, 4)
        .sliderRange(0.1, 2.5)
        .build()
    );

    private final Setting<Double> size = sgGeneral.add(new DoubleSetting.Builder()
        .name("size")
        .description("Size of each light, in blocks.")
        .defaultValue(0.11)
        .range(0.03, 0.6)
        .sliderRange(0.03, 0.4)
        .build()
    );

    private final Setting<Double> tail = sgGeneral.add(new DoubleSetting.Builder()
        .name("tail")
        .description("How long a tail lasts, in seconds.")
        .defaultValue(0.55)
        .range(0.05, 2)
        .sliderRange(0.1, 1.5)
        .build()
    );

    private final Setting<Double> drag = sgGeneral.add(new DoubleSetting.Builder()
        .name("drag")
        .description("How far the lights fall behind when you move fast. 0 keeps them glued to you.")
        .defaultValue(0.55)
        .range(0, 1)
        .sliderRange(0, 1)
        .build()
    );

    private final List<Setting<SettingColor>> colorA = new ArrayList<>(), colorB = new ArrayList<>();

    private static final class Light {
        double cx, cy, cz, angle;
        boolean placed;
        // Where it has been, newest first is at head - 1; a ring buffer
        final double[] hx = new double[HISTORY], hy = new double[HISTORY], hz = new double[HISTORY], ht = new double[HISTORY];
        int head, stored;
    }

    private final Light[] lights = new Light[MAX];
    private final double[] xs = new double[HISTORY], ys = new double[HISTORY], zs = new double[HISTORY], widths = new double[HISTORY], wide = new double[HISTORY];
    private final Color[] colors = new Color[HISTORY], pale = new Color[HISTORY];
    private final Color tmp = new Color();
    private double time, turn;

    public MeteorOrbit() {
        super(LightsAddon.CATEGORY, "meteor-orbit", "Lights circle you with shooting-star tails, and fall behind when you speed up.");

        for (int i = 0; i < MAX; i++) {
            final int index = i;
            int[] d = DEFAULTS[i];
            colorA.add(sgColors.add(new ColorSetting.Builder()
                .name("light-" + (i + 1) + "-head")
                .description("Light " + (i + 1) + ": color at the head.")
                .defaultValue(new SettingColor(d[0], d[1], d[2], 255))
                .visible(() -> count.get() > index)
                .build()
            ));
            colorB.add(sgColors.add(new ColorSetting.Builder()
                .name("light-" + (i + 1) + "-tail")
                .description("Light " + (i + 1) + ": color the tail fades into.")
                .defaultValue(new SettingColor(d[3], d[4], d[5], 255))
                .visible(() -> count.get() > index)
                .build()
            ));
            lights[i] = new Light();
        }
        for (int i = 0; i < HISTORY; i++) {
            colors[i] = new Color();
            pale[i] = new Color();
        }
    }

    @Override
    public void onActivate() {
        for (Light light : lights) {
            light.placed = false;
            light.stored = 0;
        }
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.player == null) return;
        double dt = Math.min(0.1, event.frameTime);
        time += dt;
        Glow.frame();
        Glow.strength = intensity.get();

        Vec3d pos = mc.player.getLerpedPos(event.tickDelta);
        double px = pos.x, py = pos.y + mc.player.getHeight() * 0.55, pz = pos.z;
        int n = count.get();
        Renderer3D r = event.depthRenderer;
        turn += Math.PI * 2 * speed.get() * dt;

        for (int i = 0; i < n; i++) {
            Light light = lights[i];
            double far = Math.abs(px - light.cx) + Math.abs(py - light.cy) + Math.abs(pz - light.cz);
            if (!light.placed || far > 24) {
                // First frame, or a teleport: start on the spot, with no tail from the old place
                light.cx = px;
                light.cy = py;
                light.cz = pz;
                light.stored = 0;
                light.placed = true;
            }

            // The center each light circles follows you with a delay of its own; that delay is the drag
            double stiffness = (20 - 17.5 * drag.get()) * (1 - 0.3 * i / (double) MAX);
            double follow = 1 - Math.exp(-dt * stiffness);
            light.cx += (px - light.cx) * follow;
            light.cy += (py - light.cy) * follow;
            light.cz += (pz - light.cz) * follow;

            // All lights ride one circle, the same distance apart, so standing still they stay evenly
            // spread. The circle leans a little and the lean wanders slowly round, which keeps it from
            // looking like a flat hoop.
            light.angle = turn + Math.PI * 2 * i / n;
            double node = turn * 0.17, lean = Math.toRadians(16);
            double c = Math.cos(light.angle - node), s = Math.sin(light.angle - node), R = radius.get();
            double ax = Math.cos(node), az = Math.sin(node);
            double bx = -Math.sin(node) * Math.cos(lean), by = Math.sin(lean), bz = Math.cos(node) * Math.cos(lean);
            double x = light.cx + (ax * c + bx * s) * R, y = light.cy + by * s * R, z = light.cz + (az * c + bz * s) * R;

            light.hx[light.head] = x;
            light.hy[light.head] = y;
            light.hz[light.head] = z;
            light.ht[light.head] = time;
            light.head = (light.head + 1) % HISTORY;
            if (light.stored < HISTORY) light.stored++;

            draw(r, light, colorA.get(i).get(), colorB.get(i).get());
        }
    }

    private void draw(Renderer3D r, Light light, Color head, Color end) {
        double life = tail.get(), s = size.get();
        int points = 0;
        for (int k = 0; k < light.stored; k++) {
            int at = ((light.head - 1 - k) % HISTORY + HISTORY) % HISTORY;
            double age = (time - light.ht[at]) / life;
            if (age > 1) break;
            xs[points] = light.hx[at];
            ys[points] = light.hy[at];
            zs[points] = light.hz[at];
            double thin = Math.pow(1 - age, 0.75);
            widths[points] = s * (0.15 + 0.85 * thin);
            wide[points] = widths[points] * 2.4;
            Glow.mix(colors[points], head, end, age * 1.15, 0.8 * Math.pow(1 - age, 1.4));
            // A wider, washed-out copy underneath is the haze around the tail
            Glow.milk(pale[points], Glow.mix(tmp, head, end, age * 1.15, 1), 0.45, 0.22 * Math.pow(1 - age, 1.8));
            points++;
        }

        Glow.ribbon(r, xs, ys, zs, wide, pale, points);
        Glow.ribbon(r, xs, ys, zs, widths, colors, points);

        if (points > 0) {
            Glow.dot(r, xs[0], ys[0], zs[0], s * 3.2, head, 0.3);
            Glow.dot(r, xs[0], ys[0], zs[0], s * 1.5, Glow.milk(tmp, head, 0.45, 1), 0.85);
            Glow.dot(r, xs[0], ys[0], zs[0], s * 0.7, Glow.milk(tmp, head, 0.92, 1), 1);
        }
    }
}
