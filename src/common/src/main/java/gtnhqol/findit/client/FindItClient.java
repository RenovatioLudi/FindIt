package gtnhqol.findit.client;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItConfig;
import gtnhqol.findit.Match;
import gtnhqol.findit.Packets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The client half of FindIt: the two keys, the answers from the server and everything drawn for them
 * (block outlines, particles, ground item outlines, slot highlight).
 */
public final class FindItClient {

    /** Y: find the block of the hovered item. Created by the loader code. */
    public static KeyMapping findBlockKey;
    /** T: find the hovered item in nearby inventories. Created by the loader code. */
    public static KeyMapping findItemKey;

    /** Set by the JEI plugin while JEI (or NEI Rewrite) runs: the stack the recipe viewer shows under the mouse. */
    public static volatile Supplier<ItemStack> hovered;
    /** Set by the JEI plugin: true while the recipe viewer's own search box has the keyboard. */
    public static volatile java.util.function.BooleanSupplier viewerTyping;

    private static final int RED = 0xFFFF0000;
    private static final int PURPLE = 0xFFBF00FF;
    private static final float LINE_WIDTH = 3.0f;

    private static List<BlockPos> blocks = List.of();
    private static long blockExpiry;

    private static ItemStack foundStack;
    private static long itemExpiry;
    private static final List<ItemEntity> groundItems = new ArrayList<>();

    private static Screen highlightScreen;
    private static final Set<Slot> highlightSlots = new HashSet<>();

    private static int particleVersion;
    private static final List<Version> particles = new ArrayList<>();

    private record Version(Particle particle, int version) {
    }

    private FindItClient() {
    }

    // ---- keys ----

    /**
     * A key was pressed in a screen. True when FindIt used it (the loader then cancels the key).
     */
    public static boolean onKey(Screen screen, KeyEvent event) {
        if (!(screen instanceof AbstractContainerScreen<?>)) return false;
        if (findBlockKey == null || findItemKey == null) return false;
        boolean block = findBlockKey.matches(event);
        boolean item = findItemKey.matches(event);
        if (!block && !item) return false;
        if (typing(screen)) return false;
        Supplier<ItemStack> hover = hovered;
        if (hover == null) return false;
        ItemStack stack;
        try {
            stack = hover.get();
        } catch (RuntimeException | LinkageError e) {
            FindIt.LOGGER.debug("FindIt could not read the hovered item", e);
            return false;
        }
        if (stack == null || stack.isEmpty()) return false;
        if (block) {
            if (!(stack.getItem() instanceof BlockItem blockItem)) return false;
            Block b = blockItem.getBlock();
            FindIt.sendToServer(new Packets.FindBlock(BuiltInRegistries.BLOCK.getKey(b)));
            return true;
        }
        FindIt.sendToServer(new Packets.FindItem(stack.copy(), FindItConfig.ITEM_HIGHLIGHTING_EMPTY_ITEMSTACKS));
        return true;
    }

    private static boolean typing(Screen screen) {
        if (screen.getFocused() instanceof EditBox box && box.isFocused()) return true;
        java.util.function.BooleanSupplier v = viewerTyping;
        try {
            return v != null && v.getAsBoolean();
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    // ---- answers from the server ----

    public static void onBlockFound(Packets.BlockFound packet) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;
        List<BlockPos> list = List.copyOf(packet.positions());
        if (!list.isEmpty()) {
            player.closeContainer();
            if (FindItConfig.ENABLE_ROTATE_VIEW) rotateTo(player, list);
        }
        if (FindItConfig.USE_PARTICLE_HIGHLIGHTER) {
            particleVersion++;
            spawnParticles(mc, list);
        } else {
            blocks = list;
            blockExpiry = System.currentTimeMillis() + FindItConfig.BLOCK_HIGHLIGHTING_DURATION * 1000L;
        }
    }

    public static void onItemFound(Packets.ItemFound packet) {
        clearSlots();
        ItemStack stack = packet.stack();
        foundStack = stack == null || stack.isEmpty() ? null : stack;
        itemExpiry = System.currentTimeMillis() + FindItConfig.ITEM_HIGHLIGHTING_DURATION * 1000L;
        groundItems.clear();
        Minecraft mc = Minecraft.getInstance();
        if (foundStack != null && FindItConfig.SEARCH_ITEMS_ON_GROUND && mc.player != null && mc.level != null) {
            int r = FindItConfig.SEARCH_RADIUS;
            Vec3 p = mc.player.position();
            AABB box = new AABB(p.x - r, p.y - r, p.z - r, p.x + r, p.y + r, p.z + r);
            for (ItemEntity e : mc.level.getEntitiesOfClass(ItemEntity.class, box)) {
                if (Match.matches(foundStack, e.getItem(), FindItConfig.ITEM_HIGHLIGHTING_EMPTY_ITEMSTACKS)) {
                    groundItems.add(e);
                    if (groundItems.size() >= FindItConfig.MAX_RESPONSE_SIZE) break;
                }
            }
        }
    }

    /** Called when the player leaves the world. */
    public static void reset() {
        blocks = List.of();
        foundStack = null;
        groundItems.clear();
        particles.clear();
        clearSlots();
    }

    private static void rotateTo(LocalPlayer player, List<BlockPos> list) {
        Vec3 eye = player.getEyePosition();
        Vec3 best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : list) {
            Vec3 c = Vec3.atCenterOf(pos);
            double d = c.distanceToSqr(eye);
            if (d < bestDist) {
                bestDist = d;
                best = c;
            }
        }
        if (best == null) return;
        double dx = best.x - eye.x;
        double dy = best.y - eye.y;
        double dz = best.z - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(Math.atan2(-dy, Math.sqrt(dx * dx + dz * dz)));
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yRotO = yaw;
        player.xRotO = pitch;
    }

