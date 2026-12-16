package gtnhqol.findit.mixin;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItConfig;
import gtnhqol.findit.client.FindItClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * GTNH FindIt draws the slot highlight in the slot "underlay" step, before the slot's item. Modern screens have no such
 * step, so this draws it at the start of each slot's own drawing, which is also before its item.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerScreenMixin {

    @Unique
    private static final Identifier FINDIT$TEXTURE = FindIt.id("textures/gui/slot_highlight.png");

    @Inject(method = "extractSlot", at = @At("HEAD"), require = 0)
    private void findit$underlay(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (!FindItClient.isHighlighted(this, slot)) return;
        graphics.blit(RenderPipelines.GUI_TEXTURED, FINDIT$TEXTURE, slot.x, slot.y, 0.0f, 0.0f, 16, 16, 18, 18, 32, 32,
                FindItConfig.itemHighlightColor());
    }
}
