package gtnhqol.findit.fabric.mixin;

import gtnhqol.findit.fabric.KeyTable;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps FindIt's GUI-only hotkeys out of vanilla's key table whenever Minecraft rebuilds it. */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {

    @Inject(method = "resetMapping", at = @At("TAIL"), require = 0)
    private static void findit$afterResetMapping(CallbackInfo ci) {
        KeyTable.fix();
    }
}
