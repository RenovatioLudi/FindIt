package gtnhqol.findit.forge;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItServer;
import gtnhqol.findit.Packets;
import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.ICustomPacket;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.event.EventNetworkChannel;
import org.apache.commons.lang3.tuple.Pair;

/**
 * The packets on Forge 1.20.1: one event channel per packet (the packet's id is the channel name, as on Fabric). Every
 * channel accepts any remote version and a missing channel too, so a client or a server without FindIt still connects;
 * nothing is sent to a side that lacks the channel.
 */
final class ForgeNet {

    private static final String PROTOCOL = "1";
    private static final Map<ResourceLocation, EventNetworkChannel> CHANNELS = new HashMap<>();

    private ForgeNet() {
    }

    private static EventNetworkChannel channel(ResourceLocation id) {
        return CHANNELS.computeIfAbsent(id, i -> NetworkRegistry.newEventChannel(i, () -> PROTOCOL, v -> true, v -> true));
    }

    static void register() {
        toServer(Packets.FIND_BLOCK, Packets.FindBlock::read,
                (player, packet) -> FindItServer.findBlock(player, packet.block()));
        toServer(Packets.FIND_ITEM, Packets.FindItem::read,
                (player, packet) -> FindItServer.findItem(player, packet.stack(), packet.empty()));
        toClient(Packets.BLOCK_FOUND, Packets.BlockFound::read, ClientHandlers::blockFound);
        toClient(Packets.ITEM_FOUND, Packets.ItemFound::read, ClientHandlers::itemFound);

        FindIt.toPlayer = (player, packet) -> {
            if (packet instanceof Packets.BlockFound p) sendToPlayer(player, Packets.BLOCK_FOUND, p::write);
            else if (packet instanceof Packets.ItemFound p) sendToPlayer(player, Packets.ITEM_FOUND, p::write);
        };
    }

    private interface Writer {
        void write(FriendlyByteBuf buf);
    }

    private interface ServerHandler<T> {
        void handle(ServerPlayer player, T packet);
    }

    private static <T> void toServer(ResourceLocation id, Function<FriendlyByteBuf, T> reader, ServerHandler<T> handler) {
        channel(id).addListener((NetworkEvent.ClientCustomPayloadEvent event) -> {
            NetworkEvent.Context context = event.getSource().get();
            context.setPacketHandled(true);
            ServerPlayer player = context.getSender();
            if (player == null) return;
            T packet = reader.apply(event.getPayload()); // read now: the buffer is released after this call
            context.enqueueWork(() -> handler.handle(player, packet));
        });
    }

    private static <T> void toClient(ResourceLocation id, Function<FriendlyByteBuf, T> reader,
            java.util.function.Consumer<T> handler) {
        channel(id).addListener((NetworkEvent.ServerCustomPayloadEvent event) -> {
            NetworkEvent.Context context = event.getSource().get();
            context.setPacketHandled(true);
            T packet = reader.apply(event.getPayload());
            context.enqueueWork(() -> handler.accept(packet));
        });
    }

    private static Packet<?> build(NetworkDirection direction, ResourceLocation id, Writer writer) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        writer.write(buf);
        ICustomPacket<Packet<?>> custom = direction.buildPacket(Pair.of(buf, 0), id);
        return custom.getThis();
    }

    private static void sendToPlayer(ServerPlayer player, ResourceLocation id, Writer writer) {
        if (!channel(id).isRemotePresent(player.connection.connection)) return;
        player.connection.send(build(NetworkDirection.PLAY_TO_CLIENT, id, writer));
    }

    // ---- client side (only called on the client) ----

    static void sendToServer(Object packet) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) return;
        if (packet instanceof Packets.FindBlock p) {
            connection.send(build(NetworkDirection.PLAY_TO_SERVER, Packets.FIND_BLOCK, p::write));
        } else if (packet instanceof Packets.FindItem p) {
            connection.send(build(NetworkDirection.PLAY_TO_SERVER, Packets.FIND_ITEM, p::write));
        }
    }

    static boolean serverHasChannel() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        return connection != null && channel(Packets.FIND_BLOCK).isRemotePresent(connection.getConnection());
    }
}
