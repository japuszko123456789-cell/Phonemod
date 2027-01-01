package dev.blockphone.ui;

import dev.blockphone.BlockPhone;
import dev.blockphone.Phone;
import dev.blockphone.net.Social;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** The camera's frame and key hints. You can walk and look around while it is up. */
public final class CameraHud {
    private CameraHud() {}

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        // Calls are always announced, so you know when your microphone is live.
        String call = Social.banner();
        if (call != null && mc.screen == null) {
            int wide = mc.font.width(call) + 16;
            graphics.fill(graphics.guiWidth() / 2 - wide / 2, 20, graphics.guiWidth() / 2 + wide / 2, 36, 0xE0101014);
            graphics.drawCenteredString(mc.font, call, graphics.guiWidth() / 2, 24, 0xFF7CF08A);
        }
        if (Phone.stage() != Phone.Stage.CAMERA || mc.screen != null) return;
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        graphics.fill(0, 0, w, 16, 0xC0000000);
        graphics.fill(0, h - 22, w, h, 0xC0000000);
        graphics.fill(0, 16, 6, h - 22, 0xC0000000);
        graphics.fill(w - 6, 16, w, h - 22, 0xC0000000);
        graphics.drawCenteredString(mc.font, Phone.selfie() ? "SELFIE" : "PHOTO", w / 2, 4, 0xFFFFD54A);
        String flip = BlockPhone.FLIP_CAMERA.getTranslatedKeyMessage().getString();
        String hint = "[Left click] Take photo   [" + flip + "] Flip   "
                + (Phone.selfie() ? "[Wheel] Distance   " : "") + "[Right click] Back";
        graphics.drawCenteredString(mc.font, hint, w / 2, h - 15, 0xFFFFFFFF);
    }
}
