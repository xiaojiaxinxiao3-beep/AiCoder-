package aicoder.cruisemod;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;

/** The few calls that differ between Minecraft versions. This is the Minecraft 26.3 copy. */
public final class Compat {
    private Compat() {
    }

    /** Swaps a slot of the player's own inventory screen with a hotbar slot, as pressing a number key over it does. */
    public static void swapWithHotbar(Minecraft mc, int slotId, int hotbarSlot) {
        mc.gameMode.handleContainerInput(mc.player.inventoryMenu.containerId, slotId, hotbarSlot, ContainerInput.SWAP, mc.player);
    }

    public static void showMessage(Minecraft mc, Component message) {
        mc.player.sendSystemMessage(message);
    }

    /** The arm swing that goes with using an item. */
    public static void swing(Minecraft mc, InteractionHand hand) {
        mc.player.swing(hand, mc.player.getItemInHand(hand).getInteractAnimation(), false);
    }

    /** How many chunks around the player this client loads. */
    public static int viewDistance(Minecraft mc) {
        return mc.options.getEffectiveRenderDistance();
    }
}
