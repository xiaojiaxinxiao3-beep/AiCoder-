package aicoder.assist.lights;

import aicoder.assist.Client;
import aicoder.assist.Names;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/**
 * Everything the light modules ask of the game, so the modules themselves are the same source for every
 * game version. This is the Scene for 1.8.9: no changing the sky's own color, and no totems.
 */
public final class Scene {
    private Scene() {
    }

    /** Whether this version can change the sky's own color, and whether it has totems. */
    public static final boolean SKY = false, TOTEMS = false, MACE = false;

    private static final Minecraft mc = Client.mc.real();
    /** The camera, and the player's feet as drawn this frame. */
    public static final Vec cam = new Vec(), player = new Vec();
    /** What vertex positions are measured from when they are handed to the game: here, the feet of whoever the view follows. */
    public static double originX, originY, originZ;
    /** The camera's right and up, for shapes that face it. */
    public static final float[] right = new float[3], up = new float[3];
    private static final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
    private static int cloudsBefore = -1;
    private static java.lang.reflect.Field minePos, mineProgress, mineOthers;

    public static boolean ready() {
        return mc.thePlayer != null && mc.theWorld != null;
    }

    /** Reads the camera for this frame. False when there is no world to draw in. */
    static boolean begin(float tickDelta) {
        Entity view = mc.getRenderViewEntity();
        if (!ready() || view == null) return false;
        originX = view.lastTickPosX + (view.posX - view.lastTickPosX) * tickDelta;
        originY = view.lastTickPosY + (view.posY - view.lastTickPosY) * tickDelta;
        originZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * tickDelta;
        // Where the camera is from there: the eyes in first person, behind or in front of the head otherwise
        Vec3 offset = ActiveRenderInfo.getPosition();
        cam.x = originX + offset.xCoord;
        cam.y = originY + offset.yCoord;
        cam.z = originZ + offset.zCoord;
        // The same five numbers the game turns its own particles to the camera with
        right[0] = ActiveRenderInfo.getRotationX();
        right[1] = 0;
        right[2] = ActiveRenderInfo.getRotationZ();
        up[0] = ActiveRenderInfo.getRotationYZ();
        up[1] = ActiveRenderInfo.getRotationXZ();
        up[2] = ActiveRenderInfo.getRotationXY();
        Entity p = mc.thePlayer;
        player.x = p.lastTickPosX + (p.posX - p.lastTickPosX) * tickDelta;
        player.y = p.lastTickPosY + (p.posY - p.lastTickPosY) * tickDelta;
        player.z = p.lastTickPosZ + (p.posZ - p.lastTickPosZ) * tickDelta;
        return true;
    }

    public static double x() {
        return mc.thePlayer.posX;
    }

    public static double y() {
        return mc.thePlayer.posY;
    }

    public static double z() {
        return mc.thePlayer.posZ;
    }

    public static double velY() {
        return mc.thePlayer.motionY;
    }

    public static boolean onGround() {
        return mc.thePlayer.onGround;
    }

    public static float yaw() {
        return mc.thePlayer.rotationYaw;
    }

    public static double height() {
        return mc.thePlayer.height;
    }

    /** How far the game draws at all, and how far its chunks reach, in blocks. */
    public static double far() {
        return viewBlocks() * 1.41;
    }

    public static double viewBlocks() {
        return mc.gameSettings.renderDistanceChunks * 16;
    }

    /** Whether something can stand on or bump into the block at this place. */
    public static boolean solid(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        net.minecraft.block.state.IBlockState state = mc.theWorld.getBlockState(pos);
        return state.getBlock().getCollisionBoundingBox(mc.theWorld, pos, state) != null;
    }

    public static boolean firstPerson() {
        return mc.gameSettings.thirdPersonView == 0;
    }

    /** The living thing under the crosshair as {x, y, z, height, 1 for a player}, or null. */
    public static double[] target() {
        MovingObjectPosition hit = mc.objectMouseOver;
        if (!ready() || hit == null || !(hit.entityHit instanceof EntityLivingBase)) return null;
        Entity target = hit.entityHit;
        return new double[]{target.posX, target.posY, target.posZ, target.height, target instanceof EntityPlayer ? 1 : 0};
    }

    /** The living thing under the crosshair itself, to follow afterwards with {@link #box}; or null. */
    public static Object targetEntity() {
        MovingObjectPosition hit = mc.objectMouseOver;
        if (!ready() || hit == null || !(hit.entityHit instanceof EntityLivingBase)) return null;
        return hit.entityHit;
    }

    public static boolean isPlayer(Object entity) {
        return entity instanceof EntityPlayer;
    }

    /** Writes {x, y, z, half width, height} of an entity from {@link #targetEntity} as it is between two ticks. False once it is gone. */
    public static boolean box(Object entity, float tickDelta, double[] out) {
        if (!(entity instanceof EntityLivingBase)) return false;
        EntityLivingBase living = (EntityLivingBase) entity;
        if (living.isDead || !living.isEntityAlive()) return false;
        out[0] = living.lastTickPosX + (living.posX - living.lastTickPosX) * tickDelta;
        out[1] = living.lastTickPosY + (living.posY - living.lastTickPosY) * tickDelta;
        out[2] = living.lastTickPosZ + (living.posZ - living.lastTickPosZ) * tickDelta;
        out[3] = living.width / 2;
        out[4] = living.height;
        return true;
    }

