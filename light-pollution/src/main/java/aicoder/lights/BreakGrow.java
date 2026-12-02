package aicoder.lights;

import meteordevelopment.meteorclient.events.entity.player.BreakBlockEvent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.mixin.ClientPlayerInteractionManagerAccessor;
import meteordevelopment.meteorclient.mixin.WorldRendererAccessor;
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
import net.minecraft.entity.player.BlockBreakingInfo;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The opposite of Place Shrink. While you mine a block, a filled cube grows out from its middle in step
 * with how far along you are; it reaches the size of the block at the moment the block breaks, and then
 * pops outwards and is gone. The game's own cracks can be hidden so the cube is the only sign of progress.
 * Blocks that other players are mining get the same cube.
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

    private final Setting<Boolean> hideCracks = sgGeneral.add(new BoolSetting.Builder()
        .name("hide-cracks")
        .description("Hides the game's own cracks on blocks being mined, so the cube takes their place.")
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
        BlockPos pos;
        double shown;
        boolean seen;
    }

    private final Map<Integer, Other> watched = new HashMap<>();

    private static BreakGrow instance;

    private final List<Pop> pops = new ArrayList<>();
    private final Color side = new Color(), line = new Color();
    private BlockPos mining;
    private double shown;

    public BreakGrow() {
        super(LightsAddon.CATEGORY, "break-grow", "A filled cube grows inside the block you are mining and pops when it breaks.");
    }

    /** Asked (through a mixin) each time the game is about to draw cracks on a block. */
    public static boolean cracksHidden() {
        if (Modules.get() == null) return false;
        if (instance == null) instance = Modules.get().get(BreakGrow.class);
        return instance != null && instance.isActive() && instance.hideCracks.get();
    }

    @Override
    public void onDeactivate() {
        pops.clear();
        watched.clear();
        mining = null;
    }

    /** The block gave way (or, in creative, went at once): the cube finishes at full size and pops. */
    @EventHandler
    private void onBreak(BreakBlockEvent event) {
        Pop p = new Pop();
        p.x = event.blockPos.getX() + 0.5;
        p.y = event.blockPos.getY() + 0.5;
        p.z = event.blockPos.getZ() + 0.5;
        pops.add(p);
        if (event.blockPos.equals(mining)) mining = null;
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.interactionManager == null) return;
        Glow.strength = intensity.get();
        Renderer3D r = throughWalls.get() ? event.renderer : event.depthRenderer;

        if (mc.interactionManager.isBreakingBlock()) {
            ClientPlayerInteractionManagerAccessor manager = (ClientPlayerInteractionManagerAccessor) mc.interactionManager;
            BlockPos pos = manager.meteor$getCurrentBreakingBlockPos();
            double progress = Glow.clamp01(manager.meteor$getBreakingProgress());
            if (pos != null && !pos.equals(mining)) {
                mining = pos.toImmutable();
                shown = 0;
            }
            if (mining != null) {
                // Progress arrives in steps, once a tick; the cube glides between them
                shown += (progress - shown) * Math.min(1, event.frameTime * 18);
                cube(r, mining.getX() + 0.5, mining.getY() + 0.5, mining.getZ() + 0.5, 0.502 * shown, 0.35 + 0.65 * shown);
            }
        } else {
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
        if (!others.get() || mc.world == null || mc.player == null) {
            watched.clear();
            return;
        }
        for (Other other : watched.values()) other.seen = false;

        for (BlockBreakingInfo info : ((WorldRendererAccessor) mc.worldRenderer).meteor$getBlockBreakingInfos().values()) {
            // Your own mining is in the table too; it is drawn above, from finer numbers
            if (info.getActorId() == mc.player.getId()) continue;
            Other other = watched.get(info.getActorId());
            if (other == null || !other.pos.equals(info.getPos())) {
                other = new Other();
                other.pos = info.getPos().toImmutable();
                watched.put(info.getActorId(), other);
            }
            other.seen = true;
            double progress = Glow.clamp01((info.getStage() + 1) / 10.0);
            other.shown += (progress - other.shown) * Math.min(1, frameTime * 6);
            cube(r, other.pos.getX() + 0.5, other.pos.getY() + 0.5, other.pos.getZ() + 0.5, 0.502 * other.shown, 0.35 + 0.65 * other.shown);
        }

        for (Iterator<Other> it = watched.values().iterator(); it.hasNext(); ) {
            Other other = it.next();
            if (other.seen) continue;
            if (mc.world.getBlockState(other.pos).isAir()) {
                Pop p = new Pop();
                p.x = other.pos.getX() + 0.5;
                p.y = other.pos.getY() + 0.5;
                p.z = other.pos.getZ() + 0.5;
                pops.add(p);
            }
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
