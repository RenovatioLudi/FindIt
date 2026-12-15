package gtnhqol.findit.forge;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.findit.FindIt;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** The Forge 1.20.1 entry point. Client-only: on a dedicated server it does nothing. */
@Mod(FindIt.MODID)
public final class ForgeEntry {

    public ForgeEntry() {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        Client.init(FMLJavaModLoadingContext.get().getModEventBus());
    }

    /** Kept in its own class so a server never loads the client classes it names. */
    private static final class Client {
        static void init(IEventBus modBus) {
            FindIt.hello = new KeyMapping(FindIt.KEY_HELLO, KeyConflictContext.IN_GAME,
                    InputConstants.Type.KEYSYM, InputConstants.KEY_H, FindIt.CATEGORY);
            modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(FindIt.hello));
            modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() ->
                    FindIt.onClientStarted(ModList.get().isLoaded("notenoughitems"))));
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
                if (e.phase == TickEvent.Phase.END) FindIt.onClientTick();
            });
        }
    }
}
