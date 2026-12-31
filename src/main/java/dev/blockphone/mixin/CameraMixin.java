package dev.blockphone.mixin;

import dev.blockphone.Shutter;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
    /** Brings the camera closer for selfies. */
    @Inject(method = "getMaxZoom", at = @At("RETURN"), cancellable = true)
    private void blockphone$selfie(CallbackInfoReturnable<Float> info) {
        if (Shutter.selfieView()) info.setReturnValue(Math.min(info.getReturnValueF(), Shutter.distance));
    }
}
