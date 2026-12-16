package gtnhqol.findit;

import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
//#if >=26.1.2
import net.minecraft.resources.Identifier;
//#else
import net.minecraft.resources.ResourceLocation;
//#endif
//#if >=1.21.1
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#endif
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

/**
 * The shared part of FindIt. Each loader module fills in the hooks below before the game starts:
 * where the config lives and how a packet is sent each way.
 */
public final class FindIt {

    public static final String MODID = "findit";
    public static final Logger LOGGER = LogUtils.getLogger();

    /** The folder the config file goes in. */
    public static Path configDir;
    //#if >=1.21.1
    /** Sends a packet to the server, or does nothing when the server lacks the mod. */
    public static Consumer<CustomPacketPayload> toServer = p -> {};
    /** Sends a packet to one player, or does nothing when the player lacks the mod. */
    public static BiConsumer<ServerPlayer, CustomPacketPayload> toPlayer = (pl, p) -> {};
    //#else
    /** Sends a packet (one of {@link Packets}) to the server, or does nothing when the server lacks the mod. */
    public static Consumer<Object> toServer = p -> {};
    /** Sends a packet (one of {@link Packets}) to one player, or does nothing when the player lacks the mod. */
    public static BiConsumer<ServerPlayer, Object> toPlayer = (pl, p) -> {};
    //#endif

    /** True when the server the client is connected to has FindIt's channel. Set by the client loader code. */
    public static BooleanSupplier serverHasChannel = () -> false;

    private FindIt() {
    }

    //#if >=1.21.1
    /** Sends a search to the server. Does nothing when the server lacks the mod. */
    public static void sendToServer(CustomPacketPayload payload) {
        if (serverHasChannel.getAsBoolean()) toServer.accept(payload);
    }
    //#else
    /** Sends a search to the server. Does nothing when the server lacks the mod. */
    public static void sendToServer(Object packet) {
        if (serverHasChannel.getAsBoolean()) toServer.accept(packet);
    }
    //#endif

    //#if >=26.1.2
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
    //#elif >=1.21.1
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
    //#else
    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }
    //#endif
}
