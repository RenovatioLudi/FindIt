package gtnhqol.findit;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** The one rule both sides use to decide whether a stack or fluid satisfies the search target. */
public final class Match {

    private Match() {
    }

    /**
     * True when {@code stack} matches {@code target} by item + data or by contained fluid (matching GTNH
     * {@code MinecraftProvider} and {@code FindItemRequest.isStackSatisfies}).
     */
    public static boolean matches(ItemStack target, ItemStack stack, boolean empty) {
        if (target == null || stack == null || target.isEmpty()) return false;
        if (!empty && stack.getCount() <= 0) return false;
        if (stack.getItem() == Items.AIR) return false;
        //#if >=1.21.1
        if (ItemStack.isSameItemSameComponents(target, stack)) return true;
        //#else
        if (ItemStack.isSameItemSameTags(target, stack)) return true;
        //#endif
        Fluid targetFluid = FindIt.fluidOfStack.apply(target);
        if (targetFluid != null && targetFluid != Fluids.EMPTY) {
            return FindIt.stackHasFluid.matches(stack, targetFluid, empty);
        }
        return false;
    }

    /**
     * True when a fluid of {@code amount} satisfies {@code target}, matching GTNH {@code FindItemRequest.isFluidSatisfies}:
     * null/empty fluids fail; size 0 fails when {@code empty} is false; water at size 0 is always false.
     */
    public static boolean isFluidSatisfies(Fluid target, Fluid fluid, long amount, boolean empty) {
        if (target == null || target == Fluids.EMPTY) return false;
        if (fluid == null || fluid == Fluids.EMPTY) return false;
        if (!empty && amount <= 0) return false;
        if (fluid == Fluids.WATER && amount <= 0) return false;
        return fluid == target;
    }
}
