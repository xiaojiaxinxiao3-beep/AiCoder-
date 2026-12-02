package aicoder.lights;

import meteordevelopment.meteorclient.events.entity.player.PlaceBlockEvent;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Each block you place is wrapped for a moment in a filled cube, which then shrinks into the middle of the
 * block and is gone. The cube is always the size of a full block, even around a slab or a fence: the
 * block's own shape was tried first and looked odd.
 */
public class PlaceShrink extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<SettingColor> fill = sgGeneral.add(new ColorSetting.Builder()
        .name("fill-color")
        .description("Color the cube is filled with.")
        .defaultValue(new SettingColor(120, 220, 255, 255))
        .build()
    );

    private final Setting<SettingColor> edge = sgGeneral.add(new ColorSetting.Builder()
        .name("edge-color")
        .description("Color of its edges.")
        .defaultValue(new SettingColor(200, 130, 255, 255))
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
        .name("shrink-speed")
        .description("How fast the cube shrinks. 1 takes one second; 2 takes half a second.")
        .defaultValue(1.4)
        .range(0.1, 10)
        .sliderRange(0.2, 5)
        .build()
    );

    private final Setting<Boolean> edges = sgGeneral.add(new BoolSetting.Builder()
        .name("edges")
        .description("Draws the edges of the cube as well as its faces.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> throughWalls = sgGeneral.add(new BoolSetting.Builder()
        .name("through-walls")
        .description("Shows the cube through blocks. Off, most of it is hidden inside the block you just placed.")
        .defaultValue(true)
        .build()
    );

    private static final class Placed {
        double x, y, z, age;
    }

    private final List<Placed> placed = new ArrayList<>();
    private final Color side = new Color(), line = new Color();

    public PlaceShrink() {
        super(LightsAddon.CATEGORY, "place-shrink", "A filled cube around each block you place shrinks into it and vanishes.");
    }

    @Override
    public void onDeactivate() {
        placed.clear();
    }

    @EventHandler
    private void onPlace(PlaceBlockEvent event) {
        Placed p = new Placed();
        p.x = event.blockPos.getX() + 0.5;
        p.y = event.blockPos.getY() + 0.5;
        p.z = event.blockPos.getZ() + 0.5;
        placed.add(p);
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (placed.isEmpty()) return;
        Glow.strength = intensity.get();
        Renderer3D r = throughWalls.get() ? event.renderer : event.depthRenderer;

        for (int i = placed.size() - 1; i >= 0; i--) {
            Placed p = placed.get(i);
            p.age += event.frameTime * speed.get();
            if (p.age >= 1) {
                placed.remove(i);
                continue;
            }

            // Always a plain cube the size of a full block, whatever was placed. It leaves slowly, then faster.
            double t = p.age, half = 0.502 * (1 - t * t * (3 - 2 * t)), fade = 1 - Math.pow(t, 3);
            Glow.milk(side, fill.get(), 0.25, 0.42 * fade);
            Glow.milk(line, edge.get(), 0.3, 0.95 * fade);
            r.boxSides(p.x - half, p.y - half, p.z - half, p.x + half, p.y + half, p.z + half, side, 0);
            if (edges.get()) r.boxLines(p.x - half, p.y - half, p.z - half, p.x + half, p.y + half, p.z + half, line, 0);
        }
    }
}
