package gtnhqol.findit;

import net.minecraft.world.item.ItemStack;

/** The one rule both sides use to decide whether a stack is the one being searched for. */
public final class Match {

    private Match() {
    }

    /**
     * True when {@code stack} is the same item as {@code target} with the same data. An empty
     * stack of the right item only counts when {@code empty} is set.
     */
    public static boolean matches(ItemStack target, ItemStack stack, boolean empty) {
        if (target == null || stack == null || target.isEmpty()) return false;
        if (!empty && stack.getCount() <= 0) return false;
        if (stack.isEmpty()) return false;
        //#if >=1.21.1
        return ItemStack.isSameItemSameComponents(target, stack);
        //#else
        return ItemStack.isSameItemSameTags(target, stack);
        //#endif
    }
}
