package dev.blockphone;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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

    private static void box(PoseStack.Pose p, VertexConsumer out, int light, int color,
                            float x0, float y0, float z0, float x1, float y1, float z1) {
        PhoneModel.box(p, out, light, color, x0, y0, z0, x1, y1, z1);
    }

    /** One part on either side of the head. */
    private static void mirrored(PoseStack.Pose p, VertexConsumer out, int light, int side, int color,
                                 float from, float y0, float z, float to, float y1) {
        box(p, out, light, color, Math.min(side * from, side * to), y0, -z, Math.max(side * from, side * to), y1, z);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        Self.Look look = Self.look(state.id);
        if (look == null || !look.headphones() || state.isInvisible) return;
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        collector.submitCustomGeometry(pose, RenderTypes.text(PhoneModel.WHITE), (p, out) -> {
            // Head space: 1 is one block, and up is negative y. The head is 0.5 wide and tall.
            // The band arches over the head in steps, with a soft pad underneath.
            box(p, out, light, 0xFF2A2A33, -0.20f, -0.615f, -0.06f, 0.20f, -0.565f, 0.06f);
            box(p, out, light, 0xFF55555F, -0.14f, -0.565f, -0.05f, 0.14f, -0.53f, 0.05f);
            for (int side = -1; side <= 1; side += 2) {
                mirrored(p, out, light, side, 0xFF2A2A33, 0.20f, -0.59f, 0.055f, 0.27f, -0.535f);
                mirrored(p, out, light, side, 0xFF2A2A33, 0.27f, -0.555f, 0.05f, 0.32f, -0.44f);
                // Metal slider
                mirrored(p, out, light, side, 0xFFB9BEC9, 0.285f, -0.44f, 0.025f, 0.315f, -0.35f);
                // Cushion, cup, outer plate and a lit square
                mirrored(p, out, light, side, 0xFF17171C, 0.255f, -0.37f, 0.12f, 0.30f, -0.11f);
                mirrored(p, out, light, side, 0xFF3A3A46, 0.30f, -0.355f, 0.105f, 0.365f, -0.125f);
                mirrored(p, out, light, side, 0xFFC9CED6, 0.365f, -0.31f, 0.065f, 0.385f, -0.17f);
                mirrored(p, out, 0xF000F0, side, 0xFF52E3FF, 0.385f, -0.265f, 0.025f, 0.392f, -0.215f);
            }
        });
        pose.popPose();
    }
}
