package aicoder.cruisemod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Takes off, climbs on fireworks, then travels with the "pitch 40" glide, which trades height for speed and back
 * and needs no fireworks at all.
 *
 * <pre>
 * [WALK_TO_SKY] -> TAKEOFF -> CLIMB -> CRUISE
 *                     ^________________|   landed, autoTakeoff on
 *                              ^_______|   sank too far below minHeight
 * </pre>
 */
public class Cruise {
    private enum State {
        WALK_TO_SKY,
        TAKEOFF,
        CLIMB,
        CRUISE
    }

    // The pitch 40 numbers, taken from Meteor Client's ElytraFly Pitch40 mode
    private static final float DIVE_PITCH = 37.72F;
    private static final float PULL_UP_PITCH = -54.77F;
    private static final float PULL_UP_SPEED = 5.45F;
    private static final float PUSH_DOWN_SPEED = 0.90F;
    /** Nose-down rate once above the band. At 0.90 the pull-up coasts 60 to 80 blocks past the top; this fast it is under 30. */
    private static final float OVERSHOOT_PUSH_DOWN_SPEED = 5.45F;

    /** How far below minHeight the player may sink before fireworks are used to get back up. */
    private static final int RECOVERY_MARGIN = 20;
    /** Blocks above minHeight at which the pull-up starts. Measured: the dive sinks about 3 more blocks. */
    private static final int PULL_UP_LEAD = 5;
    private static final int SKY_SEARCH_RADIUS = 32;
    /** One block of height difference is as bad as this many blocks of walking. */
    private static final int HEIGHT_COST = 8;
    /** Baritone reports "not pathing" while it is still calculating, so give it this long to start. */
    private static final int PATH_START_GRACE = 60;
    /** Coming down sooner than this after a takeoff means it hit something. */
    private static final int FAILED_TAKEOFF_TICKS = 60;
    private static final int MAX_FAILED_TAKEOFFS = 3;
    private static final int TAKEOFF_RETRY_DELAY = 20;

    private boolean active;
    private State state = State.TAKEOFF;
    private float lockedYaw;
    private Scan scan;

    private boolean pitchingDown = true;
    private float pitch = DIVE_PITCH;

    private int ticksSinceFirework;
    private int ticksSinceFlyPacket;
    private int ticksPathing;
    private int ticksSinceTakeoff;
    private int takeoffDelay;
    private int failedTakeoffs;
    private boolean startedPathing;
    private boolean warnedNoSky;
    private boolean announcedScanDone;

    private Minecraft mc;
    private LocalPlayer player;
    private Config config;

    public boolean isActive() {
        return active;
    }

    public Scan scan() {
        return scan;
    }

    public String stateName() {
        return switch (state) {
            case WALK_TO_SKY -> "走到空曠處";
            case TAKEOFF -> "起飛";
            case CLIMB -> "爬升";
            case CRUISE -> "巡航";
        };
    }

    public void enable(Minecraft mc) {
        if (mc.player == null) return;

        active = true;
        startedPathing = false;
        warnedNoSky = false;
        ticksSinceFirework = 1000;
        ticksSinceFlyPacket = 1000;
        ticksSinceTakeoff = 1000;
        takeoffDelay = 0;
        failedTakeoffs = 0;
        lockedYaw = mc.player.getYRot();

        // Turned on mid-flight: skip the takeoff. CLIMB hands over to CRUISE by itself when already high enough.
        state = mc.player.isFallFlying() ? State.CLIMB : State.TAKEOFF;
        Chat.info(mc, "鞘翅巡航：開啟");
    }

    /** @param reason shown to the player in red, or null for a plain "off" */
    public void disable(Minecraft mc, String reason) {
        if (!active) return;

        active = false;
        stopPathing();

        if (reason != null) Chat.error(mc, reason);
        Chat.info(mc, "鞘翅巡航：關閉");
    }

    /** Starts sweeping the configured area. @param startLeg 0 for a fresh scan, the saved leg to resume one */
    public void startScan(Minecraft mc, int corner, int startLeg) {
        Config config = CruiseMod.config;

        scan = new Scan(config, corner, mc.player.getX(), mc.player.getZ(), startLeg);
        announcedScanDone = false;
        config.scanStartCorner = corner;
        config.scanLeg = scan.leg();
        config.save();
    }

    public void stopScan() {
        scan = null;
    }

    public void tick(Minecraft mc) {
        this.mc = mc;
        this.player = mc.player;
        this.config = CruiseMod.config;

        ticksSinceFirework++;
        ticksSinceFlyPacket++;
        ticksSinceTakeoff++;

        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!chest.is(Items.ELYTRA)) {
            disable(mc, "胸甲欄沒有鞘翅。");
            return;
        }

        int durabilityLeft = chest.getMaxDamage() - chest.getDamageValue();
        if (durabilityLeft <= config.minElytraDurability) {
            disable(mc, "鞘翅耐久只剩 " + durabilityLeft + "，已停止。");
            return;
        }

