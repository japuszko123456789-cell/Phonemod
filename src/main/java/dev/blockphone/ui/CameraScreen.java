package dev.blockphone.ui;

import dev.blockphone.Phone;
import dev.blockphone.Shutter;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Fullscreen camera. The game view itself is the live viewfinder. */
public class CameraScreen extends Screen {
    private CameraType before;
    private boolean selfie;

    public CameraScreen() {
        super(Component.literal("Camera"));
    }

    @Override
    protected void init() {
        if (before == null) before = minecraft.options.getCameraType();
        int y = height - 28;
        add("Flip camera", width / 2 - 144, y, 80, this::flip);
        add("Take photo", width / 2 - 60, y, 80, () -> Shutter.shoot(minecraft, selfie, 0));
        add("3s timer", width / 2 + 24, y, 60, () -> Shutter.shoot(minecraft, selfie, 60));
        add("Close", width / 2 + 88, y, 56, this::onClose);
        look();
    }

    private void add(String label, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> {
            action.run();
            setFocused(null);
        }).bounds(x, y, w, 20).build());
    }

    public void flip() {
        selfie = !selfie;
        look();
    }

    private void look() {
        Shutter.previewingSelfie = selfie;
        minecraft.options.setCameraType(selfie ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
    }

    @Override
    public void removed() {
        Shutter.cancel();
        Shutter.previewingSelfie = false;
        minecraft.options.setCameraType(before);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (Phone.portrait()) {
            int view = Math.min(width, height * 9 / 16);
            graphics.fill(0, 0, (width - view) / 2, height, 0xFF000000);
            graphics.fill((width + view) / 2, 0, width, height, 0xFF000000);
        }
        graphics.drawCenteredString(font, selfie ? "Selfie: drag to look around, scroll to zoom"
                : "Drag to look around. Space takes a photo.", width / 2, 8, 0xFFFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (minecraft.player != null) minecraft.player.turn(dragX * 5, dragY * 5);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        Shutter.distance = (float) Math.max(0.8, Math.min(4, Shutter.distance - scrollY * 0.25));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_SPACE) {
            Shutter.shoot(minecraft, selfie, 0);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
