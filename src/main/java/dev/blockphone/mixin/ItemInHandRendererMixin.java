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
        if (drawn < POCKET) {
            // Lower whatever you were holding.
            pose.pushPose();
            pose.translate(0, -1.1f * drawn / POCKET, 0);
            blockphone$lowered = true;
            return;
        }
        info.cancel();
        if (hand != InteractionHand.MAIN_HAND) return;

        float rise = (drawn - POCKET) / (1 - POCKET);
        float ease = 1 - (1 - rise) * (1 - rise);
        pose.pushPose();
        // It comes up from the side, where a pocket would be.
        pose.translate((1 - ease) * 0.45f, -0.04f - (1 - ease) * 1.0f, -0.72f);
        pose.translate(0, 0, 0.02f);
        pose.mulPose(Axis.XP.rotationDegrees(-12));
        PhoneModel.submit(pose, collector, light);
        if (!player.isInvisible() && player instanceof LocalPlayer self) {
            PhoneModel.hands(pose, collector, light, self.getSkin().body().texturePath(), Mth.sin(Phone.tap() * Mth.PI));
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
