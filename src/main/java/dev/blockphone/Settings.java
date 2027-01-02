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

    public static boolean installed(String app) { return Boolean.parseBoolean(VALUES.getProperty("installed." + app)); }
    public static void setInstalled(String app, boolean on) { set("installed." + app, String.valueOf(on)); }

    public static int best(String game) {
        try {
            return Integer.parseInt(VALUES.getProperty("best." + game, "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static void setBest(String game, int score) { set("best." + game, String.valueOf(score)); }

    public static String get(String key, String otherwise) { return VALUES.getProperty(key, otherwise); }
    public static void put(String key, String value) { set(key, value); }

    public static String lockWallpaper() { return wallpaper("lockWallpaper", "Wave"); }
    public static String homeWallpaper() { return wallpaper("homeWallpaper", "Bloom"); }

    private static String wallpaper(String key, String otherwise) {
        String name = VALUES.getProperty(key, otherwise);
        // Pictures have file names. Anything else that is not a built-in wallpaper is from an older version.
        return name.endsWith(".png") || Wallpapers.BUILT_IN.contains(name) ? name : otherwise;
    }

    public static void setLockWallpaper(String name) { set("lockWallpaper", name); }
    public static void setHomeWallpaper(String name) { set("homeWallpaper", name); }

    public static int volume() { return number("volume", 7); }
    public static void setVolume(int value) { set("volume", String.valueOf(Math.max(0, Math.min(10, value)))); }

    private static int number(String key, int otherwise) {
        try {
            return Integer.parseInt(VALUES.getProperty(key, String.valueOf(otherwise)));
        } catch (NumberFormatException e) {
            return otherwise;
        }
    }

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
