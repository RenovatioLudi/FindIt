package gtnhqol.findit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
//#if >=26.1.2
import net.minecraft.resources.Identifier;
//#else
import net.minecraft.resources.ResourceLocation;
//#endif
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** The server half: answers block and item searches from players near the blocks. */
public final class FindItServer {

    /** The server tick of each player's last search. */
    private static final Map<ServerPlayer, Long> LAST_SEARCH = new WeakHashMap<>();

    private FindItServer() {
    }

    /** True while the player still has to wait before the next search. Starts a new wait when not. */
    static boolean onCooldown(ServerPlayer player) {
        long now = player.level().getServer().getTickCount();
        Long last = LAST_SEARCH.get(player);
        if (last != null && now - last < FindItConfig.SEARCH_COOLDOWN) return true;
        LAST_SEARCH.put(player, now);
        return false;
    }

    /** Block entities in the loaded chunks around the player, within the search radius. */
    static List<BlockEntity> blockEntitiesAround(ServerPlayer player, int r) {
        int x = (int) Math.floor(player.getX());
        int y = (int) player.getY();
        int z = (int) Math.floor(player.getZ());
        int x1 = x - r, x2 = x + r + 1;
        int y1 = y - r, y2 = y + r + 1;
        int z1 = z - r, z2 = z + r + 1;
        ServerLevel level = (ServerLevel) player.level();
        List<BlockEntity> out = new ArrayList<>();
        for (int cx = x1 >> 4; cx <= x2 >> 4; cx++) {
            for (int cz = z1 >> 4; cz <= z2 >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be.isRemoved()) continue;
                    BlockPos p = be.getBlockPos();
                    if (p.getX() >= x1 && p.getX() < x2
                            && p.getY() >= y1 && p.getY() < y2
                            && p.getZ() >= z1 && p.getZ() < z2) {
                        out.add(be);
                    }
                }
            }
        }
        return out;
    }

    //#if >=26.1.2
    public static void findBlock(ServerPlayer player, Identifier blockId) {
    //#else
    public static void findBlock(ServerPlayer player, ResourceLocation blockId) {
    //#endif
        //#if >=26.1.2
        Block block = BuiltInRegistries.BLOCK.getValue(blockId);
        //#else
        Block block = BuiltInRegistries.BLOCK.get(blockId);
        //#endif
        if (block == Blocks.AIR) return;
        if (onCooldown(player)) return;
        List<BlockPos> found = new ArrayList<>();
        if (FindItConfig.MAX_RESPONSE_SIZE > 0) {
            for (BlockEntity be : blockEntitiesAround(player, FindItConfig.SEARCH_RADIUS)) {
                try {
                    if (be.getBlockState().getBlock() == block) {
                        found.add(be.getBlockPos().immutable());
                        if (found.size() >= FindItConfig.MAX_RESPONSE_SIZE) break;
                    }
                } catch (RuntimeException e) {
                    FindIt.LOGGER.warn("FindIt skipped a block entity", e);
                }
            }
        }
        sendBlockFound(player, found);
    }

    public static void findItem(ServerPlayer player, ItemStack target, boolean empty) {
        if (target == null || target.isEmpty()) return;
        if (onCooldown(player)) return;
        List<BlockPos> found = new ArrayList<>();
        if (FindItConfig.MAX_RESPONSE_SIZE > 0) {
            for (BlockEntity be : blockEntitiesAround(player, FindItConfig.SEARCH_RADIUS)) {
                try {
                    if (holds(be, target, empty)) {
                        found.add(be.getBlockPos().immutable());
                        if (found.size() >= FindItConfig.MAX_RESPONSE_SIZE) break;
                    }
                } catch (RuntimeException e) {
                    FindIt.LOGGER.warn("FindIt skipped a block entity", e);
                }
            }
        }
        sendBlockFound(player, found);
        FindIt.toPlayer.accept(player, new Packets.ItemFound(target));
    }

    private static boolean holds(BlockEntity be, ItemStack target, boolean empty) {
        if (be instanceof Container c) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                if (Match.matches(target, c.getItem(i), empty)) return true;
            }
        }
        Fluid targetFluid = FindIt.fluidOfStack.apply(target);
        if (targetFluid != null && targetFluid != Fluids.EMPTY) {
            return FindIt.tileHasFluid.matches(be, targetFluid, empty);
        }
        return false;
    }

    private static void sendBlockFound(ServerPlayer player, List<BlockPos> found) {
        FindIt.toPlayer.accept(player, new Packets.BlockFound(found));
    }
}
