package gtnhqol.findit.smoketest;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import gtnhqol.findit.FindIt;
import gtnhqol.findit.FindItConfig;
import gtnhqol.findit.client.FindItClient;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * FindIt's test driver (26.x). Never part of the mod's jar: each loader builds it with a small entry class into its own
 * jar ({@code tools/build.sh <mc> --driver}).
 *
 * <p>Runs the commands of {@code <game dir>/findit-smoketest/script.txt} one per tick and writes {@code PASS} / {@code FAIL}
 * lines to {@code findit-smoketest/out.log}. Mouse positions are GUI-scaled.
 */
public final class FindItSmoke {

    private static final Logger LOG = LoggerFactory.getLogger("FINDIT-SMOKE");
    private static final String WORLD = "finditest";

    private final Deque<String> queue = new ArrayDeque<>();
    private final Path dir = Path.of("findit-smoketest").toAbsolutePath();
    private final Path out = dir.resolve("out.log");
    private int waitTicks, menuTicks, errors, passes, fails;
    private boolean started, waitingForWorld, wrapped;
    private String section = "";
    private double lastX = -1, lastY = -1;
    private final java.util.List<String> sent = new java.util.concurrent.CopyOnWriteArrayList<>();
    private final java.util.List<String> sentToPlayer = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Set while a "shot ... blink" waits for the outline's visible half. */
    private String pendingShot;
    private int pendingTries, pendingAttempts, pendingWant;
    private volatile boolean shotDone, shotPending;
    private final java.util.Map<String, int[]> pixels = new java.util.HashMap<>();

    public FindItSmoke() {
        try {
            Files.createDirectories(dir.resolve("shots"));
            Files.writeString(out, "");
            Path script = dir.resolve("script.txt");
            if (Files.exists(script)) queue.addAll(Files.readAllLines(script));
        } catch (IOException e) {
            throw new RuntimeException("FindIt smoke test: cannot set up " + dir, e);
        }
        report("driver loaded");
    }

    private static Screen screen(Minecraft mc) {
        return mc.gui.screen();
    }

