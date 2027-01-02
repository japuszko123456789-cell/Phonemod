package dev.blockphone.mixin;

import dev.blockphone.Phone;
import dev.blockphone.ui.CameraHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The camera replaces the hotbar, crosshair and everything else with its viewfinder. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void blockphone$camera(GuiGraphics graphics, DeltaTracker delta, CallbackInfo info) {
        if (Phone.stage() == Phone.Stage.CAMERA) {
            CameraHud.viewfinder(graphics);
            info.cancel();
        }
    }
}
