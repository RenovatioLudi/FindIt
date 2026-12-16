package gtnhqol.findit.neoforge;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItConfig;
import gtnhqol.findit.FindItServer;
import gtnhqol.findit.Packets;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The entry point on both sides: the config, the four packets and the server's answers. The packets are optional: a
 * client or a server without FindIt can still connect, and nothing is sent to a side that lacks the channel.
 */
@Mod(FindIt.MODID)
public final class NeoForgeEntry {

    public NeoForgeEntry(IEventBus modBus) {
        FindIt.configDir = FMLPaths.CONFIGDIR.get();
        FindItConfig.load(FindIt.configDir);
        FindIt.toPlayer = (player, payload) -> {
            //#if >=26.1.2
            if (player.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(player, payload);
            //#else
            if (player.connection.hasChannel(payload.type().id())) PacketDistributor.sendToPlayer(player, payload);
            //#endif
        };
        modBus.addListener(NeoForgeEntry::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1").optional();
        registrar.playToServer(Packets.FindBlock.TYPE, Packets.FindBlock.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) FindItServer.findBlock(player, payload.block());
        });
        registrar.playToServer(Packets.FindItem.TYPE, Packets.FindItem.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                FindItServer.findItem(player, payload.stack(), payload.empty());
            }
        });
        registrar.playToClient(Packets.BlockFound.TYPE, Packets.BlockFound.CODEC,
                (payload, context) -> ClientHandlers.blockFound(payload));
        registrar.playToClient(Packets.ItemFound.TYPE, Packets.ItemFound.CODEC,
                (payload, context) -> ClientHandlers.itemFound(payload));
    }
}
