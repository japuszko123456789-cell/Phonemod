package dev.blockphone;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Wallpapers drawn by the mod. Sky and Hills change with the Minecraft day. */
public final class Wallpapers {
    public static final List<String> BUILT_IN = List.of("Sky", "Hills", "Stars", "Candy");
    private static final int W = 90;
    private static final int H = 160;
    private static final Set<String> MADE = new HashSet<>();

    private Wallpapers() {}

    /** A built-in name, or the file name of a gallery picture. */
    public static Photos.Picture get(String name) {
        if (!BUILT_IN.contains(name)) {
            Path file = Photos.folder(Minecraft.getInstance()).resolve(name);
            Photos.Picture picture = Files.exists(file) ? Photos.load(file) : null;
            if (picture != null) return picture;
            name = "Sky";
        }
        int phase = phase();
        String key = "wall_" + name.toLowerCase() + "_" + phase;
        Identifier id = Identifier.fromNamespaceAndPath("blockphone", key);
        if (MADE.add(key)) {
            NativeImage image = paint(name, phase);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Block Phone wallpaper", image));
        }
        return new Photos.Picture(id, W, H);
    }

    /** 0 morning, 1 day, 2 sunset, 3 night. */
    public static int phase() {
        var level = Minecraft.getInstance().level;
        long t = level == null ? 6000 : level.getDayTime() % 24000;
        if (t < 2000) return 0;
        if (t < 11000) return 1;
        if (t < 13500) return 2;
        return t < 22500 ? 3 : 0;
    }

    private static NativeImage paint(String name, int phase) {
        int[] top = {0xFF6F9BE8, 0xFF2F7BE0, 0xFF3B2C6E, 0xFF050818};
        int[] bottom = {0xFFFFC9A0, 0xFFA8D8FF, 0xFFFF8A4C, 0xFF1B2552};
        NativeImage image = new NativeImage(W, H, false);
        java.util.Random random = new java.util.Random(7);
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int color = switch (name) {
                    case "Stars" -> mix(0xFF02030C, 0xFF1E1650, y / (float) H);
                    case "Candy" -> mix(0xFFFF6FB5, 0xFF6C5CE7, (x + y) / (float) (W + H));
                    default -> mix(top[phase], bottom[phase], y / (float) H);
                };
                if (name.equals("Sky")) {
                    // Square sun or moon, like the real one.
                    int sunY = phase == 1 ? 78 : phase == 3 ? 84 : 112;
                    if (x >= 56 && x < 72 && y >= sunY && y < sunY + 16) color = phase == 3 ? 0xFFDDE6F5 : 0xFFFFE45C;
                }
                if (name.equals("Hills")) {
                    int back = (int) (104 + 12 * Math.sin(x / 13.0));
                    int front = (int) (128 + 10 * Math.sin(x / 9.0 + 2));
                    float dark = phase == 3 ? 0.35f : phase == 2 ? 0.7f : 1f;
                    if (y >= back / 2 * 2) color = mix(0xFF000000, 0xFF3F8F4A, dark);
                    if (y >= front / 2 * 2) color = mix(0xFF000000, 0xFF5CB350, dark);
                }
                image.setPixel(x, y, color);
            }
        }
        if (name.equals("Stars") || (name.equals("Sky") && phase == 3)) {
            for (int i = 0; i < 90; i++) image.setPixel(random.nextInt(W), random.nextInt(H * 2 / 3), 0xFFFFFFFF);
        }
        return image;
    }

    private static int mix(int a, int b, float t) {
        int r = (int) ((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t);
        int g = (int) ((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
        int blue = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | blue;
    }
}
