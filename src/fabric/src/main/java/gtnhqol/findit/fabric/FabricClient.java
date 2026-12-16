package gtnhqol.findit.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.findit.FindIt;
import gtnhqol.findit.Packets;
import gtnhqol.findit.client.FindItClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;

/** The Fabric client entry point. */
public final class FabricClient implements ClientModInitializer {

    private static KeyEvent lastEvent;
    private static boolean lastResult;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(FindIt.id("main"));
        FindItClient.findBlockKey = key("gui.findit.find_block", InputConstants.KEY_Y, category);
        FindItClient.findItemKey = key("gui.findit.find_item", InputConstants.KEY_T, category);
        KeyTable.fix();

        FindIt.serverHasChannel = () -> ClientPlayNetworking.canSend(Packets.FindBlock.TYPE);
        FindIt.toServer = ClientPlayNetworking::send;

        ClientPlayNetworking.registerGlobalReceiver(Packets.BlockFound.TYPE,
                (payload, context) -> FindItClient.onBlockFound(payload));
        ClientPlayNetworking.registerGlobalReceiver(Packets.ItemFound.TYPE,
                (payload, context) -> FindItClient.onItemFound(payload));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> FindItClient.onClientTick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> FindItClient.reset());

        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (!(screen instanceof AbstractContainerScreen<?>)) return;
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
                // the same press can reach a screen twice if its events were registered twice
                if (event != lastEvent) {
                    lastEvent = event;
                    lastResult = FindItClient.onKey(s, event);
                }
                return !lastResult;
            });
        });
    }

    private static KeyMapping key(String name, int glfwKey, KeyMapping.Category category) {
        //#if <=26.2
        KeyMapping mapping = new KeyMapping(name, InputConstants.Type.KEYSYM, glfwKey, category);
        //#else
        KeyMapping mapping = new KeyMapping(name, InputConstants.Type.KEYBOARD, glfwKey, category);
        //#endif
        KeyTable.register(mapping); // only acts in screens: keep it out of the game's own key table
        return KeyMappingHelper.registerKeyMapping(mapping);
    }
}
