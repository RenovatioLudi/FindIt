package gtnhqol.findit.neimixin;

import gtnhqol.findit.client.FindItClient;
import net.minecraft.client.gui.screens.Screen;
//#if >=26.1.2
import net.minecraft.client.input.KeyEvent;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * NEI Rewrite's recipe window is drawn over the open screen and takes every key before the screen's key events fire, so
 * Y and T are read at NEI's own entry point while that window is open. Without NEI Rewrite this does nothing.
 */
@Pseudo
@Mixin(targets = "codechicken.nei.client.ClientHooks", remap = false)
public abstract class NeiKeyMixin {

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    //#if >=26.1.2
    private static void findit$recipeWindowKey(Screen screen, KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (findit$notForUs()) return;
        FindItClient.inViewerWindow = true;
        try {
            if (FindItClient.onKey(screen, event)) cir.setReturnValue(true);
        } finally {
            FindItClient.inViewerWindow = false;
        }
    }
    //#else
    private static void findit$recipeWindowKey(Screen screen, int key, int scanCode, int modifiers,
            CallbackInfoReturnable<Boolean> cir) {
        if (findit$notForUs()) return;
        FindItClient.inViewerWindow = true;
        try {
            if (FindItClient.onKey(screen, key, scanCode)) cir.setReturnValue(true);
        } finally {
            FindItClient.inViewerWindow = false;
        }
    }
    //#endif

    /** True when the key is not for us: no recipe window (the screen events cover that), or NEI is being typed in. */
    @Unique
    private static boolean findit$notForUs() {
        try {
            Class<?> viewer = Class.forName("codechicken.nei.client.ViewerCalls");
            return !((java.util.Optional<?>) viewer.getMethod("recipeWindowScreen").invoke(null)).isPresent()
                    || (boolean) viewer.getMethod("typing").invoke(null)
                    // over a bookmarked crafting group T is NEI's (crafting tree), as it is without the window
                    || ((java.util.Optional<?>) Class.forName("codechicken.nei.api.API").getMethod("getHoveredGroup")
                            .invoke(null)).isPresent();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return true;
        }
    }
}
