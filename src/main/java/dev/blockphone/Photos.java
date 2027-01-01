package dev.blockphone;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** The gallery: phone photos and saved pictures in the screenshots folder. */
public final class Photos {
    public record Picture(Identifier texture, int width, int height) {}

    private static final Map<Path, Picture> LOADED = new HashMap<>();
    private static int next;

    private Photos() {}

    static Path folder(Minecraft mc) {
        return mc.gameDirectory.toPath().resolve("screenshots");
    }

    static Path newFile(Minecraft mc, String prefix) {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss.SSS"));
        return folder(mc).resolve(prefix + time + ".png");
    }

    /** Newest first. */
    public static List<Path> list() {
        Path folder = folder(Minecraft.getInstance());
        if (!Files.isDirectory(folder)) return List.of();
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(f -> f.getFileName().toString().matches("phone_.*\\.png"))
                    .sorted((a, b) -> Long.compare(b.toFile().lastModified(), a.toFile().lastModified()))
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    public static Picture load(Path file) {
        Picture known = LOADED.get(file);
        if (known != null) return known;
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage image = NativeImage.read(in);
            Identifier id = Identifier.fromNamespaceAndPath("blockphone", "picture_" + next++);
            Picture picture = new Picture(id, image.getWidth(), image.getHeight());
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Block Phone picture", image));
            LOADED.put(file, picture);
            return picture;
        } catch (IOException e) {
            return null;
        }
    }

    public static void delete(Path file) {
        Picture picture = LOADED.remove(file);
        if (picture != null) Minecraft.getInstance().getTextureManager().release(picture.texture());
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            Phone.message(Minecraft.getInstance(), "Could not delete it");
        }
    }
}
