package aicoder.assist;

import aicoder.assist.api.Events;
import aicoder.assist.compat.Keys;
import org.lwjgl.input.Keyboard;

import java.lang.reflect.Field;

/**
 * What the patched game methods call. Nothing here may throw: it runs inside the game's own methods.
 * This is the 1.8.9 set: the tick, every key event and every frame.
 */
public final class Hooks {
    private static final Events.Render3DEvent FRAME = new Events.Render3DEvent();
    private static final Events.DoAttackEvent ATTACK = new Events.DoAttackEvent();
    private static long lastFrame;
    private static float tickDelta;
    private static Field timer;

    private Hooks() {
    }

    public static void tick() {
        try {
            Client.mc.sync();
            Client.tick();
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    /** The game is about to look at the key event the keyboard has just handed it. */
    public static void key() {
        try {
            if (Keyboard.isRepeatEvent()) return;
            int key = Keys.glfw(Keyboard.getEventKey());
            if (key < 0) return;
            Client.mc.sync();
            Client.key(key, Keyboard.getEventKeyState());
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static void frame() {
        try {
            long now = System.nanoTime();
            FRAME.frameTime = lastFrame == 0 ? 0 : Math.min(0.25, (now - lastFrame) / 1e9);
            lastFrame = now;
            if (timer == null) {
                timer = net.minecraft.client.Minecraft.class.getDeclaredField(Names.shared().get("Minecraft.timer"));
                timer.setAccessible(true);
            }
            FRAME.tickDelta = ((net.minecraft.util.Timer) timer.get(Client.mc.real())).renderPartialTicks;
            tickDelta = FRAME.tickDelta;
            Client.mc.sync();
            Client.post(FRAME);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    /** The attack key went down (or is held): the game is about to act on what the crosshair is on. */
    public static void attack() {
        try {
            Client.mc.sync();
            Client.post(ATTACK);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    /** Inside the game's world drawing, just before the particles. */
    public static void world() {
        try {
            aicoder.assist.lights.Lights.world(tickDelta);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    /** An inventory screen is about to draw an item that is not in a slot: the one on the cursor. */
    public static void carried() {
        try {
            aicoder.assist.lights.DragTrail.draw(null, aicoder.assist.lights.Scene.carrying());
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    /** The game is about to right click a block. */
    public static void useBlock(Object pos, Object side) {
        try {
            aicoder.assist.lights.Scene.clickedBlock(pos, side);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }
}
