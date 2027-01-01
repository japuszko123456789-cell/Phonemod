package dev.blockphone;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
            text(pose, collector, Phone.time(), -0.085f, 0.22f, 0.0013f);
            int[] colors = {0xFF3C7DD9, 0xFF444452, 0xFFE08A3C, 0xFFE6C534, 0xFF7A8290};
            collector.submitCustomGeometry(pose, RenderTypes.text(WHITE), (p, out) -> {
                for (int i = 0; i < colors.length; i++) {
                    float left = -0.108f + i % 3 * 0.080f;
                    float top = 0.13f - i / 3 * 0.085f;
                    flat(p, out, colors[i], left, top - 0.056f, left + 0.056f, top, 0.004f);
                }
            });
        }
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
