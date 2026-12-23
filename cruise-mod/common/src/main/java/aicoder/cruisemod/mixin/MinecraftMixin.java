package aicoder.cruisemod.mixin;

import aicoder.cruisemod.CruiseMod;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The mod's clock: once per client tick, before the player moves. Keeps the mod free of Fabric API. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void cruise$onTick(CallbackInfo info) {
        CruiseMod.tick((Minecraft) (Object) this);
    }
}
