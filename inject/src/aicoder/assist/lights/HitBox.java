package aicoder.assist.lights;


import aicoder.assist.api.BoolSetting;
import aicoder.assist.api.Category;
import aicoder.assist.api.ColorSetting;
import aicoder.assist.api.DoubleSetting;
import aicoder.assist.api.EventHandler;
import aicoder.assist.api.Events.DoAttackEvent;
import aicoder.assist.api.Module;
import aicoder.assist.api.Setting;
import aicoder.assist.api.SettingColor;
import aicoder.assist.api.SettingGroup;
import aicoder.assist.gfx.Color;

import java.util.ArrayList;
import java.util.List;

/**
 * When you hit a player, their hitbox shows for a moment as a pane of frosted glass in two colors, one at
 * the feet shading into the other at the head, and then fades away. It stays on the player while it fades,
 * so it moves with them as they are knocked back.
 *
 * <p>Here a hit is the attack key going down with a living thing under the crosshair; whether the blow
 * landed is not known on this side.
 */
public class HitBox extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<SettingColor> color1 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-1")
        .description("Color at the bottom of the box.")
        .defaultValue(new SettingColor(255, 110, 180, 255))
        .build()
    );

    private final Setting<SettingColor> color2 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-2")
        .description("Color at the top of the box.")
        .defaultValue(new SettingColor(120, 190, 255, 255))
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

    private final Setting<Double> speed = sgGeneral.add(new DoubleSetting.Builder()
        .name("fade-speed")
        .description("How fast the box fades. 1 takes one second; 2 takes half a second.")
        .defaultValue(1.5)
        .range(0.1, 10)
        .sliderRange(0.2, 5)
        .build()
    );

    private final Setting<Boolean> edges = sgGeneral.add(new BoolSetting.Builder()
        .name("edges")
        .description("Draws the edges of the box as well as its faces.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> onlyPlayers = sgGeneral.add(new BoolSetting.Builder()
        .name("only-players")
        .description("Only when what you hit is a player. Off: any living thing.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> throughWalls = sgGeneral.add(new BoolSetting.Builder()
        .name("through-walls")
        .description("Shows the box through blocks.")
        .defaultValue(false)
        .build()
    );

    private static final class Shown {
        // The game's own entity, only ever handed back to Scene
        Object target;
        // Where the box was last seen, kept for when the target is gone before the fade ends
        double x, y, z, halfWidth, height, age;
    }

    private final List<Shown> shown = new ArrayList<>();
    private final Color low = new Color(), high = new Color(), mid = new Color();
    private final double[] box = new double[5];

    public HitBox() {
        super(Category.LIGHTS, "hit-box", "The hitbox of a player you hit shows as frosted glass and fades away.");
    }

    @Override
    public void onDeactivate() {
        shown.clear();
    }

    @EventHandler
    private void onAttack(DoAttackEvent event) {
        // The living thing under the crosshair as the attack key goes down
        Object target = Scene.targetEntity();
        if (target == null || onlyPlayers.get() && !Scene.isPlayer(target)) return;

        // Hitting the same one again starts its box over rather than stacking a second on top
        for (Shown s : shown) {
            if (s.target == target) {
                s.age = 0;
                return;
            }
        }
        Shown s = new Shown();
        s.target = target;
        shown.add(s);
    }

    @EventHandler
    private void onRender(DrawEvent event) {
        if (shown.isEmpty()) return;
        Glow.strength = intensity.get();
        Renderer3D r = throughWalls.get() ? event.renderer : event.depthRenderer;

        for (int i = shown.size() - 1; i >= 0; i--) {
            Shown s = shown.get(i);
            s.age += event.frameTime * speed.get();
            if (s.age >= 1) {
                shown.remove(i);
                continue;
            }
            // {x, y, z, half width, height}; left as it was when the target is gone before the fade ends
            if (s.target != null && Scene.box(s.target, event.tickDelta, box)) {
                s.x = box[0];
                s.y = box[1];
                s.z = box[2];
                s.halfWidth = box[3];
                s.height = box[4];
            } else {
                s.target = null;
            }
            if (s.height <= 0) continue;
            draw(r, s, 1 - s.age * s.age);
        }
    }

    private void draw(Renderer3D r, Shown s, double fade) {
        Color a = color1.get(), b = color2.get();
        // A touch larger than the real box, so its faces do not flicker against the player's own
        double w = s.halfWidth + 0.02;
        double x0 = s.x - w, x1 = s.x + w, z0 = s.z - w, z1 = s.z + w, y0 = s.y - 0.01, y1 = s.y + s.height + 0.02;

        // Two passes over the same faces: the color, then milk over it, which is what reads as frosted glass
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0) {
                Glow.mix(low, a, b, 0, 0.34 * fade);
                Glow.mix(high, a, b, 1, 0.34 * fade);
            } else {
                Glow.milk(low, a, 0.85, 0.14 * fade);
                Glow.milk(high, b, 0.85, 0.14 * fade);
            }
            Glow.quad(r, x0, y0, z0, low, x0, y1, z0, high, x1, y1, z0, high, x1, y0, z0, low);
            Glow.quad(r, x0, y0, z1, low, x0, y1, z1, high, x1, y1, z1, high, x1, y0, z1, low);
            Glow.quad(r, x0, y0, z0, low, x0, y1, z0, high, x0, y1, z1, high, x0, y0, z1, low);
            Glow.quad(r, x1, y0, z0, low, x1, y1, z0, high, x1, y1, z1, high, x1, y0, z1, low);
            Glow.quad(r, x0, y1, z0, high, x0, y1, z1, high, x1, y1, z1, high, x1, y1, z0, high);
            Glow.quad(r, x0, y0, z0, low, x0, y0, z1, low, x1, y0, z1, low, x1, y0, z0, low);
        }

        if (!edges.get()) return;
        Glow.milk(low, a, 0.45, 0.95 * fade);
        Glow.milk(high, b, 0.45, 0.95 * fade);
        // Uprights in the blend of the two; the two rings are each one color
        Glow.milk(mid, Glow.mix(mid, a, b, 0.5, 1), 0.45, 0.95 * fade);
        r.line(x0, y0, z0, x0, y1, z0, mid);
        r.line(x1, y0, z0, x1, y1, z0, mid);
        r.line(x0, y0, z1, x0, y1, z1, mid);
        r.line(x1, y0, z1, x1, y1, z1, mid);
        ring(r, x0, x1, z0, z1, y0, low);
        ring(r, x0, x1, z0, z1, y1, high);
    }

    private static void ring(Renderer3D r, double x0, double x1, double z0, double z1, double y, Color c) {
        r.line(x0, y, z0, x1, y, z0, c);
        r.line(x1, y, z0, x1, y, z1, c);
        r.line(x1, y, z1, x0, y, z1, c);
        r.line(x0, y, z1, x0, y, z0, c);
    }
}
