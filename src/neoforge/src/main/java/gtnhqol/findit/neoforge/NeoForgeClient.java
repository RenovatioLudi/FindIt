package gtnhqol.findit.neoforge;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.findit.FindIt;
import gtnhqol.findit.Packets;
import gtnhqol.findit.client.FindItClient;
import gtnhqol.findit.mixin.HoveredSlotAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
//#if >=26.1.2
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
//#else
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
//#endif
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.common.NeoForge;

/** The NeoForge client entry point. */
@Mod(value = FindIt.MODID, dist = Dist.CLIENT)
public final class NeoForgeClient {

    //#if >=26.1.2
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(FindIt.id("main"));
    //#else
    private static final String CATEGORY = "key.categories.findit";
    //#endif

    public NeoForgeClient(IEventBus modBus) {
        FindItClient.findBlockKey = key("gui.findit.find_block", InputConstants.KEY_Y);
        FindItClient.findItemKey = key("gui.findit.find_item", InputConstants.KEY_T);
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            //#if >=26.1.2
            e.registerCategory(CATEGORY);
            //#endif
            e.register(FindItClient.findBlockKey);
            e.register(FindItClient.findItemKey);
        });

        // a key bound with a modifier in Controls needs exactly that modifier; a plain key none
        FindItClient.modifierRule = (mapping, ctrl, shift, alt) -> {
            KeyModifier m = mapping.getKeyModifier();
            return ctrl == (m == KeyModifier.CONTROL) && shift == (m == KeyModifier.SHIFT) && alt == (m == KeyModifier.ALT);
        };

        //#if <=26.3
        FindItClient.slotUnderMouse = screen -> {
            var slot = ((HoveredSlotAccessor) screen).findit$hoveredSlot();
            return slot == null ? null : slot.getItem();
        };
        //#else
        FindItClient.slotUnderMouse = screen -> {
            var widget = ((HoveredSlotAccessor) screen).findit$hoveredSlot();
            return widget == null ? null : widget.slot().getItem();
        };
        //#endif

        FindIt.serverHasChannel = () -> {
            var connection = Minecraft.getInstance().getConnection();
            //#if >=26.1.2
            return connection != null && connection.hasChannel(Packets.FindBlock.TYPE);
            //#else
            return connection != null && connection.hasChannel(Packets.FindBlock.TYPE.id());
            //#endif
        };
        //#if >=26.1.2
        FindIt.toServer = ClientPacketDistributor::sendToServer;
        //#else
        FindIt.toServer = PacketDistributor::sendToServer;
        //#endif

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> FindItClient.onClientTick());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> FindItClient.reset());
        NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre e) -> {
            //#if >=26.1.2
            if (FindItClient.onKey(e.getScreen(), e.getKeyEvent())) {
            //#else
            if (FindItClient.onKey(e.getScreen(), e.getKeyCode(), e.getScanCode())) {
            //#endif
                e.setCanceled(true);
            }
        });
        //#if <=1.21.1
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
                FindItClient.renderWorld(e.getPoseStack(), e.getCamera().getPosition(), FindItClient.partialTick());
            }
        });
        //#endif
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
