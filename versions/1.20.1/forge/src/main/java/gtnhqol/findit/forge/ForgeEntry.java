package gtnhqol.findit.forge;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItConfig;
import gtnhqol.findit.Match;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * The Forge 1.20.1 entry point on both sides: the config, the four packets, fluid capability hooks and the server's
 * answers. The packets are optional: a client or a server without FindIt can still connect, and nothing is sent to a
 * side that lacks the channel.
 */
@Mod(FindIt.MODID)
public final class ForgeEntry {

    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    public ForgeEntry() {
        // a server without FindIt does not turn the client away, and the other way round
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> IExtensionPoint.DisplayTest.IGNORESERVERONLY,
                        (remote, isServer) -> true));

        FindIt.configDir = FMLPaths.CONFIGDIR.get();
        FindItConfig.load(FindIt.configDir);
        FindIt.fluidOfStack = ForgeEntry::fluidOfStack;
        FindIt.stackHasFluid = ForgeEntry::stackHasFluid;
        FindIt.tileHasFluid = ForgeEntry::tileHasFluid;
        FindIt.tileHasItem = ForgeEntry::tileHasItem;
        ForgeNet.register();

        // the client half is a class of its own so a dedicated server never loads it
        if (FMLEnvironment.dist == Dist.CLIENT) ForgeClient.init(FMLJavaModLoadingContext.get().getModEventBus());
    }

    private static Fluid fluidOfStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Fluids.EMPTY;
        IFluidHandlerItem handler = stack.copy().getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null);
        if (handler != null) {
            for (int i = 0; i < handler.getTanks(); i++) {
                FluidStack f = handler.getFluidInTank(i);
                if (!f.isEmpty() && f.getFluid() != Fluids.EMPTY) return f.getFluid();
            }
        }
        return FindIt.bucketFluid(stack);
    }

    private static boolean stackHasFluid(ItemStack stack, Fluid target, boolean empty) {
        if (stack == null || stack.isEmpty()) return false;
        IFluidHandlerItem handler = stack.copy().getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null);
        if (handler != null) {
            for (int i = 0; i < handler.getTanks(); i++) {
                FluidStack f = handler.getFluidInTank(i);
                if (Match.isFluidSatisfies(target, f.getFluid(), f.getAmount(), empty)) return true;
            }
        }
        return Match.isFluidSatisfies(target, FindIt.bucketFluid(stack), 1, empty);
    }

    private static boolean tileHasItem(BlockEntity be, ItemStack target, boolean empty) {
        for (Direction side : SIDES) {
            IItemHandler handler = be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
            if (handler != null) {
                for (int i = 0; i < handler.getSlots(); i++) {
                    if (Match.matches(target, handler.getStackInSlot(i), empty)) return true;
                }
            }
        }
        return false;
    }

    private static boolean tileHasFluid(BlockEntity be, Fluid target, boolean empty) {
        for (Direction side : SIDES) {
            IFluidHandler handler = be.getCapability(ForgeCapabilities.FLUID_HANDLER, side).orElse(null);
            if (handler != null) {
                for (int i = 0; i < handler.getTanks(); i++) {
                    FluidStack f = handler.getFluidInTank(i);
                    if (Match.isFluidSatisfies(target, f.getFluid(), f.getAmount(), empty)) return true;
                }
            }
        }
        return false;
    }
}
