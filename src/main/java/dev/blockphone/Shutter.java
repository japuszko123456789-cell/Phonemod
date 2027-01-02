package dev.blockphone;

import com.mojang.blaze3d.platform.NativeImage;
import dev.blockphone.ui.CameraHud;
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

    private static NativeImage crop(NativeImage whole, int[] frame, int guiWidth, int guiHeight) {
        int x = frame[0] * whole.getWidth() / guiWidth, y = frame[1] * whole.getHeight() / guiHeight;
        int w = Math.max(1, frame[2] * whole.getWidth() / guiWidth), h = Math.max(1, frame[3] * whole.getHeight() / guiHeight);
        NativeImage part = new NativeImage(w, h, false);
        for (int row = 0; row < h; row++) {
            for (int col = 0; col < w; col++) part.setPixel(col, row, whole.getPixel(x + col, y + row));
        }
        return part;
    }

    /** Called every frame, after the world and before the hand. */
    public static void worldDrawn(Minecraft mc) {
        if (!wanted) return;
        wanted = false;
        int guiWidth = mc.getWindow().getGuiScaledWidth(), guiHeight = mc.getWindow().getGuiScaledHeight();
        int[] frame = CameraHud.frame(guiWidth, guiHeight);
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), whole -> {
            Path file = Photos.newFile(mc, "phone_");
            try (whole; NativeImage image = crop(whole, frame, guiWidth, guiHeight)) {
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