        switch (state) {
            case WALK_TO_SKY -> tickWalkToSky();
            case TAKEOFF -> tickTakeoff();
            case CLIMB -> tickClimb();
            case CRUISE -> tickCruise();
        }
    }

    // WALK_TO_SKY

    private void tickWalkToSky() {
        ticksPathing++;

        boolean arrived = hasOpenSky(player.blockPosition()) && player.onGround();
        boolean gaveUp = !Baritone.isPathing() && ticksPathing > PATH_START_GRACE;

        if (!arrived && !gaveUp) return;

        stopPathing();
        if (!arrived) warnNoSky("走不到空曠處，直接在這裡嘗試起飛。");
        state = State.TAKEOFF;
    }

    /** @return true when the walk was started and the state changed */
    private boolean startWalkToSky() {
        if (!config.useBaritone || !Baritone.isAvailable()) return false;

        BlockPos target = findOpenSky();
        if (target == null) return false;

        // A column goal, not a block goal: "next to the block" can still be under the edge of the roof
        if (!Baritone.walkTo(target.getX(), target.getZ())) return false;

        Chat.info(mc, "頭頂有遮蔽，用 Baritone 走到 " + target.getX() + " " + target.getZ() + " 再起飛。");
        startedPathing = true;
        ticksPathing = 0;
        state = State.WALK_TO_SKY;
        return true;
    }

    /**
     * The nearest standable spot with nothing above it. Under a roof every column's surface is the roof itself,
     * so height difference is weighted heavily: a spot outside at the player's level beats the roof right overhead.
     */
    private BlockPos findOpenSky() {
        BlockPos origin = player.blockPosition();
        BlockPos best = null;
        double bestCost = Double.MAX_VALUE;

        for (int dx = -SKY_SEARCH_RADIUS; dx <= SKY_SEARCH_RADIUS; dx++) {
            for (int dz = -SKY_SEARCH_RADIUS; dz <= SKY_SEARCH_RADIUS; dz++) {
                if (dx * dx + dz * dz > SKY_SEARCH_RADIUS * SKY_SEARCH_RADIUS) continue;

                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                if (!mc.level.hasChunk(x >> 4, z >> 4)) continue;

                // First free block above the highest block that stops movement
                int y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                if (y <= mc.level.getMinY()) continue; // nothing to stand on

                // Water and lava count as motion blocking, but you cannot take off from them
                if (!mc.level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty()) continue;

                double cost = Math.sqrt(dx * dx + dz * dz) + HEIGHT_COST * Math.abs(y - origin.getY());
                if (cost < bestCost) {
                    bestCost = cost;
                    best = new BlockPos(x, y, z);
                }
            }
        }

        return best;
    }

    /** Nothing that stops movement at or above this position. Unlike canSeeSky(), glass and leaves count as a roof. */
    private boolean hasOpenSky(BlockPos pos) {
        return mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY();
    }

    private void stopPathing() {
        if (!startedPathing) return;

        startedPathing = false;
        Baritone.stop();
    }

    private void warnNoSky(String message) {
        if (warnedNoSky) return;

        warnedNoSky = true;
        Chat.warn(mc, message);
    }

    // TAKEOFF

    private void tickTakeoff() {
        if (player.isFallFlying()) {
            Chat.info(mc, "已升空，爬升到 Y " + config.top() + "。");
            useFirework();
            ticksSinceTakeoff = 0;
            state = State.CLIMB;
            return;
        }

        if (player.onGround()) {
            if (takeoffDelay > 0) {
                takeoffDelay--;
                return;
            }

            if (!hasOpenSky(player.blockPosition()) && !warnedNoSky) {
                if (startWalkToSky()) return;

                warnNoSky("頭頂有遮蔽，請走到空曠處；先直接嘗試起飛。");
            }

            steer();
            player.jumpFromGround();
            return;
        }

        steer();

        // Sent on the same tick as the jump, servers sometimes ignore this. Once falling it is accepted.
        if (player.getDeltaMovement().y < 0 && ticksSinceFlyPacket >= 5) {
            ticksSinceFlyPacket = 0;
            player.connection.send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
            player.startFallFlying();
        }
    }

    // CLIMB

    private void tickClimb() {
        if (landed()) return;

        if (player.getY() >= config.top()) {
            Chat.info(mc, "到達巡航高度，在 Y " + config.minHeight + "～" + config.top() + " 之間滑翔。");
            failedTakeoffs = 0;
            pitchingDown = true;
            pitch = player.getXRot();
            state = State.CRUISE;
            return;
        }

        steer();
        player.setXRot((float) config.climbPitch);

        // Only when the last boost has nearly run out, so none are wasted
        if (player.getDeltaMovement().length() < config.minClimbSpeed && ticksSinceFirework >= config.fireworkCooldown) {
            if (!useFirework()) disable(mc, "煙火用完了。");
        }
    }

    // CRUISE

    private void tickCruise() {
        if (landed()) return;

        int upper = config.top();
        // The dive carries on for a few blocks after the pull-up starts, so start that much early
        int lower = config.minHeight + PULL_UP_LEAD;
        double y = player.getY();

        if (y < config.minHeight - RECOVERY_MARGIN) {
            Chat.info(mc, "高度掉太多，用煙火爬回 Y " + upper + "。");
            state = State.CLIMB;
            return;
        }

        if (pitchingDown && y <= lower) pitchingDown = false;
        else if (!pitchingDown && y >= upper) pitchingDown = true;

        if (!pitchingDown) {
            // Pull up hard to turn the speed back into height
            pitch -= PULL_UP_SPEED;

            if (pitch < PULL_UP_PITCH) {
                pitch = PULL_UP_PITCH;
                pitchingDown = true;
            }
        } else if (pitch < DIVE_PITCH) {
            // Then ease back into the dive
            pitch = Math.min(pitch + (y >= upper ? OVERSHOOT_PUSH_DOWN_SPEED : PUSH_DOWN_SPEED), DIVE_PITCH);
        }

        steer();
        player.setXRot(pitch);
    }

    // Shared

    /** Handles touching down or losing the glide in the air. @return true when the state changed */
    private boolean landed() {
        if (player.isFallFlying() && !player.onGround()) return false;

        // Under a roof every attempt ends right back on the ground and costs a firework, so stop after a few
        if (ticksSinceTakeoff < FAILED_TAKEOFF_TICKS) {
            ticksSinceTakeoff = 1000;

            if (++failedTakeoffs >= MAX_FAILED_TAKEOFFS) {
                disable(mc, "連續 " + failedTakeoffs + " 次起飛失敗，頭頂是不是有東西？");
                return true;
            }
        }

        if (config.autoTakeoff) {
            takeoffDelay = TAKEOFF_RETRY_DELAY;
            Chat.info(mc, "已落地，重新起飛。");
            warnedNoSky = false;
            state = State.TAKEOFF;
        } else {
            disable(mc, null);
        }

        return true;
    }

    /** Turns towards the scan route or the chosen direction by the shortest way, a little per tick. */
    private void steer() {
        float target;

        if (scan != null) {
            int legBefore = scan.leg();
            target = scan.steer(player.getX(), player.getZ());

            if (scan.leg() != legBefore) {
                config.scanLeg = scan.leg();
                config.save();
                if (scan.leg() % 2 == 1) Chat.info(mc, "掃圖：第 " + scan.pass() + "/" + scan.passCount() + " 趟。");
            }

            if (scan.finished() && !announcedScanDone) {
                announcedScanDone = true;
                config.scanLeg = -1;
                config.save();

                if (config.afterScan.equals("stop")) {
                    scan = null;
                    disable(mc, "掃圖完成。");
                    return;
                }

                Chat.info(mc, "掃圖完成，在終點上空繞圈等待。輸入 /cruise off 停止。");
            }
        } else if (config.direction.equals("locked")) {
            target = lockedYaw;
        } else if (config.direction.equals("yaw")) {
            target = (float) config.yaw;
        } else {
            return;
        }

        float current = player.getYRot();
        float difference = Mth.wrapDegrees(target - current);
        float step = (float) config.turnSpeed;
        // The waiting circle is wide; joining it with a hard turn would cost a firework for nothing
        if (scan != null && scan.finished()) step = Math.min(step, 1);

        player.setYRot(current + Mth.clamp(difference, -step, step));
    }

    /** @return false when there is no firework to use */
    private boolean useFirework() {
        if (player.getOffhandItem().is(Items.FIREWORK_ROCKET)) {
            mc.gameMode.useItem(player, InteractionHand.OFF_HAND);
            Compat.swing(mc, InteractionHand.OFF_HAND);
            ticksSinceFirework = 0;
            return true;
        }

        Inventory inventory = player.getInventory();
        int slot = findFirework(inventory, 0, 9);

        if (slot == -1 && config.replenishFireworks && player.containerMenu == player.inventoryMenu) {
            int stored = findFirework(inventory, 9, 36);

            if (stored != -1) {
                // Into an empty hotbar slot when there is one, else swapped with the last
                slot = 8;
                for (int i = 0; i < 9; i++) {
                    if (inventory.getItem(i).isEmpty()) {
                        slot = i;
                        break;
                    }
                }

                // In the player's own inventory screen, main inventory slots have the same id as their index
                Compat.swapWithHotbar(mc, stored, slot);
            }
        }

        if (slot == -1) return false;

        // Hold the firework just for this use. useItem tells the server about the switch first; the switch back goes out next tick.
        int previous = inventory.getSelectedSlot();
        inventory.setSelectedSlot(slot);
        mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
        Compat.swing(mc, InteractionHand.MAIN_HAND);
        inventory.setSelectedSlot(previous);

        ticksSinceFirework = 0;
        return true;
    }

    private static int findFirework(Inventory inventory, int from, int to) {
        for (int i = from; i < to; i++) {
            if (inventory.getItem(i).is(Items.FIREWORK_ROCKET)) return i;
        }

        return -1;
    }
}
