package dev.blockphone;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/** The phone between your hands, seen in third person. */
public class HeldPhoneLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public HeldPhoneLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        Self.Look look = Self.look(state.id);
        if (look == null || !look.holding() || state.isInvisible) return;
        pose.pushPose();
        if (look.oneHand()) {
            // Fixed to the end of the arm, then turned back upright.
            var arm = look.leftHand() ? getParentModel().leftArm : getParentModel().rightArm;
            arm.translateAndRotate(pose);
            pose.translate((look.leftHand() ? 1 : -1) / 16f, 10 / 16f, 0);
            pose.mulPose(Axis.XP.rotation(-arm.xRot));
            pose.mulPose(Axis.YP.rotation(-arm.yRot));
            pose.translate(0, -0.12f, -0.03f);
        } else {
            getParentModel().body.translateAndRotate(pose);
            pose.translate(0, 0.25f, -0.535f);
        }

        // Body space: up is negative y, forwards is negative z. The screen faces the holder.
        boolean wide = Phone.sideways();
        float halfW = wide ? 0.21f : 0.12f, halfH = wide ? 0.12f : 0.21f;
        // Measured from the middle of the phone.
        float mid = 0, front = 0.022f, back = -0.022f;
        float left = -halfW, right = halfW, top = mid - halfH, bottom = mid + halfH;
        // The camera block is in the top corner, as on a real phone.
        float lensX = left + 0.02f, lensY = top + 0.02f;
        float flashX = lensX + 0.027f, flashY = lensY + 0.125f;

        collector.submitCustomGeometry(pose, RenderTypes.text(PhoneModel.WHITE), (p, out) -> {
            box(p, out, light, 0xFF3A3D4A, left, top, back, right, bottom, front);
            // A lighter rim round the back
            box(p, out, light, 0xFF9A9AA4, left, top, back - 0.002f, right, top + 0.008f, back);
            box(p, out, light, 0xFF9A9AA4, left, bottom - 0.008f, back - 0.002f, right, bottom, back);
            // Screen
            box(p, out, 0xF000F0, look.locked() ? 0xFF33508C : 0xFF3F76E4,
                    left + 0.012f, top + 0.016f, front - 0.004f, right - 0.012f, bottom - 0.016f, front + 0.001f);
            // Camera block with three lenses and the torch at its bottom
            box(p, out, light, 0xFF1A1B22, lensX, lensY, back - 0.018f, lensX + 0.075f, lensY + 0.145f, back);
            for (int i = 0; i < 3; i++) {
                float y = lensY + 0.008f + i * 0.036f;
                box(p, out, light, 0xFFB9BEC9, lensX + 0.012f, y, back - 0.024f, lensX + 0.042f, y + 0.030f, back - 0.018f);
                box(p, out, light, 0xFF10111A, lensX + 0.018f, y + 0.006f, back - 0.027f, lensX + 0.036f, y + 0.024f, back - 0.024f);
                box(p, out, 0xF000F0, 0xFF4A7BFF, lensX + 0.021f, y + 0.009f, back - 0.028f, lensX + 0.027f, y + 0.015f, back - 0.027f);
            }
            box(p, out, Flashlight.on() ? 0xF000F0 : light, Flashlight.on() ? 0xFFFFF6C8 : 0xFFD8C878,
                    flashX - 0.012f, flashY - 0.008f, back - 0.022f, flashX + 0.012f, flashY + 0.010f, back - 0.018f);
            // Volume and power buttons
            if (wide) {
                box(p, out, light, 0xFFB9BEC9, left + 0.07f, top - 0.012f, back + 0.012f, left + 0.17f, top, front - 0.012f);
                box(p, out, light, 0xFFB9BEC9, left + 0.20f, top - 0.012f, back + 0.012f, left + 0.24f, top, front - 0.012f);
            } else {
                box(p, out, light, 0xFFB9BEC9, -right - 0.012f, top + 0.07f, back + 0.012f, -right, top + 0.17f, front - 0.012f);
                box(p, out, light, 0xFFB9BEC9, -right - 0.012f, top + 0.20f, back + 0.012f, -right, top + 0.24f, front - 0.012f);
            }
        });

        // A faint blue glow from the screen towards your face
        collector.submitCustomGeometry(pose, RenderTypes.lightning(), (p, out) ->
                PhoneModel.halo(p, out, left, top, right, bottom, front, 0.035f, 30));

        if (Flashlight.on()) {
            float yaw = yRot * Mth.DEG_TO_RAD, pitch = xRot * Mth.DEG_TO_RAD;
            collector.submitCustomGeometry(pose, RenderTypes.lightning(), (p, out) ->
                    beam(p, out, flashX, flashY, back - 0.024f, yaw, pitch));
        }
        pose.popPose();
    }

    private static void box(PoseStack.Pose p, VertexConsumer out, int light, int color,
                            float x0, float y0, float z0, float x1, float y1, float z1) {
        PhoneModel.box(p, out, light, color, x0, y0, z0, x1, y1, z1);
    }

    /** Two nested see-through cones that fade out, aimed where the head looks. */
    private static void beam(PoseStack.Pose p, VertexConsumer out, float x, float y, float z, float yaw, float pitch) {
        float dx = -Mth.sin(yaw) * Mth.cos(pitch), dy = Mth.sin(pitch), dz = -Mth.cos(yaw) * Mth.cos(pitch);
        // Two directions across the beam.
        float ax = Mth.cos(yaw), az = -Mth.sin(yaw);
        float bx = -Mth.sin(yaw) * Mth.sin(pitch), by = -Mth.cos(pitch), bz = -Mth.cos(yaw) * Mth.sin(pitch);
        int sides = 20;
        for (int layer = 0; layer < 2; layer++) {
            float length = layer == 0 ? 6 : 4.5f;
            float wide = layer == 0 ? 1.5f : 0.6f;
            int alpha = layer == 0 ? 34 : 60;
            for (int i = 0; i < sides; i++) {
                float a = i * Mth.TWO_PI / sides, b = (i + 1) * Mth.TWO_PI / sides;
                float[] near0 = ring(x, y, z, ax, 0, az, bx, by, bz, a, 0.012f);
                float[] near1 = ring(x, y, z, ax, 0, az, bx, by, bz, b, 0.012f);
                float fx = x + dx * length, fy = y + dy * length, fz = z + dz * length;
                float[] far0 = ring(fx, fy, fz, ax, 0, az, bx, by, bz, a, wide);
                float[] far1 = ring(fx, fy, fz, ax, 0, az, bx, by, bz, b, wide);
                PhoneModel.glowQuad(p, out, near0, alpha, near1, alpha, far1, 0, far0, 0, 0xFFF3CF);
            }
        }
    }

    private static float[] ring(float x, float y, float z, float ax, float ay, float az,
                                float bx, float by, float bz, float angle, float r) {
        float c = Mth.cos(angle) * r, s = Mth.sin(angle) * r;
        return new float[]{x + ax * c + bx * s, y + ay * c + by * s, z + az * c + bz * s};
    }
}
