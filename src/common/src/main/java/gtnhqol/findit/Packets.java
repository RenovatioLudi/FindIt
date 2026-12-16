package gtnhqol.findit;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#if >=26.1.2
import net.minecraft.resources.Identifier;
//#else
import net.minecraft.resources.ResourceLocation;
//#endif
import net.minecraft.world.item.ItemStack;

/** The four packets, as in GTNH FindIt: two searches from the client and two answers from the server. */
public final class Packets {

    private Packets() {
    }

    //#if >=26.1.2
    /** Y: find the block with this id near the player. */
    public record FindBlock(Identifier block) implements CustomPacketPayload {
        public static final StreamCodec<RegistryFriendlyByteBuf, FindBlock> CODEC =
                StreamCodec.composite(Identifier.STREAM_CODEC, FindBlock::block, FindBlock::new);
    //#else
    public record FindBlock(ResourceLocation block) implements CustomPacketPayload {
        public static final StreamCodec<RegistryFriendlyByteBuf, FindBlock> CODEC =
                StreamCodec.composite(ResourceLocation.STREAM_CODEC, FindBlock::block, FindBlock::new);
    //#endif
        public static final Type<FindBlock> TYPE = new Type<>(FindIt.id("find_block"));

        @Override
        public Type<FindBlock> type() {
            return TYPE;
        }
    }

    /** The positions the server found, for the outline or the particles. */
    public record BlockFound(List<BlockPos> positions) implements CustomPacketPayload {
        public static final Type<BlockFound> TYPE = new Type<>(FindIt.id("block_found"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BlockFound> CODEC = StreamCodec.of(
                (buf, packet) -> {
                    buf.writeVarInt(packet.positions().size());
                    for (BlockPos p : packet.positions()) buf.writeBlockPos(p);
                },
                buf -> {
                    int n = buf.readVarInt();
                    List<BlockPos> list = new java.util.ArrayList<>(Math.min(n, 1024));
                    for (int i = 0; i < n; i++) list.add(buf.readBlockPos());
                    return new BlockFound(list);
                });

        @Override
        public Type<BlockFound> type() {
            return TYPE;
        }
    }

    /** T: find containers holding this stack. {@code empty}: the stack is an empty slot (count 0). */
    public record FindItem(ItemStack stack, boolean empty) implements CustomPacketPayload {
        public static final Type<FindItem> TYPE = new Type<>(FindIt.id("find_item"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FindItem> CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, FindItem::stack,
                ByteBufCodecs.BOOL, FindItem::empty, FindItem::new);

        @Override
        public Type<FindItem> type() {
            return TYPE;
        }
    }

    /** The stack the server searched for, so the client can highlight it in slots and on the ground. */
    public record ItemFound(ItemStack stack) implements CustomPacketPayload {
        public static final Type<ItemFound> TYPE = new Type<>(FindIt.id("item_found"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ItemFound> CODEC =
                StreamCodec.composite(ItemStack.OPTIONAL_STREAM_CODEC, ItemFound::stack, ItemFound::new);

        @Override
        public Type<ItemFound> type() {
            return TYPE;
        }
    }
}
