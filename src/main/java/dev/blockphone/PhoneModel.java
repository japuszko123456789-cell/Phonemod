package dev.blockphone;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.blockphone.app.PhoneApp;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/** Draws the 3D phone in first person, with the current app on its screen. */
public final class PhoneModel {
    static final Identifier WHITE = Identifier.fromNamespaceAndPath("blockphone", "textures/white.png");
    private static final int FULL_BRIGHT = 0xF000F0;

    private PhoneModel() {}

    public static void submit(PoseStack pose, SubmitNodeCollector collector, int light, float equip, HumanoidArm arm) {
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        boolean portrait = Phone.portrait();
        float aspect = Phone.aspect();
        // Screen size in blocks.
        float w = portrait ? 0.41f * aspect : 0.46f;
        float h = portrait ? 0.41f : w / aspect;

        pose.pushPose();
        pose.translate(side * 0.43f, (portrait ? -0.22f : -0.27f) - equip * 0.6f, -0.72f);
        pose.mulPose(Axis.YP.rotationDegrees(side * -14));
        pose.mulPose(Axis.XP.rotationDegrees(-6));

        float x = w / 2 + 0.018f;
        float y = h / 2 + 0.018f;
        collector.submitCustomGeometry(pose, RenderTypes.text(WHITE), (p, out) ->
                box(p, out, light, 0xFF2C2C33, -x, -y, -0.028f, x, y, 0));

        PhoneApp.View view = Phone.app().view();
        Identifier texture = view != null ? view.texture() : WHITE;
        int color = view != null ? 0xFFFFFFFF : 0xFF224466;
        float u0 = view != null ? view.u0() : 0, v0 = view != null ? view.v0() : 0;
        float u1 = view != null ? view.u1() : 1, v1 = view != null ? view.v1() : 1;
        collector.submitCustomGeometry(pose, RenderTypes.text(texture), (p, out) -> {
            vertex(p, out, FULL_BRIGHT, color, -w / 2, h / 2, 0.002f, u0, v0);
            vertex(p, out, FULL_BRIGHT, color, -w / 2, -h / 2, 0.002f, u0, v1);
            vertex(p, out, FULL_BRIGHT, color, w / 2, -h / 2, 0.002f, u1, v1);
            vertex(p, out, FULL_BRIGHT, color, w / 2, h / 2, 0.002f, u1, v0);
        });
        pose.popPose();
    }

    /** A solid box, each side a slightly different shade. Drawn from both sides of every face. */
    static void box(PoseStack.Pose p, VertexConsumer out, int light, int color,
                    float x0, float y0, float z0, float x1, float y1, float z1) {
        int dark = shade(color, 0.7f);
        int bright = shade(color, 1.3f);
        quad(p, out, light, color, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
        quad(p, out, light, color, x0, y1, z0, x0, y0, z0, x1, y0, z0, x1, y1, z0);
        quad(p, out, light, bright, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(p, out, light, dark, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
        quad(p, out, light, dark, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
        quad(p, out, light, dark, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
    }

    private static int shade(int color, float by) {
        int r = Math.min(255, (int) ((color >> 16 & 255) * by));
        int g = Math.min(255, (int) ((color >> 8 & 255) * by));
        int b = Math.min(255, (int) ((color & 255) * by));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer out, int light, int color,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        vertex(pose, out, light, color, ax, ay, az, 0, 0);
        vertex(pose, out, light, color, bx, by, bz, 0, 1);
        vertex(pose, out, light, color, cx, cy, cz, 1, 1);
        vertex(pose, out, light, color, dx, dy, dz, 1, 0);
        vertex(pose, out, light, color, dx, dy, dz, 1, 0);
        vertex(pose, out, light, color, cx, cy, cz, 1, 1);
        vertex(pose, out, light, color, bx, by, bz, 0, 1);
        vertex(pose, out, light, color, ax, ay, az, 0, 0);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, int light, int color,
                               float x, float y, float z, float u, float v) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setLight(light);
    }
}
