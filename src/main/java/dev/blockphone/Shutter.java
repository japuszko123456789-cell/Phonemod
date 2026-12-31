package dev.blockphone;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Takes photos of the world before the hand and menus are drawn on top. */
public final class Shutter {
    private static final Identifier PHOTO = Identifier.fromNamespaceAndPath("blockphone", "last_photo");

    private static int timer;
    private static int frames;
    private static boolean selfie;
    private static CameraType before;
    private static float photoAspect = 1;
    private static boolean hasPhoto;
    private static Path lastFile;
    /** How far the selfie camera sits from your face, in blocks. */
    public static float distance = 1.8f;
    /** True while the fullscreen camera is showing the selfie view. */
    public static boolean previewingSelfie;

    private Shutter() {}

    public static Identifier photo() { return hasPhoto ? PHOTO : null; }
    public static float photoAspect() { return photoAspect; }
    public static Path lastFile() { return lastFile; }
    public static boolean busy() { return timer > 0 || frames > 0; }

    public static boolean selfieView() {
        return (previewingSelfie || (busy() && selfie))
                && Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_FRONT;
    }

    public static void shoot(Minecraft mc, boolean asSelfie, int delayTicks) {
        if (busy() || mc.player == null) return;
        selfie = asSelfie;
        before = mc.options.getCameraType();
        mc.options.setCameraType(asSelfie ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
        if (delayTicks > 0) timer = delayTicks;
        else frames = 3; // give the new camera angle a moment to be drawn
    }

    public static void cancel() {
        timer = 0;
        frames = 0;
    }

    static void tick(Minecraft mc) {
        if (timer <= 0) return;
        if (mc.player == null) {
            cancel();
            return;
        }
        if (timer % 20 == 0) Phone.message(mc, "Photo in " + timer / 20 + "...");
        if (--timer == 0) frames = 2;
    }

    /** Called every frame, after the world and before the hand. */
    public static void worldDrawn(Minecraft mc) {
        if (frames <= 0 || --frames > 0) return;
        boolean crop = Phone.portrait();
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> save(mc, image, crop));
        mc.options.setCameraType(before);
    }

    private static void save(Minecraft mc, NativeImage full, boolean portrait) {
        NativeImage image = full;
        if (portrait) {
            int width = Math.min(full.getWidth(), full.getHeight() * 9 / 16);
            image = new NativeImage(width, full.getHeight(), false);
            full.copyRect(image, (full.getWidth() - width) / 2, 0, 0, 0, width, full.getHeight(), false, false);
            full.close();
        }
        try {
            Path folder = mc.gameDirectory.toPath().resolve("screenshots");
            Files.createDirectories(folder);
            String name = "phone_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss.SSS")) + ".png";
            image.writeToFile(folder.resolve(name));
            lastFile = folder.resolve(name);
            Phone.message(mc, "Saved to screenshots: " + name);
        } catch (IOException e) {
            Phone.message(mc, "Could not save the photo: " + e.getMessage());
        }
        photoAspect = image.getWidth() / (float) image.getHeight();
        // The texture now owns the image and frees the previous one.
        NativeImage pixels = image;
        mc.getTextureManager().register(PHOTO, new DynamicTexture(() -> "Block Phone photo", pixels));
        hasPhoto = true;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.8f));
    }
}
