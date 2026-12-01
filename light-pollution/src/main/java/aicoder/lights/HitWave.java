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

import java.util.ArrayList;
import java.util.List;

/**
 * Each hit you land sends a ring out from the target. It is a full circle, but lit like a sword wave: bright
 * and thick on the side the blow travels towards, thinning and fading round to the back, with a sharp
 * leading edge and a soft trailing one.
 */
public class HitWave extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<SettingColor> color1 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-1")
        .description("Color of the leading side of the ring.")
        .defaultValue(new SettingColor(255, 240, 190, 255))
        .build()
    );

    private final Setting<SettingColor> color2 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-2")
        .description("Color it blends into towards the back.")
        .defaultValue(new SettingColor(255, 90, 150, 255))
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

    private final Setting<Double> radius = sgGeneral.add(new DoubleSetting.Builder()
        .name("radius")
        .description("How far the ring spreads, in blocks.")
        .defaultValue(2.2)
        .range(0.5, 12)
        .sliderRange(0.5, 8)
        .build()
    );

    private final Setting<Double> thickness = sgGeneral.add(new DoubleSetting.Builder()
        .name("thickness")
        .description("Width of the ring at its leading side, in blocks.")
        .defaultValue(0.8)
        .range(0.05, 3)
        .sliderRange(0.1, 2)
        .build()
    );

    private final Setting<Double> duration = sgGeneral.add(new DoubleSetting.Builder()
        .name("duration")
        .description("Seconds a ring takes to spread and fade.")
        .defaultValue(0.5)
        .range(0.15, 3)
        .sliderRange(0.15, 2)
        .build()
    );

    private final Setting<Boolean> tilt = sgGeneral.add(new BoolSetting.Builder()
        .name("tilt")
        .description("Leans each ring a little to one side, like a slash. Off: always level.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> onlyPlayers = sgGeneral.add(new BoolSetting.Builder()
        .name("only-players")
        .description("Only when the thing you hit is a player.")
        .defaultValue(false)
        .build()
    );

    private static final class Wave {
        double x, y, z, age;
        // Unit vectors: towards where the blow goes, across it, and the ring's own up
        double fx, fy, fz, sx, sy, sz, nx, ny, nz;
    }

    private final List<Wave> waves = new ArrayList<>();
    private final Color tmp = new Color();
    private int count;

    public HitWave() {
        super(LightsAddon.CATEGORY, "hit-wave", "A ring spreads from whatever you hit, lit like a sword wave.");
    }

    @Override
    public void onDeactivate() {
        waves.clear();
    }

    @EventHandler
    private void onAttack(AttackEntityEvent event) {
        if (!(event.entity instanceof LivingEntity target) || mc.player == null) return;
        if (onlyPlayers.get() && !(target instanceof PlayerEntity)) return;

        Wave wave = new Wave();
        wave.x = target.getX();
        wave.y = target.getY() + target.getHeight() * 0.55;
        wave.z = target.getZ();

        double yaw = Math.toRadians(mc.player.getYaw());
        wave.fx = -Math.sin(yaw);
        wave.fz = Math.cos(yaw);
        // Lean alternates left and right from one hit to the next
        double lean = tilt.get() ? Math.toRadians((count++ % 2 == 0 ? 1 : -1) * (14 + 10 * Math.random())) : 0;
        wave.sx = -wave.fz * Math.cos(lean);
        wave.sy = Math.sin(lean);
        wave.sz = wave.fx * Math.cos(lean);
        // up = across x forward
        wave.nx = wave.sy * wave.fz - wave.sz * wave.fy;
        wave.ny = wave.sz * wave.fx - wave.sx * wave.fz;
        wave.nz = wave.sx * wave.fy - wave.sy * wave.fx;
        waves.add(wave);
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        Renderer3D r = event.depthRenderer;
        Glow.strength = intensity.get();
        for (int i = waves.size() - 1; i >= 0; i--) {
            Wave wave = waves.get(i);
            wave.age += event.frameTime / duration.get();
            if (wave.age >= 1) {
                waves.remove(i);
                continue;
            }
            draw(r, wave);
        }
    }

    private void draw(Renderer3D r, Wave w) {
        double t = w.age, reach = radius.get() * Glow.easeOut(t), fade = 1 - Math.pow(t, 2.2);
        double width = Math.min(reach, thickness.get() * (1 - 0.35 * t));
        Color a = color1.get(), b = color2.get();
        // The whole ring drifts the way the blow went, so its front runs ahead of its back
        double push = reach * 0.22;
        double cx = w.x + w.fx * push, cy = w.y, cz = w.z + w.fz * push;

        // Body: soft at the trailing (inner) edge, strongest along the leading one, dimming round to the back
        band(r, w, cx, cy, cz, reach - width, reach, (out, angle, outer) -> {
            double g = front(angle);
            Glow.mix(out, b, a, g, outer ? (0.2 + 0.75 * Math.pow(g, 1.4)) * fade : 0);
        });
        // The blade: an extra edge outside the ring that only exists near the front
        band(r, w, cx, cy, cz, reach, reach + width * 0.6, (out, angle, outer) -> {
            double g = front(angle);
            Glow.milk(out, Glow.mix(tmp, b, a, g, 1), 0.5, outer ? 0 : 0.9 * Math.pow(g, 2.5) * fade);
        });
        // Seen from the side a flat ring is only a line, so the leading edge also stands up as a curved sheet,
        // brightest along its middle and fading above and below: the part that reads as a slash in the air
        double tall = width * 0.55;
        Glow.band(r, cx, cy, cz, w.fx, w.fy, w.fz, w.sx, w.sy, w.sz, reach, reach, -tall, 0, w.nx, w.ny, w.nz, 64, (out, angle, outer) -> {
            double g = front(angle);
            Glow.mix(out, b, a, g, outer ? (0.08 + 0.8 * g * g) * fade : 0);
        });
        Glow.band(r, cx, cy, cz, w.fx, w.fy, w.fz, w.sx, w.sy, w.sz, reach, reach, 0, tall, w.nx, w.ny, w.nz, 64, (out, angle, outer) -> {
            double g = front(angle);
            Glow.mix(out, b, a, g, outer ? 0 : (0.08 + 0.8 * g * g) * fade);
        });
        // Frost over the outer half, and the rim itself
        band(r, w, cx, cy, cz, reach - width * 0.5, reach, (out, angle, outer) -> {
            double g = front(angle);
            Glow.milk(out, Glow.mix(tmp, b, a, g, 1), 0.8, outer ? (0.1 + 0.3 * g) * fade : 0);
        });
        band(r, w, cx, cy, cz, reach - Math.min(width, 0.04), reach, (out, angle, outer) -> {
            double g = front(angle);
            Glow.milk(out, Glow.mix(tmp, b, a, g, 1), 0.6, (0.4 + 0.6 * g) * fade);
        });
    }

    private void band(Renderer3D r, Wave w, double cx, double cy, double cz, double inner, double outer, Glow.RingPaint paint) {
        Glow.band(r, cx, cy, cz, w.fx, w.fy, w.fz, w.sx, w.sy, w.sz, inner, outer, 0, 0, w.nx, w.ny, w.nz, 64, paint);
    }

    /** 1 at the point of the ring the blow travels towards, 0 directly behind. */
    private static double front(double angle) {
        return 0.5 + 0.5 * Math.cos(Math.PI * 2 * angle);
    }
}
