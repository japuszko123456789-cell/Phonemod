package dev.blockphone;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** The phone between a player's hands, seen in third person. */
public class HeldPhoneLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public HeldPhoneLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        Others.Look look = Others.look(state.id);
        if (look == null || !look.holding() || state.isInvisible) return;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        collector.submitCustomGeometry(pose, RenderTypes.text(PhoneModel.WHITE), (p, out) -> {
            // Body space: up is negative y, forwards is negative z. The screen faces the holder.
            PhoneModel.box(p, out, light, 0xFF2C2C33, -0.125f, 0.22f, -0.60f, 0.125f, 0.66f, -0.555f);
            PhoneModel.box(p, out, 0xF000F0, look.locked() ? 0xFF33508C : 0xFF3F76E4,
                    -0.11f, 0.24f, -0.556f, 0.11f, 0.64f, -0.552f);
            PhoneModel.box(p, out, light, 0xFF101014, 0.04f, 0.25f, -0.606f, 0.10f, 0.31f, -0.60f);
        });
        pose.popPose();
    }
}
