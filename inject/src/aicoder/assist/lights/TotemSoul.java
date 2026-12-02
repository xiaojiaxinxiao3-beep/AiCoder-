package aicoder.assist.lights;

import aicoder.assist.api.BoolSetting;
import aicoder.assist.api.ColorSetting;
import aicoder.assist.api.DoubleSetting;
import aicoder.assist.api.Setting;
import aicoder.assist.api.SettingGroup;
import aicoder.assist.api.Category;
import aicoder.assist.api.Module;
import aicoder.assist.gfx.Color;
import aicoder.assist.api.SettingColor;
import aicoder.assist.api.EventHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * When a totem goes off, a copy of that player, frozen in the pose of that instant, lifts off and drifts
 * upwards while it fades: milky glass filling the silhouette (no glow around it), a thin outline, and a few motes of light leaving with it.
 */
public class TotemSoul extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<SettingColor> fill = sgGeneral.add(new ColorSetting.Builder()
        .name("fill-color")
        .description("Color of the glass the soul is made of.")
        .defaultValue(new SettingColor(150, 225, 255, 255))
        .build()
    );

    private final Setting<SettingColor> edge = sgGeneral.add(new ColorSetting.Builder()
        .name("edge-color")
        .description("Color of its outline and of the motes.")
        .defaultValue(new SettingColor(200, 150, 255, 255))
        .build()
    );

    private final Setting<Double> opacity = sgGeneral.add(new DoubleSetting.Builder()
        .name("opacity")
        .description("How thick the color of the glass is. Low is faint; 1 is nearly solid.")
        .defaultValue(0.65)
        .range(0.05, 1)
        .sliderRange(0.05, 1)
        .build()
    );

    private final Setting<Double> duration = sgGeneral.add(new DoubleSetting.Builder()
        .name("duration")
        .description("Seconds until the soul is gone.")
        .defaultValue(2.6)
        .range(0.3, 10)
        .sliderRange(0.5, 6)
        .build()
    );

    private final Setting<Double> rise = sgGeneral.add(new DoubleSetting.Builder()
        .name("rise")
        .description("How high it floats before it is gone, in blocks.")
        .defaultValue(3.2)
        .range(0, 12)
        .sliderRange(0, 8)
        .build()
    );

    private final Setting<Boolean> motes = sgGeneral.add(new BoolSetting.Builder()
        .name("motes")
        .description("Small lights that leave with the soul.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> self = sgGeneral.add(new BoolSetting.Builder()
        .name("self")
        .description("Also for your own totems. Your own soul is only drawn in third person, so it does not cover your view.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> throughWalls = sgGeneral.add(new BoolSetting.Builder()
        .name("through-walls")
        .description("Draws souls over everything, so they show through blocks.")
        .defaultValue(false)
        .build()
    );

    private final List<Soul> souls = new ArrayList<>();
    private final Color sideColor = new Color(), lineColor = new Color(), tmp = new Color();
    private static TotemSoul instance;

    public TotemSoul() {
        super(Category.LIGHTS, "totem-soul", "A glass figure of a player rises and fades where their totem went off.");
    }

    @Override
    public void onDeactivate() {
        souls.clear();
    }

    /** A player's totem went off. {@code bodyYaw} is the way their body faces, in degrees. */
    public static void popped(double x, double y, double z, double tall, double bodyYaw, boolean own) {
        if (instance == null) instance = Lights.get(TotemSoul.class);
        if (instance == null || !instance.isActive() || own && !instance.self.get()) return;
        Soul soul = new Soul();
        soul.own = own;
        soul.x = x;
        soul.y = y;
        soul.z = z;
        soul.tall = tall;
        soul.yaw = Math.toRadians(bodyYaw);
        instance.souls.add(soul);
    }

    @EventHandler
    private void onRender(DrawEvent event) {
        if (souls.isEmpty()) return;
        // This module has its own opacity setting instead
        Glow.strength = 1;
        Renderer3D r = throughWalls.get() ? event.renderer : event.depthRenderer;
        for (int i = souls.size() - 1; i >= 0; i--) {
            if (render(souls.get(i), event, r)) souls.remove(i);
        }
    }

    private static final class Soul {
        boolean own;
        double x, y, z, tall, yaw, age;
    }

    /** The figure, in sixteenths of the player's own model: {x0, y0, z0, x1, y1, z1}, x across the shoulders, y up from the feet. */
    private static final double[][] FIGURE = {
        {-4, 24, -4, 4, 32, 4},
        {-4, 12, -2, 4, 24, 2},
        {-8, 12, -2, -4, 24, 2},
        {4, 12, -2, 8, 24, 2},
        {-4, 0, -2, 0, 12, 2},
        {0, 0, -2, 4, 12, 2},
    };
    private static final int[][] FACES = {{0, 1, 2, 3}, {4, 5, 6, 7}, {0, 1, 5, 4}, {2, 3, 7, 6}, {1, 2, 6, 5}, {0, 3, 7, 4}};
    private final double[][] corner = new double[8][3];

    /** True once it is gone. */
    private boolean render(Soul soul, DrawEvent event, Renderer3D r) {
        soul.age += event.frameTime / duration.get();
        double age = soul.age;
        if (age >= 1) return true;
        if (soul.own && Scene.firstPerson()) return false;

        // Slow to leave, then steady
        double lift = rise.get() * age * age * (3 - 2 * age) * 0.5 + rise.get() * age * 0.5;
        double y = soul.y + lift;
        double fade = 1 - Math.pow(age, 1.8), solid = opacity.get();
        // The model is 32 sixteenths tall, the player 1.8 blocks
        double scale = (1 + 0.1 * age) * soul.tall / 32;

        // The light is inside the figure, not around it: a milky fill on every face, and only a thin
        // line to keep the edges readable
        Glow.milk(sideColor, fill.get(), 0.25, solid * fade);
        Glow.milk(lineColor, edge.get(), 0.3, Math.min(1, solid * 0.9) * fade);

        double cos = Math.cos(soul.yaw), sin = Math.sin(soul.yaw);
        for (double[] box : FIGURE) {
            for (int i = 0; i < 8; i++) {
                // Bottom four corners, then the top four, each going round the same way
                double bx = (i % 4 == 0 || i % 4 == 3 ? box[0] : box[3]) * scale, bz = (i % 4 < 2 ? box[2] : box[5]) * scale;
                corner[i][0] = soul.x + bx * cos - bz * sin;
                corner[i][1] = y + (i < 4 ? box[1] : box[4]) * scale;
                corner[i][2] = soul.z + bx * sin + bz * cos;
            }
            for (int[] f : FACES) {
                double[] a = corner[f[0]], b = corner[f[1]], c = corner[f[2]], d = corner[f[3]];
                Glow.quad(r, a[0], a[1], a[2], sideColor, b[0], b[1], b[2], sideColor, c[0], c[1], c[2], sideColor, d[0], d[1], d[2], sideColor);
            }
            for (int i = 0; i < 4; i++) {
                double[] a = corner[i], b = corner[(i + 1) % 4], c = corner[i + 4], d = corner[(i + 1) % 4 + 4];
                r.line(a[0], a[1], a[2], b[0], b[1], b[2], lineColor);
                r.line(c[0], c[1], c[2], d[0], d[1], d[2], lineColor);
                r.line(a[0], a[1], a[2], c[0], c[1], c[2], lineColor);
            }
        }

        if (motes.get()) motes(r, soul, y, fade);
        return false;
    }

    private void motes(Renderer3D r, Soul soul, double y, double fade) {
        double age = soul.age;
        for (int i = 0; i < 16; i++) {
            // Fixed per mote: where around the body it starts, how fast it climbs, when it appears
            double seed = i * 0.618034, start = (seed * 3) % 0.5;
            double t = (age - start * 0.6) / 0.6;
            if (t <= 0 || t >= 1) continue;
            double angle = seed * Math.PI * 2 + age * (1.5 + (i % 3)), reach = 0.25 + 0.3 * ((i * 7) % 5) / 4.0 + 0.25 * t;
            double my = y + soul.tall * ((i * 5) % 9) / 9.0 + t * (0.8 + 0.5 * (i % 4));
            double glow = Math.sin(Math.PI * t) * fade;
            double x = soul.x + Math.cos(angle) * reach, z = soul.z + Math.sin(angle) * reach;
            Glow.dot(r, x, my, z, 0.11, i % 2 == 0 ? edge.get() : fill.get(), 0.35 * glow);
            Glow.dot(r, x, my, z, 0.045, Glow.milk(tmp, i % 2 == 0 ? edge.get() : fill.get(), 0.8, 1), 0.95 * glow);
        }
    }
}