    /** Call at the end of every client tick. */
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!started) {
            if (!mc.isGameLoadFinished() || mc.level != null || screen(mc) == null) {
                menuTicks = 0;
                return;
            }
            if (++menuTicks < 40) return;
            started = true;
            report("READY title screen");
        }
        if (waitingForWorld) {
            if (mc.player == null || mc.level == null || screen(mc) != null) return;
            waitingForWorld = false;
            waitTicks = 60;
            report("IN_WORLD " + WORLD);
            return;
        }
        if (pendingShot != null) {
            blinkShot(mc);
            return;
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        while (!queue.isEmpty()) {
            String line = queue.poll().strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            try {
                run(mc, line);
            } catch (Throwable t) {
                errors++;
                StringWriter sw = new StringWriter();
                t.printStackTrace(new PrintWriter(sw));
                report("ERROR in '" + line + "': " + sw);
            }
            break;
        }
    }

    private void run(Minecraft mc, String line) throws Exception {
        String[] a = line.split("\\s+");
        Window w = mc.getWindow();
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "section" -> {
                section = line.substring(8).strip();
                report("== " + section);
            }
            case "world" -> {
                wrapPackets();
                if (mc.getLevelSource().levelExists(WORLD)) {
                    mc.createWorldOpenFlows().openWorld(WORLD, () -> mc.gui.setScreen(new TitleScreen()));
                } else {
                    LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE,
                            LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(12345L, false, false),
                            WorldPresets::createNormalWorldDimensions, new TitleScreen());
                }
                waitingForWorld = true;
                report("opening world " + WORLD);
            }
            case "wait" -> waitTicks = Integer.parseInt(a[1]);
            case "cmd" -> {
                String c = line.substring(line.indexOf(' ') + 1);
                mc.player.connection.sendCommand(c.startsWith("/") ? c.substring(1) : c);
                waitTicks = 4;
            }
            case "inv" -> {
                mc.gui.setScreen(new InventoryScreen(mc.player));
                waitTicks = 15;
                report("opened inventory");
            }
            case "close" -> {
                if (screen(mc) != null) screen(mc).onClose();
                waitTicks = 5;
            }
            case "useblock" -> { // useblock dx dy dz: right-click the block at that offset from the player's feet
                BlockPos p = mc.player.blockPosition().offset(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
                var result = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false));
                waitTicks = 20;
                report("used block " + p.toShortString() + ": " + result);
            }
            case "guiscale" -> {
                mc.options.guiScale().set(Integer.parseInt(a[1]));
                mc.resizeGui();
                waitTicks = 20;
                report("gui scale " + w.getGuiScale() + " (" + w.getGuiScaledWidth() + "x" + w.getGuiScaledHeight() + ")");
            }
            case "filter" -> { // filter <text>: the recipe viewer's search text
                var rt = SmokeJei.runtime;
                if (rt == null) {
                    check("recipe viewer runtime is there", false, "no JEI runtime");
                } else {
                    rt.getIngredientFilter().setFilterText(line.substring(7).strip());
                    waitTicks = 12;
                }
            }
            case "set" -> { // set <FindItConfig field> <value>
                Field f = FindItConfig.class.getField(a[1]);
                if (f.getType() == boolean.class) f.setBoolean(null, Boolean.parseBoolean(a[2]));
                else f.setInt(null, Integer.parseInt(a[2]));
                report("config " + a[1] + "=" + a[2]);
            }
            case "move" -> moveMouse(mc, Double.parseDouble(a[1]), Double.parseDouble(a[2])); // move <gui x> <gui y>
            case "hover" -> hover(mc, a[1]); // hover <item id>: move the mouse over that item in the recipe viewer's list
            case "key" -> {
                if (lastX >= 0) moveMouse(mc, lastX, lastY); // a late event of the real pointer may have moved it
                int key = a[1].equalsIgnoreCase("esc") ? GLFW.GLFW_KEY_ESCAPE : GLFW.GLFW_KEY_A + (a[1].toUpperCase(Locale.ROOT).charAt(0) - 'A');
                Method keyPress = method(mc.keyboardHandler.getClass(), "keyPress", long.class, int.class, KeyEvent.class);
                KeyEvent ev = new KeyEvent(key, GLFW.glfwGetKeyScancode(key), 0);
                keyPress.invoke(mc.keyboardHandler, w.handle(), GLFW.GLFW_PRESS, ev);
                keyPress.invoke(mc.keyboardHandler, w.handle(), GLFW.GLFW_RELEASE, ev);
                waitTicks = 2;
                report("pressed " + a[1]);
            }
            case "shot" -> { // shot <name> [blink]: a screenshot, counting the outline and highlight colours in it
                if (a.length > 2 && a[2].equals("blink")) {
                    pendingShot = a[1];
                    pendingTries = 0;
                    pendingAttempts = 0;
                    pendingWant = a.length > 3 ? (a[3].equals("red") ? 0 : 1) : -1;
                } else {
                    if (lastX >= 0) moveMouse(mc, lastX, lastY);
                    shot(mc, a[1]);
                    shotDone = false;
                    waitTicks = 8;
                }
            }
            case "px" -> { // px <shot> <red|purple|orange> <min>
                int[] c = pixels.get(a[1]);
                int idx = switch (a[2]) { case "red" -> 0; case "purple" -> 1; default -> 2; };
                check("shot " + a[1] + " has " + a[2] + " pixels (>= " + a[3] + ")", c != null && c[idx] >= Integer.parseInt(a[3]),
                        c == null ? "no shot" : String.valueOf(c[idx]));
            }
            case "pxnone" -> {
                int[] c = pixels.get(a[1]);
                int idx = switch (a[2]) { case "red" -> 0; case "purple" -> 1; default -> 2; };
                check("shot " + a[1] + " has no " + a[2] + " pixels (<= 5)", c != null && c[idx] <= 5, c == null ? "no shot" : String.valueOf(c[idx]));
            }
            case "expect" -> { // expect <probe> <value>
                String got = probe(mc, a[1]);
                check(a[1] + " == " + a[2], got.equals(a[2]), got);
            }
            case "expectmin" -> {
                String got = probe(mc, a[1]);
                check(a[1] + " >= " + a[2], Integer.parseInt(got) >= Integer.parseInt(a[2]), got);
            }
            case "clear" -> {
                sent.clear();
                sentToPlayer.clear();
                FindItClient.reset();
                report("cleared FindIt's client state and the packet log");
            }
            case "print" -> report("PROBE " + a[1] + " = " + probe(mc, a[1]));
            case "quit" -> {
                report("QUIT errors=" + errors + " passes=" + passes + " fails=" + fails);
                mc.stop();
            }
            default -> {
                errors++;
                report("ERROR unknown command '" + line + "'");
            }
        }
    }

    // ---- hover ----

    private boolean moveMouse(Minecraft mc, double gx, double gy) throws ReflectiveOperationException {
        Window w = mc.getWindow();
        lastX = gx;
        lastY = gy;
        double rx = gx * w.getScreenWidth() / w.getGuiScaledWidth();
        double ry = gy * w.getScreenHeight() / w.getGuiScaledHeight();
        method(mc.mouseHandler.getClass(), "onMove", long.class, double.class, double.class).invoke(mc.mouseHandler, w.handle(), rx, ry);
        return Math.abs(mc.mouseHandler.xpos() - rx) < 0.01;
    }

    private String hoveredId() {
        var h = FindItClient.hovered;
        if (h == null) return "<no supplier>";
        ItemStack s = h.get();
        return s == null || s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    private void hover(Minecraft mc, String id) throws ReflectiveOperationException {
        Window w = mc.getWindow();
        boolean immediate = true;
        java.util.Set<String> seen = new java.util.TreeSet<>();
        for (int gy = 12; gy < w.getGuiScaledHeight() - 12; gy += 8) {
            for (int gx = w.getGuiScaledWidth() / 2; gx < w.getGuiScaledWidth() - 2; gx += 8) {
                immediate &= moveMouse(mc, gx, gy);
                String got = hoveredId();
                if (!got.isEmpty()) seen.add(got);
                if (got.equals(id)) {
                    check("the recipe viewer reports " + id + " under the mouse", true, got + " at " + gx + "," + gy);
                    waitTicks = 3;
                    return;
                }
            }
        }
        check("the recipe viewer reports " + id + " under the mouse", false,
                "mouse moves immediate=" + immediate + ", supplier=" + (FindItClient.hovered != null) + ", saw " + seen);
    }

    // ---- screenshots ----

    private void blinkShot(Minecraft mc) {
        // the outlines blink: on while (millis / 500) is odd. Shoot early in the on half.
        long now = System.currentTimeMillis();
        long phase = now % 1000;
        if (shotDone) { // the last shot's result is in: keep it, or try again in the next visible half
            shotDone = false;
            int[] c = pixels.get(pendingShot);
            pendingAttempts++;
            if (pendingWant < 0 || (c != null && c[pendingWant] > 0) || pendingAttempts >= 6) {
                report("shot " + pendingShot + " took " + pendingAttempts + " attempt(s)");
                pendingShot = null;
                waitTicks = 8;
            }
            return;
        }
        if (shotPending) return;
        if (phase >= 560 && phase < 760 || ++pendingTries > 400) {
            shotPending = true;
            shot(mc, pendingShot);
            pendingTries = 0;
        }
    }

    private void shot(Minecraft mc, String name) {
        Path file = dir.resolve("shots").resolve(name + ".png");
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
        }
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(file);
                pixels.put(name, count(image));
                int[] c = pixels.get(name);
                shotPending = false;
                shotDone = true;
                report("SHOT " + name + " " + image.getWidth() + "x" + image.getHeight() + " gui=" + mc.getWindow().getGuiScale()
                        + " red=" + c[0] + " purple=" + c[1] + " orange=" + c[2]);
            } catch (IOException e) {
                errors++;
                report("ERROR screenshot " + file + ": " + e);
            }
        });
    }

    /** Pixels near the block outline's red, the ground outline's purple and the slot highlight's orange. */
    private static int[] count(NativeImage image) {
        int[] n = new int[3];
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int p = image.getPixel(x, y);
                int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
                if (r > 235 && g < 25 && b < 25) n[0]++;
                else if (r > 150 && r < 215 && g < 40 && b > 225) n[1]++;
                else if (r > 225 && g > 110 && g < 160 && b < 70) n[2]++;
            }
        }
        return n;
    }

    // ---- probes into FindIt's client state ----

    private String probe(Minecraft mc, String name) throws ReflectiveOperationException {
        return switch (name) {
            case "blocks" -> String.valueOf(((Collection<?>) field("blocks")).size());
            case "ground" -> String.valueOf(((Collection<?>) field("groundItems")).size());
            case "slots" -> String.valueOf(((Collection<?>) field("highlightSlots")).size());
            case "particles" -> String.valueOf(((Collection<?>) field("particles")).size());
            case "found" -> {
                Object s = field("foundStack");
                yield s == null ? "none" : BuiltInRegistries.ITEM.getKey(((ItemStack) s).getItem()).toString();
            }
            case "screen" -> screen(mc) == null ? "none" : screen(mc).getClass().getSimpleName();
            case "sentblock" -> String.valueOf(sent.stream().filter(s -> s.startsWith("FindBlock")).count());
            case "sentitem" -> String.valueOf(sent.stream().filter(s -> s.startsWith("FindItem")).count());
            case "gotblock" -> String.valueOf(sentToPlayer.stream().filter(s -> s.startsWith("BlockFound")).count());
            case "gotitem" -> String.valueOf(sentToPlayer.stream().filter(s -> s.startsWith("ItemFound")).count());
            case "packets" -> sent + " / " + sentToPlayer;
            default -> throw new IllegalArgumentException("unknown probe " + name);
        };
    }

    private static Object field(String name) throws ReflectiveOperationException {
        Field f = FindItClient.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(null);
    }

    /** Logs the packets FindIt sends each way (client to server here, server to player on the integrated server). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void wrapPackets() {
        if (wrapped) return;
        wrapped = true;
        Consumer<Object> toServer = (Consumer) FindIt.toServer;
        FindIt.toServer = p -> {
            sent.add(describe(p));
            toServer.accept(p);
        };
        BiConsumer<ServerPlayer, Object> toPlayer = (BiConsumer) FindIt.toPlayer;
        FindIt.toPlayer = (pl, p) -> {
            sentToPlayer.add(describe(p));
            toPlayer.accept(pl, p);
        };
    }

    private static String describe(Object packet) {
        return packet.getClass().getSimpleName() + (packet instanceof Record ? packet.toString().replaceFirst("^[^\\[]*", "") : "");
    }

    // ---- plumbing ----

    private void check(String what, boolean ok, String got) {
        if (ok) passes++;
        else fails++;
        report((ok ? "PASS " : "FAIL ") + section + ": " + what + (ok ? "" : "  -> got: " + got) + (ok && got != null && !got.isEmpty() ? "  (" + got + ")" : ""));
    }

    private static Method method(Class<?> owner, String name, Class<?>... params) throws NoSuchMethodException {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
            }
        }
        throw new NoSuchMethodException(owner.getName() + "." + name);
    }

    private synchronized void report(String msg) {
        LOG.info("[FINDIT-SMOKE] {}", msg);
        try {
            Files.writeString(out, msg + "\n", StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }
}
