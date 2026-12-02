package aicoder.lights.mixin;

import aicoder.lights.MaceWave;
import net.minecraft.particle.ParticleUtil;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Where the game makes the dust of a mace smash. Mace Wave draws its ring from here, and can leave the dust out. */
@Mixin(ParticleUtil.class)
public abstract class ParticleUtilMixin {
    @Inject(method = "spawnSmashAttackParticles", at = @At("HEAD"), cancellable = true)
    private static void lights$smash(WorldAccess world, BlockPos pos, int count, CallbackInfo ci) {
        if (world.isClient() && MaceWave.smash(pos)) ci.cancel();
    }
}
