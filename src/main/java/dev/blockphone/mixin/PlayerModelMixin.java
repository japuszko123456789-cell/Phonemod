package dev.blockphone.mixin;

import dev.blockphone.Phone;
import dev.blockphone.Self;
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
        Self.Look look = Self.look(state.id);
        if (look == null || !look.holding()) return;
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        if (look.oneHand()) {
            var arm = look.leftHand() ? model.leftArm : model.rightArm;
            arm.xRot = -1.15f;
            arm.yRot = look.leftHand() ? 0.15f : -0.15f;
            arm.zRot = 0;
            return;
        }
        // The hands close in on the sides of the phone, which is wider when turned.
        float in = Phone.sideways() ? 0.28f : 0.38f;
        model.rightArm.xRot = -1.32f;
        model.rightArm.yRot = -in;
        model.rightArm.zRot = 0;
        model.leftArm.xRot = -1.32f;
        model.leftArm.yRot = in;
        model.leftArm.zRot = 0;
    }
}
