package dev.blockphone.ui;

import dev.blockphone.Alarms;
import dev.blockphone.BlockPhone;
import dev.blockphone.Compass;
import dev.blockphone.Phone;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** What the phone puts on your screen: the camera's viewfinder, the compass bar and ringing alarms. */
public final class CameraHud {
    private CameraHud() {}

    /** The part of the screen that ends up in a photo: left, top, width, height. */
    public static int[] frame(int width, int height) {
        int top = 14, space = height - top - 22;
        float shape = Phone.sideways() ? 16 / 9f : 9 / 16f;
        int h = Math.min(space, (int) ((width - 12) / shape));
        int w = Math.min(width - 12, Math.round(h * shape));
        return new int[]{(width - w) / 2, top + (space - h) / 2, w, h};
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        alarm(graphics);
        if (!Compass.onScreen() || mc.player == null || mc.screen != null) return;
        int mid = graphics.guiWidth() / 2;
        graphics.fill(mid - 70, 3, mid + 70, 17, 0xB0101014);
        float heading = Compass.heading(mc.player.getYRot());
        for (int i = 0; i < 8; i++) {
            float off = ((i * 45 - heading) % 360 + 540) % 360 - 180;
            if (Math.abs(off) > 80) continue;
            graphics.drawCenteredString(mc.font, Compass.SHORT[i], mid + (int) (off * 0.8f), 6,
                    i == 0 ? 0xFFFF5555 : 0xFFFFFFFF);
        }
        graphics.fill(mid, 17, mid + 1, 21, 0xFFFFD54A);
    }

    private static void alarm(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (Alarms.ringing() == null || mc.screen != null) return;
        String key = mc.options.keySwapOffhand.getTranslatedKeyMessage().getString();
        String text = "\u23F0 Alarm " + Alarms.ringing() + "   [" + key + "] Stop";
        int wide = mc.font.width(text) + 16, mid = graphics.guiWidth() / 2;
        graphics.fill(mid - wide / 2, 26, mid + wide / 2, 42, 0xE0101014);
        graphics.drawCenteredString(mc.font, text, mid, 30, 0xFFFFD54A);
    }

    /** Black everywhere that will not be in the picture. */
    public static void viewfinder(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        int width = graphics.guiWidth(), height = graphics.guiHeight();
        int[] f = frame(width, height);
        graphics.fill(0, 0, width, f[1], 0xFF000000);
        graphics.fill(0, f[1] + f[3], width, height, 0xFF000000);
        graphics.fill(0, f[1], f[0], f[1] + f[3], 0xFF000000);
        graphics.fill(f[0] + f[2], f[1], width, f[1] + f[3], 0xFF000000);
        graphics.drawCenteredString(mc.font, Phone.selfie() ? "SELFIE" : "PHOTO", width / 2, 3, 0xFFFFD54A);
        String flip = BlockPhone.FLIP_CAMERA.getTranslatedKeyMessage().getString();
        String hint = "[Left click] Photo   [" + flip + "] Flip   "
                + (Phone.selfie() ? "[Wheel] Distance   " : "") + "[Right click] Back";
        graphics.drawCenteredString(mc.font, hint, width / 2, height - 14, 0xFFFFFFFF);
        alarm(graphics);
    }
}
