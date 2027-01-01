package dev.blockphone;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.blockphone.ui.PhoneScreen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The 3D phone you hold in both hands. */
public final class PhoneModel {
    static final Identifier WHITE = Identifier.fromNamespaceAndPath("blockphone", "textures/white.png");
    private static final int FULL_BRIGHT = 0xF000F0;
    public static final float WIDTH = 0.27f;
    public static final float HEIGHT = 0.48f;

    private PhoneModel() {}

    /** Draws the phone centred on the current position, facing you. */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, int light) {
        float x = WIDTH / 2 + 0.014f;
        float y = HEIGHT / 2 + 0.022f;
        collector.submitCustomGeometry(pose, RenderTypes.text(WHITE), (p, out) ->
                box(p, out, light, 0xFF2C2C33, -x, -y, -0.025f, x, y, 0));

        boolean locked = Phone.stage() == Phone.Stage.LOCKED;
        var page = Browser.get();
        if (!locked && Browser.showing() && page != null && page.isTextureReady()) {
            picture(pose, collector, page.getTextureIdentifier(), Browser.width(), Browser.height());
            return;
        }
        Photos.Picture wall = Wallpapers.get(locked ? Settings.lockWallpaper() : Settings.homeWallpaper());
        picture(pose, collector, wall.texture(), wall.width(), wall.height());
        if (locked) {
            text(pose, collector, Phone.time(), 0, 0.17f, 0.0030f);
            text(pose, collector, "Day " + Phone.day(), 0, 0.125f, 0.0013f);
            text(pose, collector, "Click to unlock", 0, -0.19f, 0.0012f);
        } else {
            text(pose, collector, Phone.time(), -0.085f, 0.22f, 0.0012f);
            int i = 0;
            for (PhoneScreen.App item : PhoneScreen.apps()) {
                float left = -0.118f + i % 4 * 0.062f;
                float top = 0.15f - i / 4 * 0.085f;
                i++;
                collector.submitCustomGeometry(pose, RenderTypes.text(item.texture()), (p, out) ->
                        flat(p, out, 0xFFFFFFFF, left, top - 0.050f, left + 0.050f, top, 0.004f));
            }
        }
        // Punch-hole camera
        collector.submitCustomGeometry(pose, RenderTypes.text(WHITE), (p, out) ->
                flat(p, out, 0xFF000000, -0.008f, 0.218f, 0.008f, 0.234f, 0.005f));
    }

    /** Arms come up from below, palms behind the phone, thumbs resting on the front. */
    public static void hands(PoseStack pose, SubmitNodeCollector collector, int light, Identifier skin, float tap) {
        for (int side = -1; side <= 1; side += 2) {
            boolean right = side > 0;
            pose.pushPose();
            pose.translate(side * (WIDTH / 2 + 0.012f), -0.13f, -0.05f);
            pose.mulPose(Axis.ZP.rotationDegrees(side * 28));
            pose.mulPose(Axis.XP.rotationDegrees(-22));
            int u = right ? 44 : 36;
            int v = right ? 20 : 52;
            collector.submitCustomGeometry(pose, RenderTypes.text(skin), (p, out) -> {
                limb(p, out, light, u, v, -0.055f, -0.75f, -0.05f, 0.055f, 0.06f, 0.035f);
                // The sleeve layer of the skin, very slightly bigger.
                limb(p, out, light, right ? 44 : 52, right ? 36 : 52, -0.060f, -0.752f, -0.055f, 0.060f, 0.065f, 0.040f);
            });
            pose.popPose();

            // Thumb, on top of the screen's lower edge.
            boolean tapping = right && tap > 0;
            pose.pushPose();
            pose.translate(side * (WIDTH / 2 + 0.020f) - (tapping ? side * tap * 0.08f : 0), -0.14f + (tapping ? tap * 0.07f : 0), 0.012f);
            pose.mulPose(Axis.ZP.rotationDegrees(side * 55));
            collector.submitCustomGeometry(pose, RenderTypes.text(skin), (p, out) ->
                    limb(p, out, light, u, v, -0.022f, -0.035f, -0.01f, 0.022f, 0.095f, 0.022f));
            pose.popPose();

            // Fingertips curling round the edge.
            pose.pushPose();
            pose.translate(side * (WIDTH / 2 + 0.028f), -0.08f, -0.012f);
            collector.submitCustomGeometry(pose, RenderTypes.text(skin), (p, out) -> {
                for (int finger = 0; finger < 3; finger++) {
                    float y = finger * 0.040f;
                    limb(p, out, light, u, v, -0.016f, y, -0.03f, 0.016f, y + 0.034f, 0.024f);
                }
            });
            pose.popPose();
        }
    }

    /** A box wearing the arm part of the player's skin, hand end at the top. */
    private static void limb(PoseStack.Pose p, VertexConsumer out, int light, int u, int v,
                             float x0, float y0, float z0, float x1, float y1, float z1) {
        float u0 = u / 64f, u1 = (u + 4) / 64f, top = (v + 12) / 64f, bottom = v / 64f;
        float cap = y1 - y0 < 0.2f ? (v + 9) / 64f : bottom;
        skinned(p, out, light, 0xFFFFFFFF, u0, u1, top, cap, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
        skinned(p, out, light, 0xFFB0B0B0, u0, u1, top, cap, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
        skinned(p, out, light, 0xFFC8C8C8, u0, u1, top, cap, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
        skinned(p, out, light, 0xFFC8C8C8, u0, u1, top, cap, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
        skinned(p, out, light, 0xFFE8E8E8, u0, u1, top, (v + 10) / 64f, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
    }

    private static void skinned(PoseStack.Pose p, VertexConsumer out, int light, int color,
                                float u0, float u1, float vTop, float vBottom,
                                float ax, float ay, float az, float bx, float by, float bz,
                                float cx, float cy, float cz, float dx, float dy, float dz) {
        vertex(p, out, light, color, ax, ay, az, u0, vTop);
        vertex(p, out, light, color, bx, by, bz, u0, vBottom);
        vertex(p, out, light, color, cx, cy, cz, u1, vBottom);
        vertex(p, out, light, color, dx, dy, dz, u1, vTop);
        vertex(p, out, light, color, dx, dy, dz, u1, vTop);
        vertex(p, out, light, color, cx, cy, cz, u1, vBottom);
        vertex(p, out, light, color, bx, by, bz, u0, vBottom);
        vertex(p, out, light, color, ax, ay, az, u0, vTop);
    }

    /** Fills the screen with a texture, cropping the edges that do not fit. */
    private static void picture(PoseStack pose, SubmitNodeCollector collector, Identifier texture, int w, int h) {
        float have = w / (float) Math.max(1, h);
        float want = WIDTH / HEIGHT;
        float u = Math.min(1, want / have) / 2;
        float v = Math.min(1, have / want) / 2;
        collector.submitCustomGeometry(pose, RenderTypes.text(texture), (p, out) -> {
            vertex(p, out, FULL_BRIGHT, 0xFFFFFFFF, -WIDTH / 2, HEIGHT / 2, 0.002f, 0.5f - u, 0.5f - v);
            vertex(p, out, FULL_BRIGHT, 0xFFFFFFFF, -WIDTH / 2, -HEIGHT / 2, 0.002f, 0.5f - u, 0.5f + v);
            vertex(p, out, FULL_BRIGHT, 0xFFFFFFFF, WIDTH / 2, -HEIGHT / 2, 0.002f, 0.5f + u, 0.5f + v);
            vertex(p, out, FULL_BRIGHT, 0xFFFFFFFF, WIDTH / 2, HEIGHT / 2, 0.002f, 0.5f + u, 0.5f - v);
        });
    }

    private static void text(PoseStack pose, SubmitNodeCollector collector, String text, float x, float y, float size) {
        Font font = Minecraft.getInstance().font;
        pose.pushPose();
        pose.translate(x, y, 0.006f);
        pose.scale(size, -size, size);
        collector.submitText(pose, -font.width(text) / 2f, 0, Component.literal(text).getVisualOrderText(), true,
                Font.DisplayMode.NORMAL, FULL_BRIGHT, 0xFFFFFFFF, 0, 0);
        pose.popPose();
    }

    private static void flat(PoseStack.Pose p, VertexConsumer out, int color, float x0, float y0, float x1, float y1, float z) {
        quad(p, out, FULL_BRIGHT, color, x0, y1, z, x0, y0, z, x1, y0, z, x1, y1, z);
    }

    /** A solid box, each side a slightly different shade. */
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
