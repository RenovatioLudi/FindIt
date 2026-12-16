package gtnhqol.findit.forge;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItConfig;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * The Forge 1.20.1 entry point on both sides: the config, the four packets and the server's answers. The packets are
 * optional: a client or a server without FindIt can still connect, and nothing is sent to a side that lacks the channel.
 */
@Mod(FindIt.MODID)
public final class ForgeEntry {

    public ForgeEntry() {
        // a server without FindIt does not turn the client away, and the other way round
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> IExtensionPoint.DisplayTest.IGNORESERVERONLY,
                        (remote, isServer) -> true));

        FindIt.configDir = FMLPaths.CONFIGDIR.get();
        FindItConfig.load(FindIt.configDir);
        ForgeNet.register();

        // the client half is a class of its own so a dedicated server never loads it
        if (FMLEnvironment.dist == Dist.CLIENT) ForgeClient.init(FMLJavaModLoadingContext.get().getModEventBus());
    }
}
