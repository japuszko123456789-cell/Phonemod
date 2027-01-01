package dev.blockphone.ui;

import dev.blockphone.BlockPhone;
import dev.blockphone.Phone;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** The camera's frame and key hints. You can walk and look around while it is up. */
public final class CameraHud {
    private CameraHud() {}

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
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
