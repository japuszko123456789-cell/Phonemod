package dev.blockphone;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import de.keksuccino.rinku.RinkuBrowser;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/** Draws the 3D phone in first person, with the live page on its screen. */
public final class PhoneModel {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath("blockphone", "textures/white.png");
    private static final int FULL_BRIGHT = 0xF000F0;

    private PhoneModel() {}

    public static void submit(PoseStack pose, SubmitNodeCollector collector, int light, float equip, HumanoidArm arm) {
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        // Screen size in blocks. The phone is held sideways so videos fit.
        float w = 0.46f;
        float h = w / Math.max(1.0f, Phone.aspect());
        float rim = 0.018f;

        pose.pushPose();
        pose.translate(side * 0.43f, -0.27f - equip * 0.6f, -0.72f);
        pose.mulPose(Axis.YP.rotationDegrees(side * -14));
        pose.mulPose(Axis.XP.rotationDegrees(-6));

        float x = w / 2 + rim;
        float y = h / 2 + rim;
        float d = 0.028f;
        collector.submitCustomGeometry(pose, RenderTypes.text(WHITE), (p, out) -> {
            // front, back, then the four edges
            quad(p, out, light, 0xFF17171B, -x, y, 0, -x, -y, 0, x, -y, 0, x, y, 0);
            quad(p, out, light, 0xFF3A3A44, -x, y, -d, -x, -y, -d, x, -y, -d, x, y, -d);
            quad(p, out, light, 0xFF55555F, -x, y, -d, -x, y, 0, x, y, 0, x, y, -d);
            quad(p, out, light, 0xFF2A2A31, -x, -y, 0, -x, -y, -d, x, -y, -d, x, -y, 0);
            quad(p, out, light, 0xFF404049, -x, y, -d, -x, -y, -d, -x, -y, 0, -x, y, 0);
            quad(p, out, light, 0xFF404049, x, y, 0, x, -y, 0, x, -y, -d, x, y, -d);
        });

        RinkuBrowser browser = Phone.browser();
        boolean live = browser != null && browser.isTextureReady();
        Identifier texture = live ? browser.getTextureIdentifier() : WHITE;
        int color = live ? 0xFFFFFFFF : 0xFF224466;
        collector.submitCustomGeometry(pose, RenderTypes.text(texture), (p, out) ->
                quad(p, out, FULL_BRIGHT, color, -w / 2, h / 2, 0.002f, -w / 2, -h / 2, 0.002f,
                        w / 2, -h / 2, 0.002f, w / 2, h / 2, 0.002f));
        pose.popPose();
    }

    /** Corners go top-left, bottom-left, bottom-right, top-right. Drawn from both sides. */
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
