package dev.blockphone;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class Settings {
    private static final Properties VALUES = new Properties();

    private Settings() {}

    /** The relay's address with ?key=password on the end. Empty means messages and calls are off. */
    public static String relay() { return VALUES.getProperty("relay", "").trim(); }
    public static void setRelay(String link) { set("relay", link.trim()); }

    public static String lockWallpaper() { return VALUES.getProperty("lockWallpaper", "Sky"); }
    public static String homeWallpaper() { return VALUES.getProperty("homeWallpaper", "Hills"); }

    public static void setLockWallpaper(String name) { set("lockWallpaper", name); }
    public static void setHomeWallpaper(String name) { set("homeWallpaper", name); }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("blockphone.properties");
    }

    static void load() {
        if (!Files.exists(file())) return;
        try (Reader in = Files.newBufferedReader(file())) {
            VALUES.load(in);
        } catch (IOException ignored) {
            // Defaults are fine.
        }
    }

    private static void set(String key, String value) {
        VALUES.setProperty(key, value);
        try (Writer out = Files.newBufferedWriter(file())) {
            VALUES.store(out, "Block Phone");
        } catch (IOException ignored) {
            // The choice still applies until the game closes.
        }
    }
}
