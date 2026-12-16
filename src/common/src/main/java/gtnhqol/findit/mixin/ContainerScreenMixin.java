package gtnhqol.findit.mixin;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItConfig;
import gtnhqol.findit.client.FindItClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#if <=26.3
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
//#else
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.inventory.SlotWidget;
//#endif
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
//#if <=26.3
@Mixin(AbstractContainerScreen.class)
//#else
@Mixin(SlotWidget.class)
//#endif
public abstract class ContainerScreenMixin {

    @Unique
    private static final Identifier FINDIT$TEXTURE = FindIt.id("textures/gui/slot_highlight.png");

    //#if <=26.3
    @Inject(method = "extractSlot", at = @At("HEAD"), require = 0)
    private void findit$underlay(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (!FindItClient.isHighlighted(this, slot)) return;
        graphics.blit(RenderPipelines.GUI_TEXTURED, FINDIT$TEXTURE, slot.x, slot.y, 0.0f, 0.0f, 16, 16, 18, 18, 32, 32,
                FindItConfig.itemHighlightColor());
    }
    //#else
    // 26.4 draws every slot as its own widget, at absolute screen coordinates, with the item 1 pixel inside.
    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), require = 0)
    private void findit$underlay(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        SlotWidget widget = (SlotWidget) (Object) this;
        if (!FindItClient.isHighlighted(widget.slot())) return;
        graphics.blit(GuiPipeline.TEXTURED, FINDIT$TEXTURE, widget.getX() + 1, widget.getY() + 1, 0.0f, 0.0f, 16, 16, 18,
                18, 32, 32, FindItConfig.itemHighlightColor());
    }
    //#endif
}
