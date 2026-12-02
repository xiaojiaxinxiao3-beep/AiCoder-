package aicoder.assist.lights;

import aicoder.assist.Client;
import aicoder.assist.Names;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.reflect.Field;
import java.util.Arrays;

/**
 * Everything the light modules ask of the game, so the modules themselves are the same source for every
 * game version. There is one Scene per supported version (this is the one for 1.21.11).
 */
public final class Scene {
    private Scene() {
    }

    /** Whether this version can change the sky's own color, and whether it has totems. */
    public static final boolean SKY = true, TOTEMS = true, MACE = true;

    private static final Minecraft mc = Client.mc;
    /** The camera, and the player's feet as drawn this frame. */
    public static final Vec cam = new Vec(), player = new Vec();
    /** What vertex positions are measured from when they are handed to the game: here, the camera. */
    public static double originX, originY, originZ;
    /** The camera's right and up, for shapes that face it. */
    public static final float[] right = new float[3], up = new float[3];
    static final Quaternionf rotation = new Quaternionf();
    private static final Vector3f axis = new Vector3f();
    private static final BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
    private static CloudStatus cloudsBefore;
    private static Field levelState, guiState, minePos, mineProgress, mineOthers;

    public static boolean ready() {
        return mc.player != null && mc.level != null;
    }

    /** Reads the camera for this frame. False when there is no world to draw in. */
    static boolean begin(float tickDelta) {
        if (!ready()) return false;
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 p = camera.position();
        cam.x = originX = p.x;
        cam.y = originY = p.y;
        cam.z = originZ = p.z;
        rotation.set(camera.rotation());
        axis.set(1, 0, 0).rotate(rotation);
        right[0] = axis.x;
        right[1] = axis.y;
        right[2] = axis.z;
        axis.set(0, 1, 0).rotate(rotation);
        up[0] = axis.x;
        up[1] = axis.y;
        up[2] = axis.z;
        Vec3 feet = mc.player.getPosition(tickDelta);
        player.x = feet.x;
        player.y = feet.y;
        player.z = feet.z;
        return true;
    }

    public static double x() {
        return mc.player.getX();
    }

    public static double y() {
        return mc.player.getY();
    }

    public static double z() {
        return mc.player.getZ();
    }

    public static double velY() {
        return mc.player.getDeltaMovement().y;
    }

    public static boolean onGround() {
        return mc.player.onGround();
    }

    public static float yaw() {
        return mc.player.getYRot();
    }

    public static double height() {
        return mc.player.getBbHeight();
    }

    /** How far the game draws at all, and how far its chunks reach, in blocks. */
    public static double far() {
        return mc.gameRenderer.getDepthFar();
    }

    public static double viewBlocks() {
        return mc.gameRenderer.getRenderDistance();
    }

    /** Whether something can stand on or bump into the block at this place. */
    public static boolean solid(int x, int y, int z) {
        cell.set(x, y, z);
        return !mc.level.getBlockState(cell).getCollisionShape(mc.level, cell).isEmpty();
    }

    public static boolean firstPerson() {
        return mc.options.getCameraType().isFirstPerson();
    }

    /** The living thing under the crosshair as {x, y, z, height, 1 for a player}, or null. */
    public static double[] target() {
        if (!ready() || !(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity target)) return null;
        return new double[]{target.getX(), target.getY(), target.getZ(), target.getBbHeight(), target instanceof Player ? 1 : 0};
    }

    /** The living thing under the crosshair itself, to follow afterwards with {@link #box}; or null. */
    public static Object targetEntity() {
        if (!ready() || !(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity target)) return null;
        return target;
    }

    public static boolean isPlayer(Object entity) {
        return entity instanceof Player;
    }

