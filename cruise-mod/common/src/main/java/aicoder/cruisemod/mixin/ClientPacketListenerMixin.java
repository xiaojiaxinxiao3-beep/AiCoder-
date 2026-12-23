package aicoder.cruisemod.mixin;

import aicoder.cruisemod.Commands;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Catches /cruise before it is sent, so the command works on any server and never reaches it. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
    private void cruise$onSendCommand(String command, CallbackInfo info) {
        if (Commands.handle(command)) info.cancel();
    }
}
