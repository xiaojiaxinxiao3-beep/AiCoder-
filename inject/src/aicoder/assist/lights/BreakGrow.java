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
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The opposite of Place Shrink. While you mine a block, a filled cube grows out from its middle in step
 * with how far along you are; it reaches the size of the block at the moment the block breaks, and then
 * pops outwards and is gone. Blocks that other players are mining get the same cube.
 */
public class BreakGrow extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<SettingColor> fill = sgGeneral.add(new ColorSetting.Builder()
        .name("fill-color")
        .description("Color the cube is filled with.")
        .defaultValue(new SettingColor(255, 130, 190, 255))
        .build()
    );

    private final Setting<SettingColor> edge = sgGeneral.add(new ColorSetting.Builder()
        .name("edge-color")
        .description("Color of its edges.")
        .defaultValue(new SettingColor(140, 200, 255, 255))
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

    private final Setting<Double> pop = sgGeneral.add(new DoubleSetting.Builder()
        .name("pop-speed")
        .description("How fast the cube pops and fades once the block is gone. 1 takes one second; 4 takes a quarter of one.")
        .defaultValue(4)
        .range(0.5, 20)
        .sliderRange(1, 10)
        .build()
    );

    private final Setting<Boolean> edges = sgGeneral.add(new BoolSetting.Builder()
        .name("edges")
        .description("Draws the edges of the cube as well as its faces.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> others = sgGeneral.add(new BoolSetting.Builder()
        .name("others")
        .description("Also for blocks that other players are mining, as far as the server tells you about them.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> throughWalls = sgGeneral.add(new BoolSetting.Builder()
        .name("through-walls")
        .description("Shows the cube through blocks. Off, it is hidden inside the block until it has grown past its faces.")
        .defaultValue(true)
        .build()
    );

    private static final class Pop {
        double x, y, z, age;
    }

    /** A block someone else is mining. The server only reports ten steps of progress, so the cube glides between them. */
    private static final class Other {
        int x, y, z;
        double shown;
        boolean seen;
    }

    private final Map<Integer, Other> watched = new HashMap<>();
    private final List<int[]> reported = new ArrayList<>();
    private final List<Pop> pops = new ArrayList<>();
    private final Color side = new Color(), line = new Color();
    private int[] mining, aimed;
    private double shown;

    public BreakGrow() {
        super(Category.LIGHTS, "break-grow", "A filled cube grows inside the block you are mining and pops when it breaks.");
    }

    @Override
    public void onDeactivate() {
        pops.clear();
        watched.clear();
        mining = aimed = null;
    }

    private void pop(int x, int y, int z) {
        Pop p = new Pop();
        p.x = x + 0.5;
        p.y = y + 0.5;
        p.z = z + 0.5;
        pops.add(p);
    }

    /**
     * There is no word from the game that a block broke, so it is seen: the block the crosshair was on a
     * tick ago is gone while the attack key is down (in creative it goes at once), or the block being mined is gone.
     */
    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (!Scene.ready()) {
            aimed = mining = null;
            return;
        }
        if (mining != null && Scene.kind(mining[0], mining[1], mining[2]) != 2) {
            pop(mining[0], mining[1], mining[2]);
            if (aimed != null && aimed[0] == mining[0] && aimed[1] == mining[1] && aimed[2] == mining[2]) aimed = null;
            mining = null;
        }
        if (aimed != null && Scene.attackDown() && Scene.kind(aimed[0], aimed[1], aimed[2]) != 2) pop(aimed[0], aimed[1], aimed[2]);
        aimed = Scene.aim();
        if (aimed != null && Scene.kind(aimed[0], aimed[1], aimed[2]) != 2) aimed = null;
    }

    @EventHandler
    private void onRender(DrawEvent event) {
        Glow.strength = intensity.get();
        Renderer3D r = throughWalls.get() ? event.renderer : event.depthRenderer;

        // {x, y, z, progress 0..1} of the block being mined, or null
        double[] now = Scene.mining();
        if (now != null) {
            int x = (int) now[0], y = (int) now[1], z = (int) now[2];
            if (mining == null || mining[0] != x || mining[1] != y || mining[2] != z) {
                mining = new int[]{x, y, z};
                shown = 0;
            }
            // Progress arrives in steps, once a tick; the cube glides between them
            shown += (Glow.clamp01(now[3]) - shown) * Math.min(1, event.frameTime * 18);
            cube(r, x + 0.5, y + 0.5, z + 0.5, 0.502 * shown, 0.35 + 0.65 * shown);
        } else if (mining != null && Scene.kind(mining[0], mining[1], mining[2]) == 2) {
            // Let go before it broke
            mining = null;
        }

        others(r, event.frameTime);

        for (int i = pops.size() - 1; i >= 0; i--) {
            Pop p = pops.get(i);
            p.age += event.frameTime * pop.get();
            if (p.age >= 1) {
                pops.remove(i);
                continue;
            }
            cube(r, p.x, p.y, p.z, 0.502 * (1 + 0.22 * Glow.easeOut(p.age)), 1 - p.age * p.age);
        }
    }

    /**
     * Other players' mining. The game keeps what the server reports in a table, one entry per miner; an
     * entry that goes away over a block that is now gone was a block that broke, and gets the same pop.
     */
    private void others(Renderer3D r, double frameTime) {
        if (!others.get()) {
            watched.clear();
            return;
        }
        for (Other other : watched.values()) other.seen = false;
        reported.clear();
        // Each is {miner's entity number, x, y, z, stage 0..9}; your own mining is left out, it is drawn above from finer numbers
        Scene.othersMining(reported);
        for (int[] info : reported) {
            Other other = watched.get(info[0]);
            if (other == null || other.x != info[1] || other.y != info[2] || other.z != info[3]) {
                other = new Other();
                other.x = info[1];
                other.y = info[2];
                other.z = info[3];
                watched.put(info[0], other);
            }
            other.seen = true;
            double progress = Glow.clamp01((info[4] + 1) / 10.0);
            other.shown += (progress - other.shown) * Math.min(1, frameTime * 6);
            cube(r, other.x + 0.5, other.y + 0.5, other.z + 0.5, 0.502 * other.shown, 0.35 + 0.65 * other.shown);
        }
        for (Iterator<Other> it = watched.values().iterator(); it.hasNext(); ) {
            Other other = it.next();
            if (other.seen) continue;
            if (Scene.kind(other.x, other.y, other.z) == 0) pop(other.x, other.y, other.z);
            it.remove();
        }
    }

    private void cube(Renderer3D r, double x, double y, double z, double half, double fade) {
        if (half <= 0.002) return;
        Glow.milk(side, fill.get(), 0.25, 0.42 * fade);
        Glow.milk(line, edge.get(), 0.3, 0.95 * fade);
        r.boxSides(x - half, y - half, z - half, x + half, y + half, z + half, side, 0);
        if (edges.get()) r.boxLines(x - half, y - half, z - half, x + half, y + half, z + half, line, 0);
    }
}
