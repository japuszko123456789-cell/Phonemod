package dev.blockphone.mixin;

import dev.blockphone.Phone;
import dev.blockphone.Shutter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** No head bobbing while the phone is out, so the screen holds still. */
    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void blockphone$steady(CallbackInfo info) {
        if (Phone.out()) info.cancel();
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void blockphone$photo(CallbackInfo info) {
        Shutter.worldDrawn(Minecraft.getInstance());
    }
}
