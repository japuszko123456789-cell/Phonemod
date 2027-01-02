package dev.blockphone.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import dev.blockphone.Phone;
import dev.blockphone.PhoneModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    /** First part of the animation: your hand goes down to your pocket. */
    @Unique private static final float POCKET = 0.4f;
    @Unique private boolean blockphone$lowered;

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void blockphone$draw(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
                                 float swing, ItemStack stack, float equip, PoseStack pose,
                                 SubmitNodeCollector collector, int light, CallbackInfo info) {
        blockphone$lowered = false;
        // Nothing of yours is in front of the camera.
        if (Phone.stage() == Phone.Stage.CAMERA) {
            info.cancel();
            return;
        }
        float drawn = Phone.drawn(partialTick);
        if (drawn <= 0 || player.isScoping()) return;
        boolean single = Phone.offhand();
        // In one hand, your other hand and what it holds are left alone.
        if (single && hand != InteractionHand.OFF_HAND) return;
        if (drawn < POCKET) {
            // Lower whatever you were holding.
            pose.pushPose();
            pose.translate(0, -1.1f * drawn / POCKET, 0);
            blockphone$lowered = true;
            return;
        }
        info.cancel();
        if (!single && hand != InteractionHand.MAIN_HAND) return;

        float rise = (drawn - POCKET) / (1 - POCKET);
        float ease = 1 - (1 - rise) * (1 - rise);
        pose.pushPose();
        int side = 0;
        if (player instanceof LocalPlayer self) {
            // Take out the lag the game adds to hands when you look around.
            float xBob = Mth.lerp(partialTick, self.xBobO, self.xBob);
            float yBob = Mth.lerp(partialTick, self.yBobO, self.yBob);
            pose.mulPose(Axis.YP.rotationDegrees(-(self.getViewYRot(partialTick) - yBob) * 0.1f));
            pose.mulPose(Axis.XP.rotationDegrees(-(self.getViewXRot(partialTick) - xBob) * 0.1f));
            if (single) side = self.getMainArm() == HumanoidArm.RIGHT ? -1 : 1;
        }
        // It comes up from the side, where a pocket would be.
        pose.translate(side * 0.40f + (1 - ease) * 0.45f * (side == 0 ? 1 : side),
                (single ? -0.13f : -0.04f) - (1 - ease) * 1.0f, -0.70f);
        pose.mulPose(Axis.YP.rotationDegrees(-side * 14));
        pose.mulPose(Axis.XP.rotationDegrees(single ? -6 : -12));
        PhoneModel.submit(pose, collector, light);
        if (!player.isInvisible() && player instanceof LocalPlayer self) {
            PhoneModel.hands(pose, collector, light, self.getSkin().body().texturePath(),
                    Mth.sin(Phone.tap() * Mth.PI), side);
        }
        pose.popPose();
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void blockphone$restore(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
                                    float swing, ItemStack stack, float equip, PoseStack pose,
                                    SubmitNodeCollector collector, int light, CallbackInfo info) {
        if (blockphone$lowered) {
            blockphone$lowered = false;
            pose.popPose();
        }
    }
}
