package gtnhqol.findit.fabric;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItConfig;
import gtnhqol.findit.FindItServer;
import gtnhqol.findit.Match;
import gtnhqol.findit.Packets;
import net.fabricmc.api.ModInitializer;
//#if >=1.21.1
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
//#else
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
//#endif
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * The entry point on both sides: the config, the four packets, fluid storage hooks and the server's answers.
 * The packets are optional: a server without FindIt never gets a request (the client checks {@code canSend}) and a
 * client without it gets no answers (the server checks the same).
 */
public final class FabricEntry implements ModInitializer {

    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    @Override
    public void onInitialize() {
        FindIt.configDir = FabricLoader.getInstance().getConfigDir();
        FindItConfig.load(FindIt.configDir);
        FindIt.fluidOfStack = FabricEntry::fluidOfStack;
        FindIt.stackHasFluid = FabricEntry::stackHasFluid;
        FindIt.tileHasFluid = FabricEntry::tileHasFluid;
        FindIt.tileHasItem = FabricEntry::tileHasItem;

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

    private static Fluid fluidOfStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Fluids.EMPTY;
        try {
            ItemStack copy = stack.copy();
            Storage<FluidVariant> storage = FluidStorage.ITEM.find(copy, ContainerItemContext.withConstant(copy));
            if (storage != null) {
                for (StorageView<FluidVariant> view : storage) {
                    Fluid f = view.getResource().getFluid();
                    if (f != Fluids.EMPTY && view.getAmount() > 0) return f;
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
        }
        return FindIt.bucketFluid(stack);
    }

    private static boolean stackHasFluid(ItemStack stack, Fluid target, boolean empty) {
        if (stack == null || stack.isEmpty()) return false;
        try {
            ItemStack copy = stack.copy();
            Storage<FluidVariant> storage = FluidStorage.ITEM.find(copy, ContainerItemContext.withConstant(copy));
            if (storage != null) {
                for (StorageView<FluidVariant> view : storage) {
                    if (Match.isFluidSatisfies(target, view.getResource().getFluid(), view.getAmount(), empty)) return true;
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
        }
        return Match.isFluidSatisfies(target, FindIt.bucketFluid(stack), 1, empty);
    }

    private static boolean tileHasItem(BlockEntity be, ItemStack target, boolean empty) {
        Level level = be.getLevel();
        if (level == null) return false;
        try {
            for (Direction side : SIDES) {
                Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, be.getBlockPos(), be.getBlockState(), be, side);
                if (storage != null) {
                    for (StorageView<ItemVariant> view : storage) {
                        int n = (int) Math.min(view.getAmount(), Integer.MAX_VALUE);
                        if (!view.isResourceBlank() && Match.matches(target, view.getResource().toStack(n), empty)) {
                            return true;
                        }
                    }
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
        }
        return false;
    }

    private static boolean tileHasFluid(BlockEntity be, Fluid target, boolean empty) {
        Level level = be.getLevel();
        if (level == null) return false;
        try {
            for (Direction side : SIDES) {
                Storage<FluidVariant> storage = FluidStorage.SIDED.find(level, be.getBlockPos(), be.getBlockState(), be, side);
                if (storage != null) {
                    for (StorageView<FluidVariant> view : storage) {
                        if (Match.isFluidSatisfies(target, view.getResource().getFluid(), view.getAmount(), empty)) return true;
                    }
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
        }
        return false;
    }
}
