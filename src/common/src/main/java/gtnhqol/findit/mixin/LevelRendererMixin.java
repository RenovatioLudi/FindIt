package gtnhqol.findit.mixin;

import gtnhqol.findit.client.FindItClient;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Collects FindIt's block and ground-item outlines per frame right before the level renderer finalizes gizmos,
 * so spinning and moving ground items interpolate smoothly at the frame rate instead of stepping at 20 Hz.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @Inject(method = "finalizeGizmoCollection", at = @At("HEAD"), require = 0)
    private void findit$collectOutlines(CallbackInfo ci) {
        FindItClient.collectFrameGizmos();
    }
}
