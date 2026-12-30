package gtnhqol.findit.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
//#if <=26.3
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.gen.Accessor;
//#else
import net.minecraft.client.gui.components.inventory.SlotWidget;
import org.spongepowered.asm.mixin.gen.Invoker;
//#endif

/** The slot under the mouse, for recipe viewers that do not report a container's own slots. */
@Mixin(AbstractContainerScreen.class)
public interface HoveredSlotAccessor {
    //#if <=26.3
    @Accessor("hoveredSlot")
    Slot findit$hoveredSlot();
    //#else
    @Invoker("getHoveredSlot")
    SlotWidget findit$hoveredSlot();
    //#endif
}
