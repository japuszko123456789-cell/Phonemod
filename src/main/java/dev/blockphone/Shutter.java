package dev.blockphone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Takes photos of the world before the hand and menus are drawn on top. */
public final class Shutter {
    private static boolean wanted;
    private static Path lastFile;
    /** How far the selfie camera sits from your face, in blocks. */
    public static float distance = 1.8f;

    private Shutter() {}

    public static Path lastFile() { return lastFile; }

    public static void shoot() {
        wanted = true;
    }

    public static boolean selfieView() {
        return Phone.stage() == Phone.Stage.CAMERA && Phone.selfie();
    }

    /** Called every frame, after the world and before the hand. */
    public static void worldDrawn(Minecraft mc) {
        if (!wanted) return;
        wanted = false;
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
            Path file = Photos.newFile(mc, "phone_");
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
                lastFile = file;
                Phone.message(mc, "Photo saved to your gallery");
            } catch (IOException e) {
                Phone.message(mc, "Could not save the photo");
            }
            Phone.click(1.9f);
        });
    }
}
