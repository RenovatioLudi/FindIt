package gtnhqol.findit;

import java.util.List;
import net.minecraft.core.BlockPos;
//#if >=1.21.1
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#else
import net.minecraft.network.FriendlyByteBuf;
//#endif
//#if >=26.1.2
import net.minecraft.resources.Identifier;
//#else
import net.minecraft.resources.ResourceLocation;
//#endif
import net.minecraft.world.item.ItemStack;

/**
 * The four packets, as in GTNH FindIt: two searches from the client and two answers from the server. From 1.21 on they
 * are payloads with a stream codec. 1.20.1 has neither: there each packet is a plain record with {@code write} and a
 * static {@code read}, sent on a channel of the packet's id.
 */
public final class Packets {

    private Packets() {
    }

    //#if >=26.1.2
    /** Y: find the block with this id near the player. */
    public record FindBlock(Identifier block) implements CustomPacketPayload {
        public static final StreamCodec<RegistryFriendlyByteBuf, FindBlock> CODEC =
                StreamCodec.composite(Identifier.STREAM_CODEC, FindBlock::block, FindBlock::new);
        public static final Type<FindBlock> TYPE = new Type<>(FindIt.id("find_block"));

        @Override
        public Type<FindBlock> type() {
            return TYPE;
        }
    }
    //#elif >=1.21.1
    /** Y: find the block with this id near the player. */
    public record FindBlock(ResourceLocation block) implements CustomPacketPayload {
        public static final StreamCodec<RegistryFriendlyByteBuf, FindBlock> CODEC =
                StreamCodec.composite(ResourceLocation.STREAM_CODEC, FindBlock::block, FindBlock::new);
        public static final Type<FindBlock> TYPE = new Type<>(FindIt.id("find_block"));

        @Override
        public Type<FindBlock> type() {
            return TYPE;
        }
    }
    //#else
    /** Y: find the block with this id near the player. 1.20.1: the channel of {@link #FIND_BLOCK}. */
    public record FindBlock(ResourceLocation block) {
        public void write(FriendlyByteBuf buf) {
            buf.writeResourceLocation(block);
        }

        public static FindBlock read(FriendlyByteBuf buf) {
            return new FindBlock(buf.readResourceLocation());
        }
    }
    //#endif

    //#if >=1.21.1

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
    //#else
    public static final ResourceLocation FIND_BLOCK = FindIt.id("find_block");
    public static final ResourceLocation BLOCK_FOUND = FindIt.id("block_found");
    public static final ResourceLocation FIND_ITEM = FindIt.id("find_item");
    public static final ResourceLocation ITEM_FOUND = FindIt.id("item_found");

    /** The positions the server found, for the outline or the particles. */
    public record BlockFound(List<BlockPos> positions) {
        public void write(FriendlyByteBuf buf) {
            buf.writeVarInt(positions.size());
            for (BlockPos p : positions) buf.writeBlockPos(p);
        }

        public static BlockFound read(FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            List<BlockPos> list = new java.util.ArrayList<>(Math.min(n, 1024));
            for (int i = 0; i < n; i++) list.add(buf.readBlockPos());
            return new BlockFound(list);
        }
    }

    /** T: find containers holding this stack. {@code empty}: the stack is an empty slot (count 0). */
    public record FindItem(ItemStack stack, boolean empty) {
        public void write(FriendlyByteBuf buf) {
            buf.writeItem(stack);
            buf.writeBoolean(empty);
        }

        public static FindItem read(FriendlyByteBuf buf) {
            return new FindItem(buf.readItem(), buf.readBoolean());
        }
    }

    /** The stack the server searched for, so the client can highlight it in slots and on the ground. */
    public record ItemFound(ItemStack stack) {
        public void write(FriendlyByteBuf buf) {
            buf.writeItem(stack);
        }

        public static ItemFound read(FriendlyByteBuf buf) {
            return new ItemFound(buf.readItem());
        }
    }
    //#endif
}
