package aicoder.lights;

import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.renderer.Renderer3D;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.ColorSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * Stands in for the game's own mace smash effect. Where the game would throw up its burst of block dust
 * (a mace hit landed while falling), a wide ring spreads along the ground from under the target instead.
 * It lies flat, level with the ground, and reaches further than the ring of an ordinary hit (Hit Wave).
 * A mace hit that is not a smash has no dust in the game, and gets no ring here either.
 */
public class MaceWave extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<SettingColor> color1 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-1")
        .description("Color of the front of the ring.")
        .defaultValue(new SettingColor(255, 200, 110, 255))
        .build()
    );

    private final Setting<SettingColor> color2 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-2")
        .description("Color it trails off into behind the front.")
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
        .defaultValue(5.5)
        .range(1, 24)
        .sliderRange(1, 16)
        .build()
    );

    private final Setting<Double> thickness = sgGeneral.add(new DoubleSetting.Builder()
        .name("thickness")
        .description("Width of the ring, in blocks.")
        .defaultValue(1.4)
        .range(0.1, 6)
        .sliderRange(0.2, 4)
        .build()
    );

    private final Setting<Double> duration = sgGeneral.add(new DoubleSetting.Builder()
        .name("duration")
        .description("Seconds a ring takes to spread and fade.")
        .defaultValue(0.7)
        .range(0.15, 4)
        .sliderRange(0.2, 3)
        .build()
    );

    private final Setting<Boolean> hideParticles = sgGeneral.add(new BoolSetting.Builder()
        .name("hide-particles")
        .description("Leaves out the game's own block dust, so the ring takes its place. Off: both show.")
        .defaultValue(true)
        .build()
    );

    private static final class Wave {
        double x, y, z, age;
    }

    private final List<Wave> waves = new ArrayList<>();
    private final Color tmp = new Color();
    private static MaceWave instance;

    public MaceWave() {
        super(LightsAddon.CATEGORY, "mace-wave", "A wide ring along the ground in place of the dust of a mace smash.");
    }

    @Override
    public void onDeactivate() {
        waves.clear();
    }

    /**
     * From the game's own code for the smash effect (through a mixin), with the block the target stood on.
     * Returns true when the game's dust should be left out.
     */
    public static boolean smash(BlockPos ground) {
        if (Modules.get() == null) return false;
        if (instance == null) instance = Modules.get().get(MaceWave.class);
        if (instance == null || !instance.isActive()) return false;

        Wave wave = new Wave();
        wave.x = ground.getX() + 0.5;
        wave.y = ground.getY() + 1.06;
        wave.z = ground.getZ() + 0.5;
        instance.waves.add(wave);
        return instance.hideParticles.get();
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (waves.isEmpty()) return;
        Glow.strength = intensity.get();
        Renderer3D r = event.depthRenderer;

        for (int i = waves.size() - 1; i >= 0; i--) {
            Wave wave = waves.get(i);
            wave.age += event.frameTime / duration.get();
            if (wave.age >= 1) {
                waves.remove(i);
                continue;
            }
            draw(r, wave, wave.age, 1);
            // Two fainter rings follow the first, like ripples
            if (wave.age > 0.14) draw(r, wave, wave.age - 0.14, 0.5);
            if (wave.age > 0.28) draw(r, wave, wave.age - 0.28, 0.28);
        }
    }

    private void draw(Renderer3D r, Wave wave, double t, double strength) {
        double reach = radius.get() * Glow.easeOut(t), fade = (1 - Math.pow(t, 2.2)) * strength;
        double width = Math.min(reach, thickness.get() * (1 - 0.3 * t));
        Color a = color1.get(), b = color2.get();

        // The body: nothing at its inner edge, the second color through the middle, the first at the front
        double middle = reach - width * 0.45;
        band(r, wave, reach - width, middle, 0, 0, (out, angle, outer) -> Glow.mix(out, b, b, 0, outer ? 0.4 * fade : 0));
        band(r, wave, middle, reach, 0, 0, (out, angle, outer) -> Glow.mix(out, b, a, outer ? 1 : 0, outer ? 0.75 * fade : 0.4 * fade));
        // Frost over the front half, and the rim
        band(r, wave, middle, reach, 0, 0, (out, angle, outer) -> Glow.milk(out, a, 0.8, outer ? 0.24 * fade : 0));
        band(r, wave, reach - Math.min(width, 0.06), reach, 0, 0, (out, angle, outer) -> Glow.milk(out, a, 0.55, 0.9 * fade));
        // A low lip standing on the front, so the ring has an edge when seen from the side
        double lip = 0.35 * (1 - 0.6 * t) * strength;
        band(r, wave, reach, reach, 0, lip, (out, angle, outer) -> Glow.mix(out, a, b, 0.3, outer ? 0 : 0.5 * fade));
    }

    private void band(Renderer3D r, Wave wave, double inner, double outer, double innerLift, double outerLift, Glow.RingPaint paint) {
        Glow.band(r, wave.x, wave.y, wave.z, 1, 0, 0, 0, 0, 1, inner, outer, innerLift, outerLift, 0, 1, 0, 72, paint);
    }
}
