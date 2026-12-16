package gtnhqol.findit.fabric;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItConfig;
import gtnhqol.findit.FindItServer;
import gtnhqol.findit.Packets;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The entry point on both sides: the config, the four packets and the server's answers. The packets are optional: a
 * server without FindIt never gets a request (the client checks {@code canSend}) and a client without it gets no
 * answers (the server checks the same).
 */
public final class FabricEntry implements ModInitializer {

    @Override
    public void onInitialize() {
        FindIt.configDir = FabricLoader.getInstance().getConfigDir();
        FindItConfig.load(FindIt.configDir);

        PayloadTypeRegistry.serverboundPlay().register(Packets.FindBlock.TYPE, Packets.FindBlock.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Packets.FindItem.TYPE, Packets.FindItem.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Packets.BlockFound.TYPE, Packets.BlockFound.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Packets.ItemFound.TYPE, Packets.ItemFound.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(Packets.FindBlock.TYPE,
                (payload, context) -> FindItServer.findBlock(context.player(), payload.block()));
        ServerPlayNetworking.registerGlobalReceiver(Packets.FindItem.TYPE,
                (payload, context) -> FindItServer.findItem(context.player(), payload.stack(), payload.empty()));

        FindIt.toPlayer = (player, payload) -> {
            if (ServerPlayNetworking.canSend(player, payload.type())) ServerPlayNetworking.send(player, payload);
        };
    }
}
