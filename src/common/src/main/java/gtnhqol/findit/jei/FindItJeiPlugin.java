package gtnhqol.findit.jei;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.client.FindItClient;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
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
        if (over.isPresent()) {
            ItemStack stack = over.flatMap(ITypedIngredient::getItemStack).orElse(ItemStack.EMPTY);
            if (!stack.isEmpty()) return stack;
        }
        ItemStack recipe = runtime.getRecipesGui().getIngredientUnderMouse(VanillaTypes.ITEM_STACK).orElse(ItemStack.EMPTY);
        if (!recipe.isEmpty()) return recipe;
        Minecraft mc = Minecraft.getInstance();
        //#if <=26.1.2
        Screen screen = mc.screen;
        //#else
        Screen screen = mc.gui.screen();
        //#endif
        if (screen == null) return ItemStack.EMPTY;
        var w = mc.getWindow();
        //#if 26.4
        double mx = mc.mouseHandler.getScaledXPos(w);
        double my = mc.mouseHandler.getScaledYPos(w);
        //#else
        double mx = mc.mouseHandler.xpos() * w.getGuiScaledWidth() / w.getScreenWidth();
        double my = mc.mouseHandler.ypos() * w.getGuiScaledHeight() / w.getScreenHeight();
        //#endif
        return runtime.getScreenHelper().getClickableIngredientUnderMouse(screen, mx, my)
                .map(c -> c.getTypedIngredient().getItemStack())
                .flatMap(Optional::stream)
                .findFirst()
                .orElse(ItemStack.EMPTY);
    }
}
