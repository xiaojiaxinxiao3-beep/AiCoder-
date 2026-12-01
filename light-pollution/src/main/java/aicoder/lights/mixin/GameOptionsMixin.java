package aicoder.lights.mixin;

import aicoder.lights.SkyAurora;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While the aurora is on (and set to), the game is told its clouds are switched off. The saved option is not touched. */
@Mixin(GameOptions.class)
public abstract class GameOptionsMixin {
    @Inject(method = "getCloudRenderModeValue", at = @At("HEAD"), cancellable = true)
    private void lights$noClouds(CallbackInfoReturnable<CloudRenderMode> cir) {
        if (SkyAurora.cloudsHidden()) cir.setReturnValue(CloudRenderMode.OFF);
    }
}
