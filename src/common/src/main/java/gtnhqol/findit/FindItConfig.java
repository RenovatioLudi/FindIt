package gtnhqol.findit;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** The settings GTNH FindIt keeps in its config file, read from config/findit.properties. */
public final class FindItConfig {
    public static int SEARCH_RADIUS = 16;
    public static int SEARCH_COOLDOWN = 10;
    public static int MAX_RESPONSE_SIZE = 20;
    public static boolean ENABLE_ROTATE_VIEW = false;
    public static boolean USE_PARTICLE_HIGHLIGHTER = false;
    public static boolean SEARCH_ITEMS_ON_GROUND = true;
    public static int ITEM_HIGHLIGHTING_DURATION = 10;
    public static int BLOCK_HIGHLIGHTING_DURATION = 8;
    public static String ITEM_HIGHLIGHTING_COLOR = "FFFF8726";
    public static boolean ITEM_HIGHLIGHTING_EMPTY_ITEMSTACKS = true;

    private FindItConfig() {}

    public static void load(Path configDir) {
        Path file = configDir.resolve(FindIt.MODID + ".properties");
        Properties p = new Properties();
        if (Files.exists(file)) {
            try (Reader r = Files.newBufferedReader(file)) {
                p.load(r);
            } catch (IOException e) {
                FindIt.LOGGER.warn("Could not read {}", file, e);
            }
        }
        SEARCH_RADIUS = Math.max(1, getInt(p, "SearchRadius", 16));
        SEARCH_COOLDOWN = Math.max(0, getInt(p, "SearchCooldown", 10));
        MAX_RESPONSE_SIZE = Math.max(0, getInt(p, "MaxResponseSize", 20));
        ENABLE_ROTATE_VIEW = getBool(p, "EnableRotateView", false);
        USE_PARTICLE_HIGHLIGHTER = getBool(p, "UseParticleHighlighter", false);
        SEARCH_ITEMS_ON_GROUND = getBool(p, "SearchItemsOnGround", true);
        ITEM_HIGHLIGHTING_DURATION = Math.max(1, getInt(p, "ItemHighlightingDuration", 10));
        BLOCK_HIGHLIGHTING_DURATION = Math.max(1, getInt(p, "BlockHighlightingDuration", 8));
        ITEM_HIGHLIGHTING_COLOR = p.getProperty("ItemHighlightingColor", "FFFF8726").trim();
        ITEM_HIGHLIGHTING_EMPTY_ITEMSTACKS = getBool(p, "ItemHighlightingEmptyItemStacks", true);
        save(file);
    }

    /** The slot highlight colour as ARGB. A value that does not parse gives the default, as in GTNH. */
    public static int itemHighlightColor() {
        try {
            return Integer.parseUnsignedInt(ITEM_HIGHLIGHTING_COLOR, 16);
        } catch (NumberFormatException e) {
            return 0xFFFF8726;
        }
    }

    private static int getInt(Properties p, String key, int def) {
        try {
            return Integer.parseInt(p.getProperty(key, Integer.toString(def)).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static boolean getBool(Properties p, String key, boolean def) {
        String v = p.getProperty(key);
        return v == null ? def : Boolean.parseBoolean(v.trim());
    }

    private static void save(Path file) {
        String text = "# FindIt settings\n"
                + "# Radius to search within\nSearchRadius=" + SEARCH_RADIUS + "\n"
                + "# Search cooldown in ticks\nSearchCooldown=" + SEARCH_COOLDOWN + "\n"
                + "# Maximum number of positions that can be displayed by item/block search\nMaxResponseSize=" + MAX_RESPONSE_SIZE + "\n"
                + "# Rotate the player's view to face found items/blocks after searching\nEnableRotateView=" + ENABLE_ROTATE_VIEW + "\n"
                + "# Use particles for the block highlighter instead of outlining found blocks\nUseParticleHighlighter=" + USE_PARTICLE_HIGHLIGHTER + "\n"
                + "# Search items dropped on the ground\nSearchItemsOnGround=" + SEARCH_ITEMS_ON_GROUND + "\n"
                + "# Item highlighting duration in seconds\nItemHighlightingDuration=" + ITEM_HIGHLIGHTING_DURATION + "\n"
                + "# Block highlighting duration in seconds\nBlockHighlightingDuration=" + BLOCK_HIGHLIGHTING_DURATION + "\n"
                + "# Slot highlight colour, ARGB hex without 0x\nItemHighlightingColor=" + ITEM_HIGHLIGHTING_COLOR + "\n"
                + "# If true, stack size is ignored. If false, only stacks above zero count. For barrels and drawers\n"
                + "ItemHighlightingEmptyItemStacks=" + ITEM_HIGHLIGHTING_EMPTY_ITEMSTACKS + "\n";
        try {
            Files.createDirectories(file.getParent());
            try (Writer w = Files.newBufferedWriter(file)) {
                w.write(text);
            }
        } catch (IOException e) {
            FindIt.LOGGER.warn("Could not write {}", file, e);
        }
    }
}
