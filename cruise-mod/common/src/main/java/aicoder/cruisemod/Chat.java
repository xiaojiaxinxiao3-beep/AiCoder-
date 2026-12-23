package aicoder.cruisemod;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Messages to the player, shown only on this client. */
public final class Chat {
    private Chat() {
    }

    public static void info(Minecraft mc, String message) {
        send(mc, message, ChatFormatting.WHITE);
    }

    public static void warn(Minecraft mc, String message) {
        send(mc, message, ChatFormatting.YELLOW);
    }

    public static void error(Minecraft mc, String message) {
        send(mc, message, ChatFormatting.RED);
    }

    private static void send(Minecraft mc, String message, ChatFormatting color) {
        CruiseMod.LOG.info(message);
        if (mc.player == null) return;

        MutableComponent text = Component.literal("[巡航] ").withStyle(ChatFormatting.AQUA)
            .append(Component.literal(message).withStyle(color));
        Compat.showMessage(mc, text);
    }
}
