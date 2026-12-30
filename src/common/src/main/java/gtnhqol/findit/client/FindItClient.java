package gtnhqol.findit.client;

import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItConfig;
import gtnhqol.findit.Match;
import gtnhqol.findit.Packets;
import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
//#if >=26.1.2
import net.minecraft.client.input.KeyEvent;
//#endif
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
//#if >=26.1.2
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
//#else
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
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

    /**
     * Set while NEI Rewrite's recipe window passes a key on: the window has the keyboard, so a text box of the screen
     * under it is not being typed in (NEI's own boxes are checked by the caller).
     */
    public static boolean inViewerWindow;

    /** The stack in the slot under the mouse of a container screen. Set by the loader code. */
    public static Function<AbstractContainerScreen<?>, ItemStack> slotUnderMouse;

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
    private static final List<FindItParticle> particles = new ArrayList<>();

    static int particleVersion() {
        return particleVersion;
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
        // any screen: the recipe viewer's own recipe screen is not a container, and nothing is hovered elsewhere
        if (findBlockKey == null || findItemKey == null) return false;
        // each key answers for its own modifiers: two searches may share a key and differ only in Ctrl, Shift or Alt
        //#if >=26.1.2
        boolean block = findBlockKey.matches(event) && modifiersFit(findBlockKey, event.key(), event.hasControlDown(),
                event.hasShiftDown(), event.hasAltDown());
        boolean item = findItemKey.matches(event) && modifiersFit(findItemKey, event.key(), event.hasControlDown(),
                event.hasShiftDown(), event.hasAltDown());
        //#else
        boolean block = findBlockKey.matches(keyCode, scanCode) && modifiersFit(findBlockKey, keyCode,
                Screen.hasControlDown(), Screen.hasShiftDown(), Screen.hasAltDown());
        boolean item = findItemKey.matches(keyCode, scanCode) && modifiersFit(findItemKey, keyCode,
                Screen.hasControlDown(), Screen.hasShiftDown(), Screen.hasAltDown());
        //#endif
        if (!block && !item) return false;
        if (!inViewerWindow && typing(screen)) return false;
        Supplier<ItemStack> hover = hovered;
        if (hover == null) return false;
        ItemStack stack;
        try {
            stack = hover.get();
        } catch (RuntimeException | LinkageError e) {
            FindIt.LOGGER.debug("FindIt could not read the hovered item", e);
            return false;
        }
        // NEI Rewrite does not report a container's own slots on every version, so ask the screen
        if ((stack == null || stack.isEmpty()) && !inViewerWindow && screen instanceof AbstractContainerScreen<?> container
                && slotUnderMouse != null) {
            stack = slotUnderMouse.apply(container);
        }
        if (stack == null || stack.isEmpty()) return false;
        // with both keys on one button a block item searches for the block, anything else for the item
        if (block && stack.getItem() instanceof BlockItem blockItem) {
            Block b = blockItem.getBlock();
            FindIt.sendToServer(new Packets.FindBlock(BuiltInRegistries.BLOCK.getKey(b)));
            return true;
        }
        if (!item) return false;
        FindIt.sendToServer(new Packets.FindItem(stack.copy(), FindItConfig.ITEM_HIGHLIGHTING_EMPTY_ITEMSTACKS));
        return true;
    }

    /**
     * Whether a key press with these modifiers is meant for this mapping. Set by loader code where keys can be bound
     * with a modifier; without one, a press with Ctrl, Shift or Alt held is not the key (as in the original).
     */
    public static ModifierRule modifierRule = (mapping, ctrl, shift, alt) -> !ctrl && !shift && !alt;

    @FunctionalInterface
    public interface ModifierRule {
        boolean fits(KeyMapping mapping, boolean ctrl, boolean shift, boolean alt);
    }

    private static boolean modifiersFit(KeyMapping mapping, int key, boolean ctrl, boolean shift, boolean alt) {
        // a mapping bound to a modifier itself is pressed with that modifier down
        if (key == InputConstants.KEY_LSHIFT || key == InputConstants.KEY_RSHIFT
                || key == InputConstants.KEY_LCONTROL || key == InputConstants.KEY_RCONTROL
                || key == InputConstants.KEY_LALT || key == InputConstants.KEY_RALT) return true;
        return modifierRule.fits(mapping, ctrl, shift, alt);
    }

    private static boolean typing(Screen screen) {
        if (screen.getFocused() instanceof EditBox box && box.isFocused()) return true;
        // the recipe book's and the creative tab's search boxes take keys without being the screen's focused widget
        if (hasTypingBox(screen, true)) return true;
        java.util.function.BooleanSupplier v = viewerTyping;
        try {
            return v != null && v.getAsBoolean();
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** True when a field of {@code owner} (or of its recipe book) is a text box that has the keyboard. */
    private static boolean hasTypingBox(Object owner, boolean lookInRecipeBook) {
        for (Class<?> c = owner.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            // by field type, not name: names differ between versions and loaders
            Field[] fields;
            try {
                fields = c.getDeclaredFields();
            } catch (RuntimeException | LinkageError e) {
                continue; // a field of a class that is not installed
            }
            for (Field field : fields) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
                try {
                    field.setAccessible(true);
                    Object value = field.get(owner);
                    if (value instanceof EditBox box && box.isFocused() && box.isVisible()) return true;
                    if (lookInRecipeBook && value instanceof RecipeBookComponent book
                            //#if >=26.1.2
                            && ((RecipeBookComponent<?>) book).isVisible()
                            //#else
                            && book.isVisible()
                            //#endif
                            && hasTypingBox(book, false)) {
                        return true;
                    }
                } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                }
            }
        }
        return false;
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
        if (foundStack != null && FindItConfig.SEARCH_ITEMS_ON_GROUND
                && mc.player != null && mc.level != null) {
            int r = FindItConfig.SEARCH_RADIUS;
            // the original's box is centred on its client player's position, which is eye height in 1.7.10
            Vec3 p = mc.player.position().add(0, 1.62, 0);
            AABB box = new AABB(p.x - r, p.y - r, p.z - r, p.x + r, p.y + r, p.z + r);
            for (ItemEntity e : mc.level.getEntitiesOfClass(ItemEntity.class, box)) {
                if (Match.matches(foundStack, e.getItem(), FindItConfig.ITEM_HIGHLIGHTING_EMPTY_ITEMSTACKS)) {
                    groundItems.add(e);
                    if (groundItems.size() >= FindItConfig.MAX_RESPONSE_SIZE) break; // GTNH: 0 keeps one item
                }
            }
        }
    }

    /** Called when the player leaves the world. */
    public static void reset() {
        blocks = List.of();
        foundStack = null;
        groundItems.clear();
        particleVersion++;
        for (FindItParticle p : particles) p.remove();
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
        if (level == null || list.isEmpty()) return;
        var sprites = FindItParticle.dustSprites(mc);
        if (sprites == null) return;
        int n = list.size();
        int per = n <= 10 ? 12 : Math.max(12 - (n - 10) / 2, 2);
        var random = level.getRandom();
        int ver = particleVersion;
        for (BlockPos pos : list) {
            for (int i = 0; i < per; i++) {
                double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * random.nextDouble();
                double y = pos.getY() + 0.5 + (random.nextDouble() - 0.5) * random.nextDouble();
                double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * random.nextDouble();
                FindItParticle p = new FindItParticle(level, x, y, z, sprites, ver);
                mc.particleEngine.add(p);
                particles.add(p);
            }
        }
    }

    // ---- per tick ----

    /** END of every client tick. */
    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        tickSlots(mc, now);
        particles.removeIf(p -> !p.isAlive());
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
    /** Called per frame right before LevelRenderer finalizes gizmos, so outlines interpolate smoothly at frame rate. */
    public static void collectFrameGizmos() {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        if (mc.level == null || mc.player == null) return;
        if ((now / 500 & 1) == 0) return;
        List<BlockPos> shown = blocksToDraw(now);
        if (!shown.isEmpty()) drawBlocks(mc.level, shown);
        if (groundItemsToDraw(now)) drawGroundItems(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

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
     * pose and the camera position, and the outlines and particles are drawn here with the depth test off.
     */
    public static void renderWorld(PoseStack pose, Vec3 camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        if (mc.level == null || mc.player == null) return;
        if (!particles.isEmpty()) FindItParticle.renderAll(particles, pose, partial);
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
        double cx = Mth.lerp(partial, e.xo, e.getX());
        // the item is drawn above its hitbox, centred half a cube-height over bob: centre the box on it
        //#if >=26.1.2
        double cy = Mth.lerp(partial, e.yo, e.getY()) + bob + 0.1625; // here the model's bottom sits 1/16 over bob
        //#else
        double cy = Mth.lerp(partial, e.yo, e.getY()) + bob + 0.1;
        //#endif
        double cz = Mth.lerp(partial, e.zo, e.getZ());
        Vec3[] c = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double lx = (i & 1) == 0 ? -w : w;
            double ly = (i & 2) == 0 ? 0 : h;
            double lz = (i & 4) == 0 ? -w : w;
            c[i] = new Vec3(cx + lx * cos + lz * sin, cy + ly, cz - lx * sin + lz * cos);
        }
        return c;
    }

    //#if >=26.1.2
    private static void drawGroundItems(float partial) {
        groundItems.removeIf(e -> e.isRemoved());
        for (ItemEntity e : groundItems) {
            Vec3[] c = groundItemCorners(e, partial);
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
