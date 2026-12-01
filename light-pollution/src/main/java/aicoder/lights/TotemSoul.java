package aicoder.lights;

import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.ParticleEvent;
import meteordevelopment.meteorclient.renderer.Renderer3D;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.ColorSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.entity.fakeplayer.FakePlayerEntity;
import meteordevelopment.meteorclient.utils.render.WireframeEntityRenderer;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.particle.ParticleTypes;

import java.util.ArrayList;
import java.util.List;

/**
 * When a totem goes off, a copy of that player, frozen in the pose of that instant, lifts off and drifts
 * upwards while it fades: milky glass filling the silhouette (no glow around it), a thin outline, and a few motes of light leaving with it.
 */
public class TotemSoul extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<SettingColor> fill = sgGeneral.add(new ColorSetting.Builder()
        .name("fill-color")
        .description("Color of the glass the soul is made of.")
        .defaultValue(new SettingColor(150, 225, 255, 255))
        .build()
    );

    private final Setting<SettingColor> edge = sgGeneral.add(new ColorSetting.Builder()
        .name("edge-color")
        .description("Color of its outline and of the motes.")
        .defaultValue(new SettingColor(200, 150, 255, 255))
        .build()
    );

    private final Setting<Double> opacity = sgGeneral.add(new DoubleSetting.Builder()
        .name("opacity")
        .description("How thick the color of the glass is. Low is faint; 1 is nearly solid.")
        .defaultValue(0.65)
        .range(0.05, 1)
        .sliderRange(0.05, 1)
        .build()
    );

    private final Setting<Double> duration = sgGeneral.add(new DoubleSetting.Builder()
        .name("duration")
        .description("Seconds until the soul is gone.")
        .defaultValue(2.6)
        .range(0.3, 10)
        .sliderRange(0.5, 6)
        .build()
    );

    private final Setting<Double> rise = sgGeneral.add(new DoubleSetting.Builder()
        .name("rise")
        .description("How high it floats before it is gone, in blocks.")
        .defaultValue(3.2)
        .range(0, 12)
        .sliderRange(0, 8)
        .build()
    );

    private final Setting<Boolean> motes = sgGeneral.add(new BoolSetting.Builder()
        .name("motes")
        .description("Small lights that leave with the soul.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> vanillaParticles = sgGeneral.add(new BoolSetting.Builder()
        .name("vanilla-particles")
        .description("Keeps the game's own green and yellow totem particles. Off: only the soul shows.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> self = sgGeneral.add(new BoolSetting.Builder()
        .name("self")
        .description("Also for your own totems. Your own soul is only drawn in third person, so it does not cover your view.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> throughWalls = sgGeneral.add(new BoolSetting.Builder()
        .name("through-walls")
        .description("Draws souls over everything, so they show through blocks.")
        .defaultValue(false)
        .build()
    );

    private final List<Integer> popped = new ArrayList<>();
    private final List<Soul> souls = new ArrayList<>();
    private final Color sideColor = new Color(), lineColor = new Color(), tmp = new Color();

    public TotemSoul() {
        super(LightsAddon.CATEGORY, "totem-soul", "A glass copy of a player rises and fades where their totem went off.");
    }

    @Override
    public void onDeactivate() {
        synchronized (popped) {
            popped.clear();
        }
        souls.clear();
    }

    /** Arrives on the network thread, so only the entity's number is kept; the copy is made while drawing. */
    @EventHandler
    private void onPacket(PacketEvent.Receive event) {
        if (!(event.packet instanceof EntityStatusS2CPacket packet) || packet.getStatus() != EntityStatuses.USE_TOTEM_OF_UNDYING || mc.world == null) return;
        Entity entity = packet.getEntity(mc.world);
        if (entity == null) return;
        synchronized (popped) {
            popped.add(entity.getId());
        }
    }

    /** The game's own totem burst is a stream of single particles; each one can be turned away here. */
    @EventHandler
    private void onParticle(ParticleEvent event) {
        if (!vanillaParticles.get() && event.particle.getType() == ParticleTypes.TOTEM_OF_UNDYING) event.cancel();
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.world == null) return;
        synchronized (popped) {
            for (int id : popped) {
                if (!(mc.world.getEntityById(id) instanceof PlayerEntity player)) continue;
                if (player == mc.player && !self.get()) continue;
                souls.add(new Soul(player));
            }
            popped.clear();
        }
        if (souls.isEmpty()) return;

        Glow.frame();
        // This module has its own opacity setting instead
        Glow.strength = 1;
        // Meteor's entity outline renderer always draws with the event's see-through renderer; lending it
        // the depth-tested one for the moment keeps souls behind walls
        Renderer3D usual = event.renderer;
        if (!throughWalls.get()) event.renderer = event.depthRenderer;
        try {
            for (int i = souls.size() - 1; i >= 0; i--) {
                if (souls.get(i).render(event)) souls.remove(i);
            }
        } finally {
            event.renderer = usual;
        }
    }

    private class Soul extends FakePlayerEntity {
        private final boolean own;
        private final double startX, startY, startZ, tall;
        private double age;

        Soul(PlayerEntity player) {
            // Nothing in its hands or on its body: the soul is the figure alone
            super(player, "soul", 20, false);
            own = player == mc.player;
            startX = player.getX();
            startY = player.getY();
            startZ = player.getZ();
            tall = player.getHeight();

            // The pose of this instant: stance, the arm mid-swing, the legs mid-stride
            setPose(player.getPose());
            setSneaking(player.isSneaking());
            handSwinging = player.handSwinging;
            handSwingTicks = player.handSwingTicks;
            handSwingProgress = player.handSwingProgress;
            lastHandSwingProgress = player.handSwingProgress;
            preferredHand = player.preferredHand;
            // The stride has no setter: two updates that land on the same speed and the same place in the cycle
            float stride = player.limbAnimator.getSpeed(), cycle = player.limbAnimator.getAnimationProgress();
            limbAnimator.setSpeed(0);
            limbAnimator.updateLimbs(cycle - stride, 1, 1);
            limbAnimator.setSpeed(stride);
            limbAnimator.updateLimbs(stride, 1, 1);
        }

        /** No name plate over a soul. */
        @Override
        public boolean shouldRenderName() {
            return false;
        }

        @Override
        public boolean isCustomNameVisible() {
            return false;
        }

        /** True once it is gone. */
        boolean render(Render3DEvent event) {
            age += event.frameTime / duration.get();
            if (age >= 1) return true;
            if (own && mc.options.getPerspective().isFirstPerson()) return false;

            // Slow to leave, then steady
            double lift = rise.get() * age * age * (3 - 2 * age) * 0.5 + rise.get() * age * 0.5;
            double y = startY + lift;
            setPosition(startX, y, startZ);
            lastX = lastRenderX = startX;
            lastY = lastRenderY = y;
            lastZ = lastRenderZ = startZ;

            double fade = 1 - Math.pow(age, 1.8), solid = opacity.get();
            double scale = 1 + 0.1 * age;

            // The shape is the player's own silhouette. The light is inside it, not around it: a milky fill
            // on every face, and only a thin line to keep the edges readable
            Glow.milk(sideColor, fill.get(), 0.25, solid * fade);
            Glow.milk(lineColor, edge.get(), 0.3, Math.min(1, solid * 0.9) * fade);
            WireframeEntityRenderer.render(event, this, scale, sideColor, lineColor, ShapeMode.Both);

            if (motes.get()) motes(event.renderer, y, fade);
            return false;
        }

        private void motes(Renderer3D r, double y, double fade) {
            for (int i = 0; i < 16; i++) {
                // Fixed per mote: where around the body it starts, how fast it climbs, when it appears
                double seed = i * 0.618034, start = (seed * 3) % 0.5;
                double t = (age - start * 0.6) / 0.6;
                if (t <= 0 || t >= 1) continue;
                double angle = seed * Math.PI * 2 + age * (1.5 + (i % 3)), reach = 0.25 + 0.3 * ((i * 7) % 5) / 4.0 + 0.25 * t;
                double my = y + tall * ((i * 5) % 9) / 9.0 + t * (0.8 + 0.5 * (i % 4));
                double glow = Math.sin(Math.PI * t) * fade;
                double x = startX + Math.cos(angle) * reach, z = startZ + Math.sin(angle) * reach;
                Glow.dot(r, x, my, z, 0.11, i % 2 == 0 ? edge.get() : fill.get(), 0.35 * glow);
                Glow.dot(r, x, my, z, 0.045, Glow.milk(tmp, i % 2 == 0 ? edge.get() : fill.get(), 0.8, 1), 0.95 * glow);
            }
        }
    }
}
