package gtnhqol.findit.forge;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.findit.FindIt;
import gtnhqol.findit.client.FindItClient;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ContainerScreenEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** The client half of the entry point; only {@link ForgeEntry} calls it, and only on the client. */
final class ForgeClient {

    private static final String CATEGORY = "key.categories.findit";

    private ForgeClient() {
    }

    static void init(IEventBus modBus) {
        // GUI context: it only acts in screens and never takes a key (T is chat) from the game
        FindItClient.findBlockKey = new KeyMapping("gui.findit.find_block", KeyConflictContext.GUI,
                InputConstants.Type.KEYSYM, InputConstants.KEY_Y, CATEGORY);
        FindItClient.findItemKey = new KeyMapping("gui.findit.find_item", KeyConflictContext.GUI,
                InputConstants.Type.KEYSYM, InputConstants.KEY_T, CATEGORY);
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(FindItClient.findBlockKey);
            e.register(FindItClient.findItemKey);
        });

        // a key bound with a modifier in Controls needs exactly that modifier; a plain key none
        FindItClient.modifierRule = (mapping, ctrl, shift, alt) -> {
            KeyModifier m = mapping.getKeyModifier();
            return ctrl == (m == KeyModifier.CONTROL) && shift == (m == KeyModifier.SHIFT) && alt == (m == KeyModifier.ALT);
        };

        FindItClient.slotUnderMouse = screen -> {
            var slot = screen.getSlotUnderMouse();
            return slot == null ? null : slot.getItem();
        };

        FindIt.serverHasChannel = ForgeNet::serverHasChannel;
        FindIt.toServer = ForgeNet::sendToServer;

        IEventBus bus = MinecraftForge.EVENT_BUS;
        bus.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) FindItClient.onClientTick();
        });
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> FindItClient.reset());
        bus.addListener((ScreenEvent.KeyPressed.Pre e) -> {
            if (FindItClient.onKey(e.getScreen(), e.getKeyCode(), e.getScanCode())) {
                e.setCanceled(true);
            }
        });
        // after the container's background and before its slots, so the highlight lies under the items
        bus.addListener((ContainerScreenEvent.Render.Background e) -> FindItClient.drawSlotHighlights(
                e.getContainerScreen(), e.getGuiGraphics(), e.getContainerScreen().getGuiLeft(),
                e.getContainerScreen().getGuiTop()));
        bus.addListener((RenderLevelStageEvent e) -> {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
                FindItClient.renderWorld(e.getPoseStack(), e.getCamera().getPosition(), e.getPartialTick());
            }
        });
    }
}
