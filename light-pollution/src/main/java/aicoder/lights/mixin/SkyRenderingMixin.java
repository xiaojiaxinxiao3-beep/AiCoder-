package aicoder.lights.mixin;

import aicoder.lights.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After the game has worked out this frame's sky, the aurora's sky color and stars are written over it. */
@Mixin(SkyRendering.class)
public abstract class SkyRenderingMixin {
    @Inject(method = "updateRenderState", at = @At("TAIL"))
    private void lights$sky(ClientWorld world, float tickProgress, Camera camera, SkyRenderState state, CallbackInfo ci) {
        Integer sky = Environment.sky();
        if (sky != null) state.skyColor = sky;
        float stars = Environment.stars();
        if (stars >= 0) state.starBrightness = Math.max(state.starBrightness, stars);
    }
}
