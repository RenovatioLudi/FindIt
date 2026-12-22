package gtnhqol.findit.neoforge;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItConfig;
import gtnhqol.findit.FindItServer;
import gtnhqol.findit.Match;
import gtnhqol.findit.Packets;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.capabilities.Capabilities;
//#if >=26.1.2
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
//#else
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.items.IItemHandler;
//#endif
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The entry point on both sides: the config, the four packets, fluid capability hooks and the server's answers.
 * The packets are optional: a client or a server without FindIt can still connect, and nothing is sent to a side that
 * lacks the channel.
 */
@Mod(FindIt.MODID)
public final class NeoForgeEntry {

    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    public NeoForgeEntry(IEventBus modBus) {
        FindIt.configDir = FMLPaths.CONFIGDIR.get();
        FindItConfig.load(FindIt.configDir);
        FindIt.fluidOfStack = NeoForgeEntry::fluidOfStack;
        FindIt.stackHasFluid = NeoForgeEntry::stackHasFluid;
        FindIt.tileHasFluid = NeoForgeEntry::tileHasFluid;
        FindIt.tileHasItem = NeoForgeEntry::tileHasItem;
        FindIt.toPlayer = (player, payload) -> {
            //#if >=26.1.2
            if (player.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(player, payload);
            //#else
            if (player.connection.hasChannel(payload.type().id())) PacketDistributor.sendToPlayer(player, payload);
            //#endif
        };
        modBus.addListener(NeoForgeEntry::registerPayloads);
    }

    private static Fluid fluidOfStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Fluids.EMPTY;
        //#if >=26.1.2
        ResourceHandler<FluidResource> handler = ItemAccess.forStack(stack.copy()).getCapability(Capabilities.Fluid.ITEM);
        if (handler != null) {
            for (int i = 0; i < handler.size(); i++) {
                FluidResource r = handler.getResource(i);
                if (!r.isEmpty() && r.getFluid() != Fluids.EMPTY) return r.getFluid();
            }
        }
        //#else
        IFluidHandlerItem handler = stack.copy().getCapability(Capabilities.FluidHandler.ITEM);
        if (handler != null) {
            for (int i = 0; i < handler.getTanks(); i++) {
                FluidStack f = handler.getFluidInTank(i);
                if (!f.isEmpty() && f.getFluid() != Fluids.EMPTY) return f.getFluid();
            }
        }
        //#endif
        return FindIt.bucketFluid(stack);
    }

    private static boolean stackHasFluid(ItemStack stack, Fluid target, boolean empty) {
        if (stack == null || stack.isEmpty()) return false;
        //#if >=26.1.2
        ResourceHandler<FluidResource> handler = ItemAccess.forStack(stack.copy()).getCapability(Capabilities.Fluid.ITEM);
        if (handler != null) {
            for (int i = 0; i < handler.size(); i++) {
                FluidResource r = handler.getResource(i);
                if (Match.isFluidSatisfies(target, r.getFluid(), handler.getAmountAsLong(i), empty)) return true;
            }
        }
        //#else
        IFluidHandlerItem handler = stack.copy().getCapability(Capabilities.FluidHandler.ITEM);
        if (handler != null) {
            for (int i = 0; i < handler.getTanks(); i++) {
                FluidStack f = handler.getFluidInTank(i);
                if (Match.isFluidSatisfies(target, f.getFluid(), f.getAmount(), empty)) return true;
            }
        }
        //#endif
        return Match.isFluidSatisfies(target, FindIt.bucketFluid(stack), 1, empty);
    }

    private static boolean tileHasFluid(BlockEntity be, Fluid target, boolean empty) {
        Level level = be.getLevel();
        if (level == null) return false;
        for (Direction side : SIDES) {
            //#if >=26.1.2
            ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, be.getBlockPos(),
                    be.getBlockState(), be, side);
            if (handler != null) {
                for (int i = 0; i < handler.size(); i++) {
                    FluidResource r = handler.getResource(i);
                    if (Match.isFluidSatisfies(target, r.getFluid(), handler.getAmountAsLong(i), empty)) return true;
                }
            }
            //#else
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, be.getBlockPos(),
                    be.getBlockState(), be, side);
            if (handler != null) {
                for (int i = 0; i < handler.getTanks(); i++) {
                    FluidStack f = handler.getFluidInTank(i);
                    if (Match.isFluidSatisfies(target, f.getFluid(), f.getAmount(), empty)) return true;
                }
            }
            //#endif
        }
        return false;
    }

    private static boolean tileHasItem(BlockEntity be, ItemStack target, boolean empty) {
        Level level = be.getLevel();
        if (level == null) return false;
        for (Direction side : SIDES) {
            //#if >=26.1.2
            ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, be.getBlockPos(),
                    be.getBlockState(), be, side);
            if (handler != null) {
                for (int i = 0; i < handler.size(); i++) {
                    ItemResource r = handler.getResource(i);
                    int n = (int) Math.min(handler.getAmountAsLong(i), Integer.MAX_VALUE);
                    if (!r.isEmpty() && Match.matches(target, r.toStack(n), empty)) return true;
                }
            }
            //#else
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, be.getBlockPos(),
                    be.getBlockState(), be, side);
            if (handler != null) {
                for (int i = 0; i < handler.getSlots(); i++) {
                    if (Match.matches(target, handler.getStackInSlot(i), empty)) return true;
                }
            }
            //#endif
        }
        return false;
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