    /** Writes {x, y, z, half width, height} of an entity from {@link #targetEntity} as it is between two ticks. False once it is gone. */
    public static boolean box(Object entity, float tickDelta, double[] out) {
        if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isRemoved()) return false;
        Vec3 at = living.getPosition(tickDelta);
        out[0] = at.x;
        out[1] = at.y;
        out[2] = at.z;
        out[3] = living.getBbWidth() / 2;
        out[4] = living.getBbHeight();
        return true;
    }

    /** The game is about to throw up the dust of a mace smash at this block. True to leave the dust out. */
    public static boolean smash(Object level, Object pos) {
        if (!(level instanceof net.minecraft.client.multiplayer.ClientLevel) || !(pos instanceof BlockPos at)) return false;
        return MaceWave.smash(at.getX(), at.getY(), at.getZ());
    }

    /**
     * The block under the crosshair and the cell against the face looked at, as {x, y, z, x, y, z}, or
     * null when the crosshair is not on a block.
     */
    public static int[] aim() {
        if (!(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit) || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return null;
        BlockPos at = hit.getBlockPos(), next = at.relative(hit.getDirection());
        return new int[]{at.getX(), at.getY(), at.getZ(), next.getX(), next.getY(), next.getZ()};
    }

    /** From the game's right click on a block, before it acts. */
    public static void clickedBlock(Object result) {
        net.minecraft.world.phys.BlockHitResult hit = (net.minecraft.world.phys.BlockHitResult) result;
        BlockPos at = hit.getBlockPos(), next = at.relative(hit.getDirection());
        PlaceShrink.clicked(new int[]{at.getX(), at.getY(), at.getZ(), next.getX(), next.getY(), next.getZ()});
    }

    /** What is in a cell: 0 nothing, 1 only a liquid, 2 a block. */
    public static int kind(int x, int y, int z) {
        cell.set(x, y, z);
        net.minecraft.world.level.block.state.BlockState state = mc.level.getBlockState(cell);
        return state.isAir() ? 0 : state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock ? 1 : 2;
    }

    /** Whether the attack key itself is held. */
    public static boolean attackDown() {
        return mc.options.keyAttack.isDown();
    }

    /** The block the player is mining as {x, y, z, progress 0..1}, or null. */
    public static double[] mining() {
        try {
            if (mc.gameMode == null || !mc.gameMode.isDestroying()) return null;
            if (minePos == null) {
                minePos = net.minecraft.client.multiplayer.MultiPlayerGameMode.class.getDeclaredField(Names.shared().get("MultiPlayerGameMode.destroyBlockPos"));
                mineProgress = net.minecraft.client.multiplayer.MultiPlayerGameMode.class.getDeclaredField(Names.shared().get("MultiPlayerGameMode.destroyProgress"));
                minePos.setAccessible(true);
                mineProgress.setAccessible(true);
            }
            BlockPos pos = (BlockPos) minePos.get(mc.gameMode);
            return new double[]{pos.getX(), pos.getY(), pos.getZ(), mineProgress.getFloat(mc.gameMode)};
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Blocks other players are mining, as far as the server has said: {miner's entity number, x, y, z, stage 0..9} each. */
    @SuppressWarnings("unchecked")
    public static void othersMining(java.util.List<int[]> out) {
        try {
            if (mineOthers == null) {
                mineOthers = LevelRenderer.class.getDeclaredField(Names.shared().get("LevelRenderer.destroyingBlocks"));
                mineOthers.setAccessible(true);
            }
            for (net.minecraft.server.level.BlockDestructionProgress info : ((java.util.Map<Integer, net.minecraft.server.level.BlockDestructionProgress>) mineOthers.get(mc.levelRenderer)).values()) {
                if (info.getId() == mc.player.getId()) continue;
                BlockPos pos = info.getPos();
                out.add(new int[]{info.getId(), pos.getX(), pos.getY(), pos.getZ(), info.getProgress()});
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Switches the game's clouds off, remembering what they were set to; false puts that back. */
    public static void hideClouds(boolean hide) {
        if (hide) {
            CloudStatus now = mc.options.cloudStatus().get();
            if (now != CloudStatus.OFF) {
                cloudsBefore = now;
                mc.options.cloudStatus().set(CloudStatus.OFF);
            }
        } else if (cloudsBefore != null) {
            mc.options.cloudStatus().set(cloudsBefore);
            cloudsBefore = null;
        }
    }

    /** The mouse in GUI units, with the fraction the screens' own whole numbers drop. */
    public static double mouseX() {
        return mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / Math.max(1, mc.getWindow().getScreenWidth());
    }

    public static double mouseY() {
        return mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / Math.max(1, mc.getWindow().getScreenHeight());
    }

    /** Whether the open inventory screen has an item on the cursor. */
    public static boolean carrying() {
        return mc.screen instanceof AbstractContainerScreen<?> screen && !screen.getMenu().getCarried().isEmpty();
    }

    /** One batch of quads handed to the game's GUI renderer, positions in GUI units. */
    private record Quads(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2f pose, float[] xy, int[] argb, int vertices,
                         ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer consumer) {
            for (int i = 0; i < vertices; i++) consumer.addVertexWith2DPose(pose, xy[i * 2], xy[i * 2 + 1]).setColor(argb[i]);
        }
    }

    /** Colored quads on the screen that is being drawn, in GUI units. {@code context} is the game's GuiGraphics. */
    public static void gui(Object context, float[] xy, int[] argb, int vertices, float minX, float minY, float maxX, float maxY) {
        try {
            GuiGraphics graphics = (GuiGraphics) context;
            if (guiState == null) {
                guiState = GuiGraphics.class.getDeclaredField(Names.shared().get("GuiGraphics.guiRenderState"));
                guiState.setAccessible(true);
            }
            Matrix3x2f pose = new Matrix3x2f(graphics.pose());
            int left = (int) Math.floor(minX), top = (int) Math.floor(minY);
            ScreenRectangle bounds = new ScreenRectangle(left, top, (int) Math.ceil(maxX) - left, (int) Math.ceil(maxY) - top).transformMaxBounds(pose);
            ((GuiRenderState) guiState.get(graphics)).submitGuiElement(
                new Quads(RenderPipelines.GUI, TextureSetup.noTexture(), pose, Arrays.copyOf(xy, vertices * 2), Arrays.copyOf(argb, vertices), vertices, null, bounds));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** From the game's sky drawing, each frame: the aurora's sky color and stars are written over what the game worked out. */
    public static void sky(Object levelRenderer) throws ReflectiveOperationException {
        int color = SkyAurora.sky();
        float stars = SkyAurora.stars();
        if (color < 0 && stars < 0) return;
        if (levelState == null) {
            for (Field field : LevelRenderer.class.getDeclaredFields()) {
                if (field.getType() == LevelRenderState.class) levelState = field;
            }
            levelState.setAccessible(true);
        }
        LevelRenderState state = (LevelRenderState) levelState.get(levelRenderer);
        if (color >= 0) state.skyRenderState.skyColor = 0xFF000000 | color;
        if (stars >= 0) state.skyRenderState.starBrightness = Math.max(state.skyRenderState.starBrightness, stars);
    }

    /** From the game's handling of an entity event. It comes by twice, first on the network thread; only the second counts. */
    public static void entityEvent(Object packet) {
        if (!mc.isSameThread() || mc.level == null || !(packet instanceof ClientboundEntityEventPacket event) || event.getEventId() != 35) return;
        Entity entity = event.getEntity(mc.level);
        if (entity instanceof Player p) TotemSoul.popped(p.getX(), p.getY(), p.getZ(), p.getBbHeight(), p.yBodyRot, p == mc.player);
    }
}
