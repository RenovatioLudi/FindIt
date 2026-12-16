package gtnhqol.findit.neoforge;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.findit.FindIt;
import gtnhqol.findit.Packets;
import gtnhqol.findit.client.FindItClient;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;

/** The NeoForge client entry point. */
@Mod(value = FindIt.MODID, dist = Dist.CLIENT)
public final class NeoForgeClient {

    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(FindIt.id("main"));

    public NeoForgeClient(IEventBus modBus) {
        FindItClient.findBlockKey = key("gui.findit.find_block", InputConstants.KEY_Y);
        FindItClient.findItemKey = key("gui.findit.find_item", InputConstants.KEY_T);
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.registerCategory(CATEGORY);
            e.register(FindItClient.findBlockKey);
            e.register(FindItClient.findItemKey);
        });

        FindIt.serverHasChannel = () -> {
            var connection = Minecraft.getInstance().getConnection();
            return connection != null && connection.hasChannel(Packets.FindBlock.TYPE);
        };
        FindIt.toServer = ClientPacketDistributor::sendToServer;

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> FindItClient.onClientTick());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> FindItClient.reset());
        NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre e) -> {
            if (e.getScreen() instanceof AbstractContainerScreen<?> && FindItClient.onKey(e.getScreen(), e.getKeyEvent())) {
                e.setCanceled(true);
            }
        });
    }

    private static KeyMapping key(String name, int glfwKey) {
        // GUI context: it only acts in screens and never takes a key (T is chat) from the game
        //#if <=26.2
        return new KeyMapping(name, KeyConflictContext.GUI, InputConstants.Type.KEYSYM, glfwKey, CATEGORY);
        //#else
        return new KeyMapping(name, KeyConflictContext.GUI, InputConstants.Type.KEYBOARD, glfwKey, CATEGORY);
        //#endif
    }
}
