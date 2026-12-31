package dev.blockphone.ui;

import de.keksuccino.rinku.RinkuBrowser;
import dev.blockphone.Phone;
import dev.blockphone.app.BrowserApp;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/** The phone held up to your face: the page fills the window, with a small toolbar. */
public class BrowserScreen extends Screen {
    private EditBox address;

    public BrowserScreen() {
        super(Component.literal("Phone"));
    }

    private RinkuBrowser browser() {
        return Phone.browser();
    }

    @Override
    protected void init() {
        int x = 2;
        x = button("<", x, 20, () -> browser().goBack());
        x = button(">", x, 20, () -> browser().goForward());
        x = button("R", x, 20, () -> browser().reload());
        x = button("Home", x, 36, () -> browser().loadURL(Phone.HOME));
        x = button("YouTube", x, 52, () -> browser().loadURL("https://www.youtube.com"));
        address = addRenderableWidget(new EditBox(font, x, 2, Math.max(40, width - x - 26), 20, Component.literal("Search")));
        address.setMaxLength(4096);
        address.setHint(Component.literal("Search or type a web address"));
        address.setValue(browser().getURL());
        button("X", width - 22, 20, this::onClose);
        Phone.fitToWindow(minecraft);
        browser().setFocus(true);
    }

    private int button(String label, int x, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> {
            action.run();
            setFocused(null);
        }).bounds(x, 2, w, 20).build());
        return x + w + 2;
    }

    public void go(String input) {
        if (input.isBlank()) return;
        String url = BrowserApp.toUrl(input);
        browser().loadURL(url);
        address.setValue(url);
        setFocused(null);
        browser().setFocus(true);
    }

    @Override
    public void tick() {
        if (browser() == null) {
            onClose();
            return;
        }
        Phone.fitToWindow(minecraft);
        if (!address.isFocused()) {
            String url = browser().getURL();
            if (url != null && !url.equals(address.getValue())) address.setValue(url);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xFF111111);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (browser() != null && browser().isTextureReady()) {
            Identifier texture = browser().getTextureIdentifier();
            int h = height - Phone.BAR;
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, left(), Phone.BAR, 0, 0, pageWidth(), h, pageWidth(), h);
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // The page covers everything, so no blur behind it.
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Width of the page in GUI pixels: narrow when the phone is upright. */
    private int pageWidth() {
        return Phone.portrait() ? (height - Phone.BAR) * 9 / 16 : width;
    }

    private int left() {
        return (width - pageWidth()) / 2;
    }

    private int px(double x) {
        return (int) ((x - left()) * minecraft.getWindow().getGuiScale());
    }

    private int py(double y) {
        return (int) ((y - Phone.BAR) * minecraft.getWindow().getGuiScale());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.y() < Phone.BAR) return super.mouseClicked(event, doubleClick);
        setFocused(null);
        browser().setFocus(true);
        browser().sendMousePress(px(event.x()), py(event.y()), event.button());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        super.mouseReleased(event);
        if (event.y() >= Phone.BAR) browser().sendMouseRelease(px(event.x()), py(event.y()), event.button());
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (y >= Phone.BAR) browser().sendMouseMove(px(x), py(y));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (event.y() < Phone.BAR) return super.mouseDragged(event, dragX, dragY);
        browser().sendMouseMove(px(event.x()), py(event.y()));
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (y < Phone.BAR) return false;
        browser().sendMouseWheel(px(x), py(y), scrollY, 0);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (address.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
                go(address.getValue());
            } else {
                super.keyPressed(event);
            }
            return true;
        }
        browser().sendKeyPress(event.key(), event.scancode(), event.modifiers());
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (!address.isFocused()) browser().sendKeyRelease(event.key(), event.scancode(), event.modifiers());
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (address.isFocused()) return super.charTyped(event);
        for (char c : Character.toChars(event.codepoint())) browser().sendKeyTyped(c, 0);
        return true;
    }
}
