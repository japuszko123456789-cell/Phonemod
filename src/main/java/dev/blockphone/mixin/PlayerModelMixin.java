package dev.blockphone.mixin;

import dev.blockphone.Others;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Raises both arms in front of the body while a player holds a phone. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void blockphone$hold(AvatarRenderState state, CallbackInfo info) {
        Others.Look look = Others.look(state.id);
        if (look == null || !look.holding()) return;
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        model.rightArm.xRot = -1.0f;
        model.rightArm.yRot = -0.45f;
        model.rightArm.zRot = 0;
        model.leftArm.xRot = -1.0f;
        model.leftArm.yRot = 0.45f;
        model.leftArm.zRot = 0;
    }
}
