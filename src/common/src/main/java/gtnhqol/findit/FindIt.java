package gtnhqol.findit;

import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
//#if >=26.1.2
import net.minecraft.resources.Identifier;
//#else
import net.minecraft.resources.ResourceLocation;
//#endif
//#if >=1.21.1
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#endif
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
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

    @FunctionalInterface
    public interface FluidStackMatcher {
        boolean matches(ItemStack stack, Fluid target, boolean empty);
    }

    @FunctionalInterface
    public interface FluidTileMatcher {
        boolean matches(BlockEntity be, Fluid target, boolean empty);
    }

    /** Fluid carried by an item stack (for bucket/tank fluid search), or {@link Fluids#EMPTY}. Set by loader code. */
    public static Function<ItemStack, Fluid> fluidOfStack = FindIt::bucketFluid;
    /** True when {@code stack} holds a fluid satisfying {@code target}. Set by loader code. */
    public static FluidStackMatcher stackHasFluid = (stack, target, empty) ->
            Match.isFluidSatisfies(target, bucketFluid(stack), 1, empty);
    /** True when {@code be} exposes a fluid tank satisfying {@code target}. Set by loader code. */
    public static FluidTileMatcher tileHasFluid = (be, target, empty) -> false;

    @FunctionalInterface
    public interface ItemTileMatcher {
        boolean matches(BlockEntity be, ItemStack target, boolean empty);
    }

    /**
     * True when {@code be} holds a matching item behind the loader's item storage API. Modded storage such as GregTech
     * crates is no {@code Container}, where in GTNH it was an {@code IInventory}. Set by loader code.
     */
    public static ItemTileMatcher tileHasItem = (be, target, empty) -> false;

    /** Vanilla bucket fallback when a loader fluid capability/storage does not report one. */
    public static Fluid bucketFluid(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Fluids.EMPTY;
        if (stack.is(Items.WATER_BUCKET)) return Fluids.WATER;
        if (stack.is(Items.LAVA_BUCKET)) return Fluids.LAVA;
        return Fluids.EMPTY;
    }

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
