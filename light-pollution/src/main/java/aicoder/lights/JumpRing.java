package aicoder.lights;

import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.Renderer3D;
import meteordevelopment.meteorclient.settings.ColorSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * Each time you jump, a wave spreads out over the ground from where you left it. By default it is made of
 * small blocks: each lifts a translucent slab as the wave passes, starting right under your feet. The other shapes are one frame, square
 * or round: a flat band with a short wall standing on it.
 */
public class JumpRing extends Module {
    public enum Shape { Blocks, Square, Circle }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<SettingColor> color1 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-1")
        .description("First color. The two alternate around the ring.")
        .defaultValue(new SettingColor(80, 220, 255, 255))
        .build()
    );

    private final Setting<SettingColor> color2 = sgGeneral.add(new ColorSetting.Builder()
        .name("color-2")
        .description("Second color.")
        .defaultValue(new SettingColor(190, 110, 255, 255))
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
        .defaultValue(2.5)
        .range(0.5, 12)
        .sliderRange(0.5, 8)
        .build()
    );

    private final Setting<Shape> shape = sgGeneral.add(new EnumSetting.Builder<Shape>()
        .name("shape")
        .description("Blocks: the ring is made of many small blocks on the ground, each lifting as the wave passes under it. Square: one blocky frame. Circle: a round one.")
        .defaultValue(Shape.Blocks)
        .build()
    );

    private final Setting<Double> blockSize = sgGeneral.add(new DoubleSetting.Builder()
        .name("block-size")
        .description("Blocks shape: the size of each small block, in blocks. Smaller makes the ring rounder.")
        .defaultValue(0.25)
        .range(0.1, 1)
        .sliderRange(0.1, 1)
        .visible(() -> shape.get() == Shape.Blocks)
        .build()
    );

    private final Setting<Double> height = sgGeneral.add(new DoubleSetting.Builder()
        .name("height")
        .description("How tall the wall of the ring stands, in blocks. 0 leaves only the flat band.")
        .defaultValue(0.35)
        .range(0, 2)
        .sliderRange(0, 1.5)
        .build()
    );

    private final Setting<Double> thickness = sgGeneral.add(new DoubleSetting.Builder()
        .name("thickness")
        .description("Width of the band on the ground, in blocks.")
        .defaultValue(0.45)
        .range(0.05, 2)
        .sliderRange(0.1, 1.5)
        .build()
    );

    private final Setting<Double> duration = sgGeneral.add(new DoubleSetting.Builder()
        .name("duration")
        .description("Seconds a ring takes to spread and fade.")
        .defaultValue(0.8)
        .range(0.2, 4)
        .sliderRange(0.2, 3)
        .build()
    );

    private static final class Ring {
        double x, y, z, age;
    }

    private final List<Ring> rings = new ArrayList<>();
    private final Color tmp = new Color(), top = new Color(), low = new Color();
    private final net.minecraft.util.math.BlockPos.Mutable cell = new net.minecraft.util.math.BlockPos.Mutable();
    private boolean wasOnGround;

    public JumpRing() {
        super(LightsAddon.CATEGORY, "jump-ring", "A translucent frame spreads out over the ground each time you jump.");
    }

    @Override
    public void onDeactivate() {
        rings.clear();
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null) return;
        boolean onGround = mc.player.isOnGround();
        // Leaving the ground going up at jump speed is a jump; walking off an edge is not
        if (wasOnGround && !onGround && mc.player.getVelocity().y > 0.2) {
            Ring ring = new Ring();
            ring.x = mc.player.getX();
            ring.y = mc.player.getY() - mc.player.getVelocity().y + 0.03;
            ring.z = mc.player.getZ();
            rings.add(ring);
        }
        wasOnGround = onGround;
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (rings.isEmpty()) return;
        Glow.strength = intensity.get();
        int sides = shape.get() == Shape.Square ? 4 : 56;
        boolean blocks = shape.get() == Shape.Blocks;
        Renderer3D r = event.depthRenderer;

        for (int i = rings.size() - 1; i >= 0; i--) {
            Ring ring = rings.get(i);
            ring.age += event.frameTime / duration.get();
            if (ring.age >= 1) {
                rings.remove(i);
                continue;
            }
            if (blocks) {
                blocks(r, ring);
                continue;
            }
            draw(r, ring, ring.age, 1, sides);
            // A fainter echo a little behind the front
            if (ring.age > 0.18) draw(r, ring, ring.age - 0.18, 0.45, sides);
        }
    }

    private void draw(Renderer3D r, Ring ring, double t, double strength, int sides) {
        double reach = radius.get() * Glow.easeOut(t), fade = Math.pow(1 - t, 1.4) * strength;
        double w = Math.min(reach, thickness.get() * (1 - 0.4 * t)), h = height.get() * (1 - 0.6 * t) * strength;
        Color a = color1.get(), b = color2.get();
        double spin = t * 0.35;

        // The band on the ground: nothing at its inner edge, full at the outer one
        band(r, ring, reach - w, reach, 0, 0, sides, (out, angle, outer) -> Glow.mix(out, a, b, wave(angle + spin), outer ? 0.72 * fade : 0));
        // Milk over the outer half, and a bright rim: what makes it look like frosted glass and not paint
        band(r, ring, reach - w * 0.5, reach, 0, 0, sides, (out, angle, outer) -> Glow.milk(out, Glow.mix(tmp, a, b, wave(angle + spin), 1), 0.75, outer ? 0.22 * fade : 0));
        band(r, ring, reach - Math.min(w, 0.045), reach, 0, 0, sides, (out, angle, outer) -> Glow.milk(out, Glow.mix(tmp, a, b, wave(angle + spin), 1), 0.55, 0.85 * fade));

        if (h > 0.01) {
            // The wall on the outer edge, fading upwards, and a lower one on the inner edge
            band(r, ring, reach, reach, 0, h, sides, (out, angle, outer) -> Glow.mix(out, a, b, wave(angle + spin), outer ? 0 : 0.62 * fade));
            band(r, ring, reach, reach, 0, h * 0.35, sides, (out, angle, outer) -> Glow.milk(out, Glow.mix(tmp, a, b, wave(angle + spin), 1), 0.7, outer ? 0 : 0.2 * fade));
            double in = reach - w * 0.6;
            if (in > 0.02) band(r, ring, in, in, 0, h * 0.5, sides, (out, angle, outer) -> Glow.mix(out, b, a, wave(angle + spin), outer ? 0 : 0.28 * fade));
        }
    }

    /**
     * The ring as blocks: the ground is divided into small squares, and each one the wave is passing over
     * gets a translucent slab, tallest at the crest of the wave and sinking away behind it. A small gap is left between slabs so
     * the grid of blocks stays visible.
     */
    private void blocks(Renderer3D r, Ring ring) {
        double t = ring.age, reach = radius.get() * Glow.easeOut(t), fade = 1 - Math.pow(t, 2.4);
        double size = blockSize.get(), crest = Math.max(size * 2, thickness.get() * 1.6), tall = Math.max(0.03, height.get());
        Color a = color1.get(), b = color2.get();
        int oy = (int) Math.floor(ring.y + 0.5);
        // The small blocks sit on a grid of their own, lined up with the world
        int cx = (int) Math.floor(ring.x / size), cz = (int) Math.floor(ring.z / size);
        int span = (int) Math.ceil((reach + crest * 0.45) / size) + 1;

        for (int dx = -span; dx <= span; dx++) {
            for (int dz = -span; dz <= span; dz++) {
                double bx = (cx + dx) * size, bz = (cz + dz) * size;
                double ddx = bx + size / 2 - ring.x, ddz = bz + size / 2 - ring.z, d = Math.sqrt(ddx * ddx + ddz * ddz);
                // 1 on the crest, falling to 0 a little ahead of it and further behind it. The wave starts
                // right under the feet, so the first blocks to rise are the ones you jumped from.
                double off = d - reach, k = off > 0 ? 1 - off / (crest * 0.45) : 1 + off / crest;
                if (k <= 0) continue;
                k = k * k * (3 - 2 * k);

                int ground = ground((int) Math.floor(bx + size / 2), oy, (int) Math.floor(bz + size / 2));
                if (ground == Integer.MIN_VALUE) continue;

                double gap = size * 0.09, x0 = bx + gap, x1 = bx + size - gap, z0 = bz + gap, z1 = bz + size - gap;
                double y0 = ground + 0.01, y1 = y0 + tall * k, glow = k * fade;
                double tone = Glow.clamp01(d / Math.max(0.5, radius.get()));

                // Sides: full at the top edge, fading out towards the ground
                Glow.mix(top, a, b, tone, 0.5 * glow);
                Glow.mix(low, a, b, tone, 0.08 * glow);
                Glow.quad(r, x0, y0, z0, low, x0, y1, z0, top, x1, y1, z0, top, x1, y0, z0, low);
                Glow.quad(r, x0, y0, z1, low, x0, y1, z1, top, x1, y1, z1, top, x1, y0, z1, low);
                Glow.quad(r, x0, y0, z0, low, x0, y1, z0, top, x0, y1, z1, top, x0, y0, z1, low);
                Glow.quad(r, x1, y0, z0, low, x1, y1, z0, top, x1, y1, z1, top, x1, y0, z1, low);
                // Lid: the frosted pane. Color, then milk over it, then a pale line round its edge
                Glow.mix(top, a, b, tone, 0.55 * glow);
                Glow.quad(r, x0, y1, z0, top, x0, y1, z1, top, x1, y1, z1, top, x1, y1, z0, top);
                Glow.milk(top, Glow.mix(tmp, a, b, tone, 1), 0.8, 0.2 * glow);
                Glow.quad(r, x0, y1, z0, top, x0, y1, z1, top, x1, y1, z1, top, x1, y1, z0, top);
                Glow.milk(top, Glow.mix(tmp, a, b, tone, 1), 0.6, 0.8 * glow);
                r.line(x0, y1, z0, x1, y1, z0, top);
                r.line(x1, y1, z0, x1, y1, z1, top);
                r.line(x1, y1, z1, x0, y1, z1, top);
                r.line(x0, y1, z1, x0, y1, z0, top);
            }
        }
    }

    /** The height of the walkable surface in this column near {@code y}, or Integer.MIN_VALUE when there is none within reach. */
    private int ground(int x, int y, int z) {
        for (int dy = 1; dy >= -2; dy--) {
            cell.set(x, y + dy - 1, z);
            boolean floor = !mc.world.getBlockState(cell).getCollisionShape(mc.world, cell).isEmpty();
            cell.set(x, y + dy, z);
            boolean open = mc.world.getBlockState(cell).getCollisionShape(mc.world, cell).isEmpty();
            if (floor && open) return y + dy;
        }
        return Integer.MIN_VALUE;
    }

    private static void band(Renderer3D r, Ring ring, double inner, double outer, double innerLift, double outerLift, int sides, Glow.RingPaint paint) {
        Glow.band(r, ring.x, ring.y, ring.z, 1, 0, 0, 0, 0, 1, inner, outer, innerLift, outerLift, 0, 1, 0, sides, paint);
    }

    /** 0..1..0 twice around the ring, so each color shows on two opposite sides. */
    private static double wave(double angle) {
        return 0.5 - 0.5 * Math.cos(Math.PI * 4 * angle);
    }
}
