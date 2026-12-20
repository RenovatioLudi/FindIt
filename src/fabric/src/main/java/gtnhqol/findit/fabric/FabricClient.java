package gtnhqol.findit.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.findit.FindIt;
import gtnhqol.findit.Packets;
import gtnhqol.findit.client.FindItClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//#if >=26.1.2
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
//#else
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
//#endif
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
//#if <=1.20.1
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
//#endif
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
//#if >=26.1.2
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
//#endif

/** The Fabric client entry point. */
public final class FabricClient implements ClientModInitializer {

    //#if >=26.1.2
    private static KeyEvent lastEvent;
    private static boolean lastResult;
    //#else
    /** How many times each screen was initialised: only the registration of the newest init does anything. */
    private static final java.util.Map<net.minecraft.client.gui.screens.Screen, Integer> INITS =
            new java.util.WeakHashMap<>();
    //#endif

    @Override
    public void onInitializeClient() {
        //#if >=26.1.2
        KeyMapping.Category category = KeyMapping.Category.register(FindIt.id("main"));
        //#else
        String category = "key.categories.findit";
        //#endif
        FindItClient.findBlockKey = key("gui.findit.find_block", InputConstants.KEY_Y, category);
        FindItClient.findItemKey = key("gui.findit.find_item", InputConstants.KEY_T, category);
        KeyTable.fix();
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> KeyTable.fix());

        //#if >=1.21.1
        FindIt.serverHasChannel = () -> ClientPlayNetworking.canSend(Packets.FindBlock.TYPE);
        FindIt.toServer = ClientPlayNetworking::send;

        ClientPlayNetworking.registerGlobalReceiver(Packets.BlockFound.TYPE,
                (payload, context) -> FindItClient.onBlockFound(payload));
        ClientPlayNetworking.registerGlobalReceiver(Packets.ItemFound.TYPE,
                (payload, context) -> FindItClient.onItemFound(payload));
        //#else
        FindIt.serverHasChannel = () -> ClientPlayNetworking.canSend(Packets.FIND_BLOCK);
        FindIt.toServer = packet -> {
            FriendlyByteBuf buf = PacketByteBufs.create();
            if (packet instanceof Packets.FindBlock p) {
                p.write(buf);
                ClientPlayNetworking.send(Packets.FIND_BLOCK, buf);
            } else if (packet instanceof Packets.FindItem p) {
                p.write(buf);
                ClientPlayNetworking.send(Packets.FIND_ITEM, buf);
            }
        };

        ClientPlayNetworking.registerGlobalReceiver(Packets.BLOCK_FOUND, (mc, handler, buf, sender) -> {
            Packets.BlockFound packet = Packets.BlockFound.read(buf); // read now: the buffer is released after this call
            mc.execute(() -> FindItClient.onBlockFound(packet));
        });
        ClientPlayNetworking.registerGlobalReceiver(Packets.ITEM_FOUND, (mc, handler, buf, sender) -> {
            Packets.ItemFound packet = Packets.ItemFound.read(buf);
            mc.execute(() -> FindItClient.onItemFound(packet));
        });
        //#endif

        ClientTickEvents.END_CLIENT_TICK.register(mc -> FindItClient.onClientTick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> FindItClient.reset());

        //#if <=1.21.1
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            if (context.matrixStack() != null) {
                FindItClient.renderWorld(context.matrixStack(), context.camera().getPosition(), FindItClient.partialTick());
            }
        });
        //#endif

        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (!(screen instanceof AbstractContainerScreen<?>)) return;
            //#if >=26.1.2
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
                // the same press can reach a screen twice if its events were registered twice
                if (event != lastEvent) {
                    lastEvent = event;
                    lastResult = FindItClient.onKey(s, event);
                }
                return !lastResult;
            });
            //#else
            // Fabric may keep the events of a screen when it is laid out again: only the newest registration acts
            int mine = INITS.merge(screen, 1, Integer::sum);
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, key, scan, mods) ->
                    INITS.getOrDefault(s, 0) != mine || !FindItClient.onKey(s, key, scan));
            //#endif
        });
    }

    //#if >=26.3
    private static KeyMapping key(String name, int glfwKey, KeyMapping.Category category) {
        KeyMapping mapping = new KeyMapping(name, InputConstants.Type.KEYBOARD, glfwKey, category);
        KeyTable.register(mapping); // only acts in screens: keep it out of the game's own key table
        return KeyMappingHelper.registerKeyMapping(mapping);
    }
    //#elif >=26.1.2
    private static KeyMapping key(String name, int glfwKey, KeyMapping.Category category) {
        KeyMapping mapping = new KeyMapping(name, InputConstants.Type.KEYSYM, glfwKey, category);
        KeyTable.register(mapping); // only acts in screens: keep it out of the game's own key table
        return KeyMappingHelper.registerKeyMapping(mapping);
    }
    //#else
    private static KeyMapping key(String name, int glfwKey, String category) {
        KeyMapping mapping = new KeyMapping(name, InputConstants.Type.KEYSYM, glfwKey, category);
        KeyTable.register(mapping); // only acts in screens: keep it out of the game's own key table
        return KeyBindingHelper.registerKeyBinding(mapping);
    }
    //#endif
}