    /**
     * The block under the crosshair and the cell against the face looked at, as {x, y, z, x, y, z}, or
     * null when the crosshair is not on a block.
     */
    public static int[] aim() {
        MovingObjectPosition hit = mc.objectMouseOver;
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK || hit.getBlockPos() == null) return null;
        BlockPos at = hit.getBlockPos(), next = at.offset(hit.sideHit);
        return new int[]{at.getX(), at.getY(), at.getZ(), next.getX(), next.getY(), next.getZ()};
    }

    /** From the game's right click on a block, before it acts. */
    public static void clickedBlock(Object pos, Object side) {
        BlockPos at = (BlockPos) pos, next = at.offset((net.minecraft.util.EnumFacing) side);
        PlaceShrink.clicked(new int[]{at.getX(), at.getY(), at.getZ(), next.getX(), next.getY(), next.getZ()});
    }

    /** What is in a cell: 0 nothing, 1 only a liquid, 2 a block. */
    public static int kind(int x, int y, int z) {
        net.minecraft.block.material.Material material = mc.theWorld.getBlockState(new BlockPos(x, y, z)).getBlock().getMaterial();
        return material == net.minecraft.block.material.Material.air ? 0 : material.isLiquid() ? 1 : 2;
    }

    /** Whether the attack key itself is held. */
    public static boolean attackDown() {
        return mc.gameSettings.keyBindAttack.isKeyDown();
    }

    /** The block the player is mining as {x, y, z, progress 0..1}, or null. */
    public static double[] mining() {
        try {
            if (mc.playerController == null || !mc.playerController.getIsHittingBlock()) return null;
            if (minePos == null) {
                minePos = net.minecraft.client.multiplayer.PlayerControllerMP.class.getDeclaredField(Names.shared().get("PlayerControllerMP.currentBlock"));
                mineProgress = net.minecraft.client.multiplayer.PlayerControllerMP.class.getDeclaredField(Names.shared().get("PlayerControllerMP.curBlockDamageMP"));
                minePos.setAccessible(true);
                mineProgress.setAccessible(true);
            }
            BlockPos pos = (BlockPos) minePos.get(mc.playerController);
            return new double[]{pos.getX(), pos.getY(), pos.getZ(), mineProgress.getFloat(mc.playerController)};
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Blocks other players are mining, as far as the server has said: {miner's entity number, x, y, z, stage 0..9} each. */
    @SuppressWarnings("unchecked")
    public static void othersMining(java.util.List<int[]> out) {
        try {
            if (mineOthers == null) {
                mineOthers = net.minecraft.client.renderer.RenderGlobal.class.getDeclaredField(Names.shared().get("RenderGlobal.damagedBlocks"));
                mineOthers.setAccessible(true);
            }
            for (java.util.Map.Entry<Integer, net.minecraft.client.renderer.DestroyBlockProgress> entry
                : ((java.util.Map<Integer, net.minecraft.client.renderer.DestroyBlockProgress>) mineOthers.get(mc.renderGlobal)).entrySet()) {
                if (entry.getKey() == mc.thePlayer.getEntityId()) continue;
                BlockPos pos = entry.getValue().getPosition();
                out.add(new int[]{entry.getKey(), pos.getX(), pos.getY(), pos.getZ(), entry.getValue().getPartialBlockDamage()});
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Switches the game's clouds off, remembering what they were set to; false puts that back. */
    public static void hideClouds(boolean hide) {
        if (hide) {
            if (mc.gameSettings.clouds != 0) {
                cloudsBefore = mc.gameSettings.clouds;
                mc.gameSettings.clouds = 0;
            }
        } else if (cloudsBefore >= 0) {
            mc.gameSettings.clouds = cloudsBefore;
            cloudsBefore = -1;
        }
    }

    /** The mouse in GUI units, with the fraction the screens' own whole numbers drop. */
    public static double mouseX() {
        return Mouse.getX() * (double) new ScaledResolution(mc).getScaledWidth() / Math.max(1, mc.displayWidth);
    }

    public static double mouseY() {
        double tall = new ScaledResolution(mc).getScaledHeight();
        return tall - Mouse.getY() * tall / Math.max(1, mc.displayHeight);
    }

    /** Whether the open inventory screen has an item on the cursor. */
    public static boolean carrying() {
        return mc.thePlayer != null && mc.thePlayer.inventory.getItemStack() != null;
    }

    /**
     * Colored quads on the screen that is being drawn, in GUI units. The inventory screen draws with its
     * own top left corner as the origin; that shift is read back from the game's matrix and undone, so the
     * positions here stay whole-screen ones.
     */
    public static void gui(Object context, float[] xy, int[] argb, int vertices, float minX, float minY, float maxX, float maxY) {
        matrix.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, matrix);
        GlStateManager.pushMatrix();
        GlStateManager.translate(-matrix.get(12), -matrix.get(13), 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        GlStateManager.disableCull();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);

        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < vertices; i++) {
            int c = argb[i];
            buffer.pos(xy[i * 2], xy[i * 2 + 1], 0).color(c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24).endVertex();
        }
        tessellator.draw();

        // Back to how the screen had things for the items it draws next
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableCull();
        GlStateManager.enableDepth();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }
}
