package aicoder.assist;

import aicoder.assist.api.Events;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;

/**
 * What the patched game methods call. Arguments arrive as Object so the inserted calls need no knowledge
 * of the game's class names. Nothing here may throw: it runs inside the game's own methods.
 */
public final class Hooks {
    private static final Events.DoAttackEvent ATTACK = new Events.DoAttackEvent();
    private static final Events.InteractBlockEvent USE_BLOCK = new Events.InteractBlockEvent();
    private static final Events.InteractItemEvent USE_ITEM = new Events.InteractItemEvent();
    private static final Events.EntityAddedEvent ENTITY = new Events.EntityAddedEvent();
    private static final Events.Render3DEvent FRAME = new Events.Render3DEvent();
    private static final Events.EntityStatusEvent STATUS = new Events.EntityStatusEvent();
    private static final Events.SystemMessageEvent MESSAGE = new Events.SystemMessageEvent();
    private static final Events.HudEvent HUD = new Events.HudEvent();
    private static long lastFrame;

    private Hooks() {
    }

    public static void tick() {
        try {
            Client.tick();
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static void attack() {
        try {
            Client.post(ATTACK);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static void useBlock(Object hand, Object hit) {
        try {
            // lights>
            aicoder.assist.lights.Scene.clickedBlock(hit);
            // <lights
            USE_BLOCK.hand = (InteractionHand) hand;
            USE_BLOCK.result = (BlockHitResult) hit;
            Client.post(USE_BLOCK);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static void useItem(Object hand) {
        try {
            USE_ITEM.hand = (InteractionHand) hand;
            Client.post(USE_ITEM);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static void entityAdded(Object entity) {
        try {
            ENTITY.entity = (Entity) entity;
            Client.post(ENTITY);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    /** A key went down, up or repeated. {@code action} is GLFW's: 1 is a press, 0 a release. */
    public static void key(int action, Object event) {
        try {
            if (action == 0 || action == 1) Client.key(((KeyEvent) event).key(), action == 1);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static void frame() {
        try {
            long now = System.nanoTime();
            FRAME.frameTime = lastFrame == 0 ? 0 : Math.min(0.25, (now - lastFrame) / 1e9);
            lastFrame = now;
            FRAME.tickDelta = Client.mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            Client.post(FRAME);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    /**
     * The game was told something happened to an entity. The game's handler runs twice for each packet:
     * first on the network thread, where it only hands the packet over, then on the game's own thread.
     * Only the second counts.
     */
    public static void entityStatus(Object packet) {
        try {
            if (!Client.mc.isSameThread() || Client.mc.level == null) return;
            ClientboundEntityEventPacket event = (ClientboundEntityEventPacket) packet;
            STATUS.entity = event.getEntity(Client.mc.level);
            STATUS.status = event.getEventId();
            if (STATUS.entity != null) Client.post(STATUS);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    /** {@code overlay} is 1 for text shown above the hotbar instead of in chat. */
    public static void systemMessage(Object message, int overlay) {
        try {
            if (overlay != 0 || message == null) return;
            MESSAGE.message = (Component) message;
            Client.post(MESSAGE);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static void hud(Object graphics) {
        try {
            HUD.graphics = (GuiGraphics) graphics;
            Client.post(HUD);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    // lights>
    /** Inside the game's world drawing. {@code hand} is 0 for the one call that comes right after the world and before the hand. */
    public static void world(int hand) {
        try {
            if (hand == 0) aicoder.assist.lights.Lights.world(Client.mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static void sky(Object levelRenderer) {
        try {
            aicoder.assist.lights.Scene.sky(levelRenderer);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static void entityEvent(Object packet) {
        try {
            aicoder.assist.lights.Scene.entityEvent(packet);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    /** An inventory screen is about to draw the item on the cursor. */
    public static void carried(Object graphics) {
        try {
            aicoder.assist.lights.DragTrail.draw(graphics, aicoder.assist.lights.Scene.carrying());
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    /** The game is about to make the dust of a mace smash. True makes it skip the dust. */
    public static boolean smash(Object level, Object pos) {
        try {
            return aicoder.assist.lights.Scene.smash(level, pos);
        } catch (Throwable t) {
            t.printStackTrace();
            return false;
        }
    }
    // <lights
}
