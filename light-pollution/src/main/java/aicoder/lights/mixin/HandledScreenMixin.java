package aicoder.lights.mixin;

import aicoder.lights.DragTrail;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the drag trail in every inventory screen, right before the item carried on the cursor (the item starts a layer of its own, so it lands on top). */
@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {
    // At the head of the method that draws the carried item, not in render(): screens with a recipe book
    // (the inventory, crafting, furnaces) have a render() of their own, but all of them come through here
    @Inject(method = "renderCursorStack", at = @At("HEAD"))
    private void lights$dragTrail(DrawContext context, int mouseX, int mouseY, CallbackInfo ci) {
        DragTrail.draw(context, !((HandledScreen<?>) (Object) this).getScreenHandler().getCursorStack().isEmpty());
    }
}
