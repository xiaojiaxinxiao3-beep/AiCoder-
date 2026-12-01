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
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.util.math.Vec3d;

/**
 * An aurora in the sky: long curtains of light that hang overhead, bright along their lower edge and
 * fading upwards, streaked with vertical rays that drift along them while the curtains themselves sway.
 * The game's own clouds can be switched off while it is on, and the sky itself is turned a deep shade of the
 * two colors (with stars), so the aurora is there at noon as much as at midnight.
 *
 * <p>The curtains follow the camera, the way the sky does: you cannot walk up to one.
 */
public class SkyAurora extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<SettingColor> color1 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-1")
        .description("Color of the lower, brighter edge of the curtains.")
        .defaultValue(new SettingColor(255, 120, 200, 255))
        .build()
    );

    private final Setting<SettingColor> color2 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-2")
        .description("Color they fade into higher up.")
        .defaultValue(new SettingColor(150, 110, 255, 255))
        .build()
    );

    private final Setting<Double> intensity = sgGeneral.add(new DoubleSetting.Builder()
        .name("intensity")
        .description("How thick the color is. Low is a faint wash; high is solid and saturated.")
        .defaultValue(1.6)
        .range(0.2, 5)
        .sliderRange(0.2, 4)
        .build()
    );

    private final Setting<Integer> curtains = sgGeneral.add(new IntSetting.Builder()
        .name("curtains")
        .description("How many curtains hang in the sky.")
        .defaultValue(5)
        .range(1, 10)
        .sliderRange(1, 10)
        .build()
    );

    private final Setting<Double> altitude = sgGeneral.add(new DoubleSetting.Builder()
        .name("altitude")
        .description("How high above you the lower edge hangs, in blocks.")
        .defaultValue(55)
        .range(15, 200)
        .sliderRange(15, 150)
        .build()
    );

    private final Setting<Double> tall = sgGeneral.add(new DoubleSetting.Builder()
        .name("height")
        .description("How tall the curtains are, in blocks.")
        .defaultValue(70)
        .range(10, 250)
        .sliderRange(10, 200)
        .build()
    );

    private final Setting<Double> speed = sgGeneral.add(new DoubleSetting.Builder()
        .name("speed")
        .description("How fast the curtains sway and the rays drift.")
        .defaultValue(1)
        .range(0, 5)
        .sliderRange(0, 3)
        .build()
    );

    private final Setting<Boolean> hideClouds = sgGeneral.add(new BoolSetting.Builder()
        .name("hide-clouds")
        .description("Turns the game's own clouds off while the aurora is on.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> tintSky = sgGeneral.add(new BoolSetting.Builder()
        .name("change-sky")
        .description("Changes the sky itself: it turns a deep shade of the two colors at any time of day, so the aurora shows at noon as well as at night.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Double> skyDarkness = sgGeneral.add(new DoubleSetting.Builder()
        .name("sky-darkness")
        .description("How dark the changed sky is. 0 is the two colors at full strength; 1 is black.")
        .defaultValue(0.72)
        .range(0, 1)
        .sliderRange(0, 1)
        .visible(tintSky::get)
        .build()
    );

    private final Setting<Boolean> stars = sgGeneral.add(new BoolSetting.Builder()
        .name("stars")
        .description("Keeps the stars out by day too, under the changed sky.")
        .defaultValue(true)
        .visible(tintSky::get)
        .build()
    );

    private static final int STEPS = 72;
    private static SkyAurora instance;

    private final Color low = new Color(), mid = new Color(), high = new Color(), under = new Color();
    private final Color lowPrev = new Color(), midPrev = new Color(), highPrev = new Color(), underPrev = new Color();
    private double time;

    public SkyAurora() {
        super(LightsAddon.CATEGORY, "sky-aurora", "Curtains of aurora in the sky, in two colors of your choice, in place of the clouds.");
    }

    /** The sky's own color while this is on, 0xRRGGBB, or null to leave it alone. */
    Integer skyColor() {
        if (!tintSky.get()) return null;
        return shade(1 - skyDarkness.get());
    }

    /** The horizon is drawn in the fog's color, so it has to follow the sky or a pale band is left around the world. */
    org.joml.Vector4f fogColor() {
        if (!tintSky.get()) return null;
        int c = shade(Math.min(1, (1 - skyDarkness.get()) * 1.35 + 0.04));
        return new org.joml.Vector4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1);
    }

    float starBrightness() {
        return tintSky.get() && stars.get() ? 0.6f : -1;
    }

    /** Halfway between the two colors, scaled by {@code light}. */
    private int shade(double light) {
        Color a = color1.get(), b = color2.get();
        int red = (int) Math.round((a.r + b.r) / 2.0 * light), green = (int) Math.round((a.g + b.g) / 2.0 * light), blue = (int) Math.round((a.b + b.b) / 2.0 * light);
        return red << 16 | green << 8 | blue;
    }

    /** Asked by the game's cloud setting (through a mixin) every frame. */
    public static boolean cloudsHidden() {
        if (instance == null) instance = Modules.get().get(SkyAurora.class);
        return instance != null && instance.isActive() && instance.hideClouds.get();
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.player == null) return;
        time += Math.min(0.1, event.frameTime) * speed.get();
        Glow.strength = intensity.get();

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        // Everything has to stay inside what the game draws at all
        double far = mc.gameRenderer.getFarPlaneDistance();
        double reach = Math.max(60, Math.min(far * 0.55, 420));
        double base = cam.y + Math.min(altitude.get(), reach * 0.6), height = Math.min(tall.get(), reach * 0.8);
        int n = curtains.get();
        Renderer3D r = event.depthRenderer;
        Color a = color1.get(), b = color2.get();

        for (int k = 0; k < n; k++) {
            // Each curtain is a long line across the sky at its own distance and bearing, bent by slow waves
            double seed = k * 1.618, bearing = Math.PI * 2 * k / n + 0.6 * Math.sin(seed * 3.1);
            double away = reach * (0.25 + 0.55 * ((k * 3) % n) / (double) Math.max(1, n - 1)) * (k % 2 == 0 ? 1 : -1);
            double dirX = Math.cos(bearing), dirZ = Math.sin(bearing), sideX = -dirZ, sideZ = dirX;
            double length = reach * 2.2;

            double px = 0, py = 0, pz = 0, pTop = 0;
            for (int i = 0; i <= STEPS; i++) {
                double s = i / (double) STEPS, along = (s - 0.5) * length;
                double bend = reach * 0.16 * Math.sin(s * 5.3 + seed + time * 0.11) + reach * 0.07 * Math.sin(s * 13.1 - seed * 2 + time * 0.23);
                double x = cam.x + dirX * along + sideX * (away + bend), z = cam.z + dirZ * along + sideZ * (away + bend);
                double y = base + height * 0.12 * Math.sin(s * 7.7 + seed * 1.3 + time * 0.17);

                // Rays: narrow bright streaks that slide along the curtain, over a slower swell
                double ray = 0.5 + 0.5 * Math.sin(s * 90 + seed * 7 + time * 0.9 + 2.4 * Math.sin(s * 23 - time * 0.31));
                double swell = 0.5 + 0.5 * Math.sin(s * 9 + seed * 4 - time * 0.21);
                double ends = Math.sin(Math.PI * s);
                double glow = ends * (0.25 + 0.75 * swell) * (0.3 + 0.7 * ray * ray);
                double top = height * (0.55 + 0.45 * ray) * (0.6 + 0.4 * swell);

                Glow.mix(low, a, b, 0.1, 0.8 * glow);
                Glow.mix(mid, a, b, 0.55, 0.45 * glow);
                Glow.mix(high, a, b, 1, 0);
                Glow.mix(under, a, b, 0, 0);

                if (i > 0) {
                    // A short fade below the bright edge, then the curtain in two bands so the color can turn on the way up
                    Glow.quad(r, px, py - height * 0.07, pz, underPrev, px, py, pz, lowPrev, x, y, z, low, x, y - height * 0.07, z, under);
                    Glow.quad(r, px, py, pz, lowPrev, px, py + pTop * 0.35, pz, midPrev, x, y + top * 0.35, z, mid, x, y, z, low);
                    Glow.quad(r, px, py + pTop * 0.35, pz, midPrev, px, py + pTop, pz, highPrev, x, y + top, z, high, x, y + top * 0.35, z, mid);
                }
                px = x;
                py = y;
                pz = z;
                pTop = top;
                lowPrev.set(low);
                midPrev.set(mid);
                highPrev.set(high);
                underPrev.set(under);
            }
        }
    }
}
