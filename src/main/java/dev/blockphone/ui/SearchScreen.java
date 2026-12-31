package dev.blockphone.ui;

import dev.blockphone.Phone;
import dev.blockphone.app.BrowserApp;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** A single search box, so you can look something up without going fullscreen. */
public class SearchScreen extends Screen {
    private EditBox box;

    public SearchScreen() {
        super(Component.literal("Search"));
    }

    @Override
    protected void init() {
        box = addRenderableWidget(new EditBox(font, width / 2 - 110, height - 62, 220, 20, getTitle()));
        box.setMaxLength(2048);
        box.setHint(Component.literal("Search, then press Enter"));
        setInitialFocus(box);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
            if (!box.getValue().isBlank() && Phone.ensureBrowser(minecraft)) {
                Phone.browser().loadURL(BrowserApp.toUrl(box.getValue()));
            }
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
