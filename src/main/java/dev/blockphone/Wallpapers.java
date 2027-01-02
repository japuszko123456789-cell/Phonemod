package dev.blockphone;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** The still pictures that come with the phone, and your own from the gallery. */
public final class Wallpapers {
    public static final List<String> BUILT_IN = List.of("Wave", "Bloom", "Silk", "Dunes", "Aurora");

    private Wallpapers() {}

    /** A built-in name, or the file name of a gallery picture. */
    public static Photos.Picture get(String name) {
        if (!BUILT_IN.contains(name)) {
            Path file = Photos.folder(Minecraft.getInstance()).resolve(name);
            Photos.Picture picture = Files.exists(file) ? Photos.load(file) : null;
            if (picture != null) return picture;
            name = "Wave";
        }
        Identifier id = Identifier.fromNamespaceAndPath("blockphone", "textures/wallpaper/" + name.toLowerCase() + ".png");
        return new Photos.Picture(id, 360, 640);
    }
}
