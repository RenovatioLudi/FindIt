package gtnhqol.findit.jei;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.client.FindItClient;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
//#if >=26.1.2
import net.minecraft.resources.Identifier;
//#else
import net.minecraft.resources.ResourceLocation;
//#endif
import net.minecraft.world.item.ItemStack;

/**
 * Gives FindIt the item the recipe viewer shows under the mouse. JEI finds this class itself; nothing else in FindIt
 * names it, so FindIt runs without JEI (and without NEI Rewrite, which serves the same API).
 */
@JeiPlugin
public final class FindItJeiPlugin implements IModPlugin {

    //#if >=26.1.2
    @Override
    public Identifier getPluginUid() {
        return FindIt.id("hover");
    }
    //#else
    @Override
    public ResourceLocation getPluginUid() {
        return FindIt.id("hover");
    }
    //#endif

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        FindItClient.hovered = () -> hovered(runtime);
        FindItClient.viewerTyping = () -> runtime.getIngredientListOverlay().hasKeyboardFocus();
    }

    @Override
    public void onRuntimeUnavailable() {
        FindItClient.hovered = null;
        FindItClient.viewerTyping = null;
    }

    private static ItemStack hovered(IJeiRuntime runtime) {
        Optional<ITypedIngredient<?>> over = runtime.getIngredientListOverlay().getIngredientUnderMouse();
        if (over.isEmpty()) over = runtime.getBookmarkOverlay().getIngredientUnderMouse();
        return over.flatMap(ITypedIngredient::getItemStack).orElse(ItemStack.EMPTY);
    }
}
