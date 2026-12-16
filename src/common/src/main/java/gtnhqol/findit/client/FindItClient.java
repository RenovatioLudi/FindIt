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
//#if >=26.1.2
import net.minecraft.client.input.KeyEvent;
//#endif
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
//#if >=26.1.2
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
//#else
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
//#endif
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
    //#if >=26.1.2
    public static boolean onKey(Screen screen, KeyEvent event) {
    //#else
    public static boolean onKey(Screen screen, int keyCode, int scanCode) {
    //#endif
        if (!(screen instanceof AbstractContainerScreen<?>)) return false;
        if (findBlockKey == null || findItemKey == null) return false;
        //#if >=26.1.2
        boolean block = findBlockKey.matches(event);
        boolean item = findItemKey.matches(event);
        //#else
        boolean block = findBlockKey.matches(keyCode, scanCode);
        boolean item = findItemKey.matches(keyCode, scanCode);
        //#endif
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
        //#if >=26.1.2
        DustParticleOptions options = new DustParticleOptions(0xFFA5FF, 1.0f);
        //#else
        DustParticleOptions options = new DustParticleOptions(new Vector3f(1.0f, 165 / 255.0f, 1.0f), 1.0f);
        //#endif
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

    /** END of every client tick. From 26.1 on it runs inside the game's per-tick gizmo collection. */
    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        tickSlots(mc, now);
        particles.removeIf(v -> !v.particle().isAlive() || v.version() != particleVersion);
        //#if >=26.1.2
        if (mc.level == null || mc.player == null) return;
        if ((now / 500 & 1) == 0) return;
        List<BlockPos> shown = blocksToDraw(now);
        if (!shown.isEmpty()) drawBlocks(mc.level, shown);
        if (groundItemsToDraw(now)) drawGroundItems();
        //#endif
    }

    /** The blocks to outline now (after the blink check): clears them when they have expired. */
    private static List<BlockPos> blocksToDraw(long now) {
        if (blocks.isEmpty()) return List.of();
        if (now > blockExpiry) {
            blocks = List.of();
            return List.of();
        }
        return blocks;
    }

    /** True when the ground items are to be outlined now (after the blink check): clears them when expired. */
    private static boolean groundItemsToDraw(long now) {
        if (foundStack == null || groundItems.isEmpty()) return false;
        if (now > itemExpiry) {
            groundItems.clear();
            return false;
        }
        return true;
    }

    //#if >=26.1.2
    private static void drawBlocks(ClientLevel level, List<BlockPos> shown) {
        GizmoStyle style = GizmoStyle.stroke(RED, LINE_WIDTH);
        for (BlockPos pos : shown) {
            AABB box = boxOf(level, pos);
            Gizmos.cuboid(box, style, false).setAlwaysOnTop();
        }
    }
    //#else
    /**
     * 1.20.1 and 1.21.1 have no gizmos: the loader calls this after the translucent part of the level, with the level's
     * pose and the camera position, and the outlines are drawn here as lines with the depth test off.
     */
    public static void renderWorld(PoseStack pose, Vec3 camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        if (mc.level == null || mc.player == null) return;
        if ((now / 500 & 1) == 0) return;
        List<BlockPos> shown = blocksToDraw(now);
        boolean items = groundItemsToDraw(now);
        if (shown.isEmpty() && !items) return;
        ClientLevel level = mc.level;
        LineRenderer.draw(pose, camera, LINE_WIDTH, lines -> {
            for (BlockPos pos : shown) lines.box(boxOf(level, pos), RED);
            if (items) {
                groundItems.removeIf(e -> e.isRemoved());
                for (ItemEntity e : groundItems) {
                    Vec3[] c = groundItemCorners(e, partial);
                    for (int i = 0; i < 8; i++) {
                        for (int bit = 1; bit <= 4; bit <<= 1) {
                            if ((i & bit) == 0) lines.line(c[i], c[i | bit], PURPLE);
                        }
                    }
                }
            }
        });
    }
    //#endif

    private static AABB boxOf(ClientLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        AABB box = blockBox(level, pos, state);
        if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            //#if >=26.1.2
            BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
            //#else
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
            //#endif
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

    /** The 8 corners of the box around a ground item: it follows the item's bob and turns with it. */
    private static Vec3[] groundItemCorners(ItemEntity e, float partial) {
        double w = e.getBbWidth() / 2 * 1.2;
        double h = e.getBbHeight() * 1.2;
        double bob = Math.sin((e.getAge() + partial) / 10.0 + e.bobOffs) * 0.1 + 0.1;
        //#if >=26.1.2
        double angle = ItemEntity.getSpin(e.getAge() + partial, e.bobOffs);
        //#else
        double angle = e.getSpin(partial);
        //#endif
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        //#if >=26.1.2
        double cx = e.getX();
        double cy = e.getY() + bob - e.getBbHeight() * 0.1;
        double cz = e.getZ();
        //#else
        double cx = net.minecraft.util.Mth.lerp(partial, e.xo, e.getX());
        double cy = net.minecraft.util.Mth.lerp(partial, e.yo, e.getY()) + bob - e.getBbHeight() * 0.1;
        double cz = net.minecraft.util.Mth.lerp(partial, e.zo, e.getZ());
        //#endif
        Vec3[] c = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double lx = (i & 1) == 0 ? -w : w;
            double ly = (i & 2) == 0 ? 0 : h;
            double lz = (i & 4) == 0 ? -w : w;
            c[i] = new Vec3(cx + lx * cos - lz * sin, cy + ly, cz + lx * sin + lz * cos);
        }
        return c;
    }

    //#if >=26.1.2
    private static void drawGroundItems() {
        groundItems.removeIf(e -> e.isRemoved());
        for (ItemEntity e : groundItems) {
            Vec3[] c = groundItemCorners(e, 0.5f);
            for (int i = 0; i < 8; i++) {
                for (int bit = 1; bit <= 4; bit <<= 1) {
                    if ((i & bit) == 0) Gizmos.line(c[i], c[i | bit], PURPLE, LINE_WIDTH).setAlwaysOnTop();
                }
            }
        }
    }
    //#endif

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

    //#if <=1.20.1
    /** The fraction of the current tick that has passed, for drawing between ticks. */
    public static float partialTick() {
        return Minecraft.getInstance().getFrameTime();
    }
    //#elif <=1.21.1
    /** The fraction of the current tick that has passed, for drawing between ticks. */
    public static float partialTick() {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }
    //#endif

    //#if <=1.21.1
    private static final ResourceLocation SLOT_TEXTURE = FindIt.id("textures/gui/slot_highlight.png");

    /** Draws the highlight under the item of one slot; x and y are the slot's top left corner on the screen. */
    public static void drawSlotHighlight(GuiGraphics graphics, int x, int y) {
        int c = FindItConfig.itemHighlightColor();
        RenderSystem.enableBlend();
        graphics.setColor((c >> 16 & 255) / 255.0f, (c >> 8 & 255) / 255.0f, (c & 255) / 255.0f, (c >>> 24) / 255.0f);
        graphics.blit(SLOT_TEXTURE, x, y, 16, 16, 0.0f, 0.0f, 18, 18, 32, 32);
        graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    /** Draws the highlights of a container screen whose origin is at left, top (the loader calls this before the slots). */
    public static void drawSlotHighlights(AbstractContainerScreen<?> screen, GuiGraphics graphics, int left, int top) {
        if (highlightScreen != screen) return;
        for (Slot slot : screen.getMenu().slots) {
            if (highlightSlots.contains(slot)) drawSlotHighlight(graphics, left + slot.x, top + slot.y);
        }
    }
    //#endif
}
