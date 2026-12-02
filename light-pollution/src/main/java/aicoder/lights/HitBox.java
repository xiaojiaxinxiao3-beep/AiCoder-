package aicoder.lights;

import meteordevelopment.meteorclient.events.entity.player.AttackEntityEvent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.renderer.Renderer3D;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.ColorSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * When you hit a player, their hitbox shows for a moment as a pane of frosted glass in two colors, one at
 * the feet shading into the other at the head, and then fades away. It stays on the player while it fades,
 * so it moves with them as they are knocked back.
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
        LivingEntity target;
        // Where the box was last seen, kept for when the target is gone before the fade ends
        double x, y, z, halfWidth, height, age;
    }

    private final List<Shown> shown = new ArrayList<>();
    private final Color low = new Color(), high = new Color();

    public HitBox() {
        super(LightsAddon.CATEGORY, "hit-box", "The hitbox of a player you hit shows as frosted glass and fades away.");
    }

    @Override
    public void onDeactivate() {
        shown.clear();
    }

    @EventHandler
    private void onAttack(AttackEntityEvent event) {
        if (!(event.entity instanceof LivingEntity target)) return;
        if (onlyPlayers.get() && !(target instanceof PlayerEntity)) return;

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
    private void onRender(Render3DEvent event) {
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
            if (s.target != null && s.target.isAlive() && !s.target.isRemoved()) {
                Vec3d pos = s.target.getLerpedPos(event.tickDelta);
                s.x = pos.x;
                s.y = pos.y;
                s.z = pos.z;
                s.halfWidth = s.target.getWidth() / 2;
                s.height = s.target.getHeight();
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
        // Uprights shade from one color to the other; the two rings are each one color
        r.line(x0, y0, z0, x0, y1, z0, low, high);
        r.line(x1, y0, z0, x1, y1, z0, low, high);
        r.line(x0, y0, z1, x0, y1, z1, low, high);
        r.line(x1, y0, z1, x1, y1, z1, low, high);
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
