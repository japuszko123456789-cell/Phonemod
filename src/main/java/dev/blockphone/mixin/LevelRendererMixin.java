package dev.blockphone.mixin;

import dev.blockphone.Flashlight;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "getLightColor(Lnet/minecraft/client/renderer/LevelRenderer$BrightnessGetter;Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
            at = @At("RETURN"), cancellable = true)
    private static void blockphone$torch(LevelRenderer.BrightnessGetter getter, BlockAndTintGetter level, BlockState state,
                                         BlockPos pos, CallbackInfoReturnable<Integer> info) {
        int extra = Flashlight.at(pos);
        if (extra == 0) return;
        int light = info.getReturnValueI();
        // Block light sits in the low 16 bits, times 16.
        if (extra * 16 > (light & 0xFFFF)) info.setReturnValue(light & 0xFFFF0000 | extra * 16);
    }
}