    // ---- particles ----

    private static void spawnParticles(Minecraft mc, List<BlockPos> list) {
        ClientLevel level = mc.level;
        if (level == null) return;
        int n = list.size();
        int per = n <= 10 ? 12 : Math.max(12 - (n - 10) / 2, 2);
        var random = level.getRandom();
        DustParticleOptions options = new DustParticleOptions(0xFFA5FF, 1.0f);
        for (BlockPos pos : list) {
            for (int i = 0; i < per; i++) {
                double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * random.nextDouble();
                double y = pos.getY() + 0.5 + (random.nextDouble() - 0.5) * random.nextDouble();
                double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * random.nextDouble();
                Particle p = mc.particleEngine.createParticle(options, x, y, z, 0, 0, 0);
                if (p == null) continue;
                p.scale(2.0f);
                p.setLifetime(p.getLifetime() * 10);
                particles.add(new Version(p, particleVersion));
            }
        }
    }

    // ---- per tick ----

    /** END of every client tick. Runs inside the game's per-tick gizmo collection. */
    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        tickSlots(mc, now);
        particles.removeIf(v -> !v.particle().isAlive() || v.version() != particleVersion);
        if (mc.level == null || mc.player == null) return;
        if ((now / 500 & 1) == 0) return;
        if (!blocks.isEmpty()) {
            if (now > blockExpiry) {
                blocks = List.of();
            } else {
                drawBlocks(mc.level);
            }
        }
        if (foundStack != null && !groundItems.isEmpty()) {
            if (now > itemExpiry) {
                groundItems.clear();
            } else {
                drawGroundItems();
            }
        }
    }

    private static void drawBlocks(ClientLevel level) {
        GizmoStyle style = GizmoStyle.stroke(RED, LINE_WIDTH);
        for (BlockPos pos : blocks) {
            AABB box = boxOf(level, pos);
            Gizmos.cuboid(box, style, false).setAlwaysOnTop();
        }
    }

    private static AABB boxOf(ClientLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        AABB box = blockBox(level, pos, state);
        if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
            BlockState otherState = level.getBlockState(other);
            if (otherState.getBlock() instanceof ChestBlock) {
                box = box.minmax(blockBox(level, other, otherState));
            }
        }
        return box;
    }

    /** The block's selected box; a box with a side under 0.25 gives the whole block. */
    private static AABB blockBox(ClientLevel level, BlockPos pos, BlockState state) {
        var shape = state.getShape(level, pos);
        if (shape.isEmpty()) return new AABB(pos);
        AABB b = shape.bounds();
        if (b.getXsize() < 0.25 || b.getYsize() < 0.25 || b.getZsize() < 0.25) return new AABB(pos);
        return b.move(pos);
    }

    private static void drawGroundItems() {
        groundItems.removeIf(e -> e.isRemoved());
        float partial = 0.5f;
        for (ItemEntity e : groundItems) {
            double w = e.getBbWidth() / 2 * 1.2;
            double h = e.getBbHeight() * 1.2;
            double bob = Math.sin((e.getAge() + partial) / 10.0 + e.bobOffs) * 0.1 + 0.1;
            double angle = ItemEntity.getSpin(e.getAge() + partial, e.bobOffs);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double cx = e.getX();
            double cy = e.getY() + bob - e.getBbHeight() * 0.1;
            double cz = e.getZ();
            Vec3[] c = new Vec3[8];
            for (int i = 0; i < 8; i++) {
                double lx = (i & 1) == 0 ? -w : w;
                double ly = (i & 2) == 0 ? 0 : h;
                double lz = (i & 4) == 0 ? -w : w;
                c[i] = new Vec3(cx + lx * cos - lz * sin, cy + ly, cz + lx * sin + lz * cos);
            }
            for (int i = 0; i < 8; i++) {
                for (int bit = 1; bit <= 4; bit <<= 1) {
                    if ((i & bit) == 0) Gizmos.line(c[i], c[i | bit], PURPLE, LINE_WIDTH).setAlwaysOnTop();
                }
            }
        }
    }

    // ---- slot highlight ----

    private static void tickSlots(Minecraft mc, long now) {
        if (foundStack != null && now > itemExpiry) foundStack = null;
        //#if <=26.1.2
        Screen screen = mc.screen;
        //#else
        Screen screen = mc.gui.screen();
        //#endif
        if (foundStack == null || mc.level == null || !(screen instanceof AbstractContainerScreen<?> container)) {
            clearSlots();
            return;
        }
        highlightScreen = screen;
        highlightSlots.clear();
        var inventory = mc.player == null ? null : mc.player.getInventory();
        for (Slot slot : container.getMenu().slots) {
            if (slot.container == inventory) continue;
            if (Match.matches(foundStack, slot.getItem(), FindItConfig.ITEM_HIGHLIGHTING_EMPTY_ITEMSTACKS)) {
                highlightSlots.add(slot);
                if (highlightSlots.size() > 256) break;
            }
        }
    }

    private static void clearSlots() {
        highlightScreen = null;
        highlightSlots.clear();
    }

    /** True when the slot of this screen is to be drawn with the highlight under its item. */
    public static boolean isHighlighted(Object screen, Slot slot) {
        return screen == highlightScreen && highlightScreen != null && highlightSlots.contains(slot);
    }

    /** True when the slot is highlighted on the screen that is open now (26.4 draws slots as widgets). */
    public static boolean isHighlighted(Slot slot) {
        return highlightScreen != null && highlightSlots.contains(slot);
    }
}
