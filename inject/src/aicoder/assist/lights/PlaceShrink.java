package aicoder.assist.lights;

import aicoder.assist.api.BoolSetting;
import aicoder.assist.api.Category;
import aicoder.assist.api.ColorSetting;
import aicoder.assist.api.DoubleSetting;
import aicoder.assist.api.EventHandler;
import aicoder.assist.api.Events.TickEvent;
import aicoder.assist.api.Module;
import aicoder.assist.api.Setting;
import aicoder.assist.api.SettingColor;
import aicoder.assist.api.SettingGroup;
import aicoder.assist.gfx.Color;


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
        super(Category.LIGHTS, "place-shrink", "A filled cube around each block you place shrinks into it and vanishes.");
    }

    @Override
    public void onDeactivate() {
        clicks.clear();
        placed.clear();
    }

    /** A right click on a block that has not been looked at again yet: the two cells it could fill, and what was in them. */
    private static final class Click {
        final int[] cells;
        final boolean[] wasSolid = new boolean[2];
        final int[] wasKind = new int[2];
        int ticks;

        Click(int[] cells) {
            this.cells = cells;
        }
    }

    private final List<Click> clicks = new ArrayList<>();
    private static PlaceShrink instance;

    /**
     * From the game's own right click on a block, before it acts: {x, y, z} of the block clicked and of
     * the cell against the face clicked. Every click comes by here, however many there are in one tick,
     * so fast clicking misses nothing; and only your own clicks do.
     */
    public static void clicked(int[] cells) {
        if (instance == null) instance = Lights.get(PlaceShrink.class);
        if (instance == null || !instance.isActive() || !Scene.ready()) return;
        instance.settle();
        Click click = new Click(cells);
        for (int i = 0; i < 2; i++) {
            click.wasKind[i] = Scene.kind(cells[i * 3], cells[i * 3 + 1], cells[i * 3 + 2]);
            click.wasSolid[i] = Scene.solid(cells[i * 3], cells[i * 3 + 1], cells[i * 3 + 2]);
        }
        instance.clicks.add(click);
    }

    /** Looks again at the cells of earlier clicks: an empty cell that now holds a block, or a plant that is now a solid block, was a placement. */
    private void settle() {
        for (int n = clicks.size() - 1; n >= 0; n--) {
            Click click = clicks.get(n);
            for (int i = 0; i < 2; i++) {
                int x = click.cells[i * 3], y = click.cells[i * 3 + 1], z = click.cells[i * 3 + 2];
                boolean now = i == 1 ? click.wasKind[i] != 2 && Scene.kind(x, y, z) == 2 : !click.wasSolid[i] && Scene.solid(x, y, z);
                if (!now) continue;
                Placed p = new Placed();
                p.x = x + 0.5;
                p.y = y + 0.5;
                p.z = z + 0.5;
                placed.add(p);
                clicks.remove(n);
                break;
            }
        }
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (!Scene.ready()) {
            clicks.clear();
            return;
        }
        settle();
        // A click that placed nothing (a door opened, no block in hand) is forgotten after a moment
        for (int n = clicks.size() - 1; n >= 0; n--) if (++clicks.get(n).ticks > 3) clicks.remove(n);
    }

    @EventHandler
    private void onRender(DrawEvent event) {
        settle();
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
