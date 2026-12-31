package dev.blockphone;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** Headphones on your own head, visible in selfies and third person. */
public class HeadphonesLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public HeadphonesLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        Minecraft mc = Minecraft.getInstance();
        if (!Phone.headphones() || mc.player == null || state.id != mc.player.getId() || state.isInvisible) return;
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        collector.submitCustomGeometry(pose, RenderTypes.text(PhoneModel.WHITE), (p, out) -> {
            // Head space: 1 is one block, and up is negative y.
            PhoneModel.box(p, out, light, 0xFF25252B, -0.31f, -0.60f, -0.05f, 0.31f, -0.55f, 0.05f);
            for (int side = -1; side <= 1; side += 2) {
                float a = side * 0.27f, b = side * 0.31f, c = side * 0.37f;
                PhoneModel.box(p, out, light, 0xFF25252B, Math.min(a, b), -0.57f, -0.04f, Math.max(a, b), -0.28f, 0.04f);
                PhoneModel.box(p, out, light, 0xFFC0392B, Math.min(a, c), -0.34f, -0.11f, Math.max(a, c), -0.14f, 0.11f);
            }
        });
        pose.popPose();
    }
}
