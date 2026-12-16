package gtnhqol.findit.fabric;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItConfig;
import gtnhqol.findit.FindItServer;
import gtnhqol.findit.Packets;
import net.fabricmc.api.ModInitializer;
//#if >=1.21.1
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
//#else
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
//#endif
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

        //#if >=26.1.2
        PayloadTypeRegistry.serverboundPlay().register(Packets.FindBlock.TYPE, Packets.FindBlock.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Packets.FindItem.TYPE, Packets.FindItem.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Packets.BlockFound.TYPE, Packets.BlockFound.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Packets.ItemFound.TYPE, Packets.ItemFound.CODEC);
        //#elif >=1.21.1
        PayloadTypeRegistry.playC2S().register(Packets.FindBlock.TYPE, Packets.FindBlock.CODEC);
        PayloadTypeRegistry.playC2S().register(Packets.FindItem.TYPE, Packets.FindItem.CODEC);
        PayloadTypeRegistry.playS2C().register(Packets.BlockFound.TYPE, Packets.BlockFound.CODEC);
        PayloadTypeRegistry.playS2C().register(Packets.ItemFound.TYPE, Packets.ItemFound.CODEC);
        //#endif

        //#if >=1.21.1
        ServerPlayNetworking.registerGlobalReceiver(Packets.FindBlock.TYPE,
                (payload, context) -> FindItServer.findBlock(context.player(), payload.block()));
        ServerPlayNetworking.registerGlobalReceiver(Packets.FindItem.TYPE,
                (payload, context) -> FindItServer.findItem(context.player(), payload.stack(), payload.empty()));

        FindIt.toPlayer = (player, payload) -> {
            if (ServerPlayNetworking.canSend(player, payload.type())) ServerPlayNetworking.send(player, payload);
        };
        //#else
        ServerPlayNetworking.registerGlobalReceiver(Packets.FIND_BLOCK, (server, player, handler, buf, sender) -> {
            Packets.FindBlock packet = Packets.FindBlock.read(buf); // read now: the buffer is released after this call
            server.execute(() -> FindItServer.findBlock(player, packet.block()));
        });
        ServerPlayNetworking.registerGlobalReceiver(Packets.FIND_ITEM, (server, player, handler, buf, sender) -> {
            Packets.FindItem packet = Packets.FindItem.read(buf);
            server.execute(() -> FindItServer.findItem(player, packet.stack(), packet.empty()));
        });

        FindIt.toPlayer = (player, packet) -> {
            FriendlyByteBuf buf = PacketByteBufs.create();
            if (packet instanceof Packets.BlockFound p) {
                if (!ServerPlayNetworking.canSend(player, Packets.BLOCK_FOUND)) return;
                p.write(buf);
                ServerPlayNetworking.send(player, Packets.BLOCK_FOUND, buf);
            } else if (packet instanceof Packets.ItemFound p) {
                if (!ServerPlayNetworking.canSend(player, Packets.ITEM_FOUND)) return;
                p.write(buf);
                ServerPlayNetworking.send(player, Packets.ITEM_FOUND, buf);
            }
        };
        //#endif
    }
}
