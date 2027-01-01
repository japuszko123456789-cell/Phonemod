package dev.blockphone.ui;

import de.keksuccino.rinku.RinkuBrowser;
import dev.blockphone.BlockPhone;
import dev.blockphone.Browser;
import dev.blockphone.Flashlight;
import dev.blockphone.Phone;
import dev.blockphone.Photos;
import dev.blockphone.Settings;
import dev.blockphone.Wallpapers;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Zoomed into the phone: you cannot move, and the mouse works the screen. */
public class PhoneScreen extends Screen {
    public enum App {
        BROWSER("Browser", 0xFF3C7DD9), CAMERA("Camera", 0xFF444452), GALLERY("Gallery", 0xFFE08A3C),
        FLASHLIGHT("Torch", 0xFFE6C534), SETTINGS("Settings", 0xFF7A8290), HOME("Home", 0);

        private final String label;
        private final int color;

        App(String label, int color) {
            this.label = label;
            this.color = color;
        }

        private ItemStack icon() {
            return new ItemStack(switch (this) {
                case BROWSER -> Items.COMPASS;
                case CAMERA -> Items.SPYGLASS;
                case GALLERY -> Items.PAINTING;
                case FLASHLIGHT -> Items.TORCH;
                default -> Items.REDSTONE;
            });
        }
    }

    /** The app stays open if you zoom out and back in. */
    private static App app = App.HOME;
    private static boolean sideways;

    private final long opened = System.currentTimeMillis();
    private EditBox address;
    private boolean picking;
    private int page;
    private Path viewing;
    private boolean confirmDelete;

    // The phone, its screen and the space for the app, in GUI pixels.
    private int px, py, pw, ph;
    private int cx, cy, cw, ch;

    public PhoneScreen() {
        super(Component.literal("Phone"));
    }

    public App app() {
        return app;
    }

    public void open(App next) {
        if (next == App.CAMERA) {
            app = App.HOME;
            Browser.setShowing(false);
            Phone.openCamera(minecraft);
            return;
        }
        app = next;
        picking = false;
        viewing = null;
        page = 0;
        Browser.setShowing(next == App.BROWSER);
        rebuildWidgets();
    }

    private void layout() {
        if (app == App.BROWSER && sideways) {
            pw = Math.min(width - 12, (height - 12) * 16 / 9);
            ph = pw * 9 / 16;
        } else {
            ph = height - 12;
            pw = Math.min(width - 12, Math.max(150, ph * 9 / 16));
        }
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        cx = px + 5;
        cy = py + 18;
        cw = pw - 10;
        ch = ph - 18 - 22;
    }

    @Override
    protected void init() {
        layout();
        address = null;
        if (app != App.HOME) button("Home", px + pw / 2 - 24, py + ph - 21, 48, () -> open(App.HOME));
        switch (app) {
            case BROWSER -> browserWidgets();
            case GALLERY -> galleryWidgets();
            case FLASHLIGHT -> button(Flashlight.on() ? "Turn off" : "Turn on", cx + cw / 2 - 40, cy + ch - 30, 80, () -> {
                Flashlight.toggle();
                rebuildWidgets();
            });
            case SETTINGS -> settingsWidgets();
            default -> {
            }
        }
    }

    private Button button(String label, int x, int y, int w, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), b -> {
            setFocused(null);
            action.run();
        }).bounds(x, y, w, 18).build());
    }

    private void browserWidgets() {
        if (!Browser.ensure(minecraft)) return;
        RinkuBrowser browser = Browser.get();
        address = addRenderableWidget(new EditBox(font, cx + 1, cy, cw - 2, 16, Component.literal("Search")));
        address.setMaxLength(4096);
        address.setHint(Component.literal("Search or web address"));
        address.setValue(browser.getURL());
        address.moveCursorToStart(false);
        int w = cw / 4;
        button("<", cx, cy + 18, w, browser::goBack);
        button("R", cx + w, cy + 18, w, browser::reload);
        button("Turn", cx + 2 * w, cy + 18, w, () -> {
            sideways = !sideways;
            rebuildWidgets();
        });
        button("Save", cx + 3 * w, cy + 18, cw - 3 * w, () -> {
            picking = true;
            Phone.message(minecraft, "Click a picture to save it");
        });
        fitBrowser();
        browser.setFocus(true);
    }

    private int pageTop() {
        return cy + 38;
    }

    private void fitBrowser() {
        double scale = minecraft.getWindow().getGuiScale();
        Browser.resize((int) (cw * scale), (int) ((cy + ch - pageTop()) * scale));
    }

    private boolean onPage(double x, double y) {
        return app == App.BROWSER && Browser.get() != null && x >= cx && x < cx + cw && y >= pageTop() && y < cy + ch;
    }

    private int bx(double x) {
        return (int) ((x - cx) * minecraft.getWindow().getGuiScale());
    }

    private int by(double y) {
        return (int) ((y - pageTop()) * minecraft.getWindow().getGuiScale());
    }

    private void galleryWidgets() {
        if (viewing != null) {
            int w = cw / 2;
            button("Back", cx, cy + ch - 38, w, () -> view(null));
            button(confirmDelete ? "Really?" : "Delete", cx + w, cy + ch - 38, cw - w, () -> {
                if (confirmDelete) {
                    Photos.delete(viewing);
                    view(null);
                } else {
                    confirmDelete = true;
                    rebuildWidgets();
                }
            });
            String name = viewing.getFileName().toString();
            button("Lock wall", cx, cy + ch - 19, w, () -> Settings.setLockWallpaper(name));
            button("Home wall", cx + w, cy + ch - 19, cw - w, () -> Settings.setHomeWallpaper(name));
            return;
        }
        int pages = Math.max(1, (Photos.list().size() + 8) / 9);
        page = Math.floorMod(page, pages);
        if (pages > 1) {
            button("<", cx, cy + ch - 19, 24, () -> {
                page--;
                rebuildWidgets();
            });
            button(">", cx + cw - 24, cy + ch - 19, 24, () -> {
                page++;
                rebuildWidgets();
            });
        }
    }

    private void view(Path file) {
        viewing = file;
        confirmDelete = false;
        rebuildWidgets();
    }

    private void settingsWidgets() {
        button("Lock: " + label(Settings.lockWallpaper()), cx + 4, cy + 22, cw - 8, () -> {
            Settings.setLockWallpaper(after(Settings.lockWallpaper()));
            rebuildWidgets();
        });
        button("Home: " + label(Settings.homeWallpaper()), cx + 4, cy + 44, cw - 8, () -> {
            Settings.setHomeWallpaper(after(Settings.homeWallpaper()));
            rebuildWidgets();
        });
    }

    private static String label(String wallpaper) {
        return Wallpapers.BUILT_IN.contains(wallpaper) ? wallpaper : "My picture";
    }

    private static String after(String wallpaper) {
        return Wallpapers.BUILT_IN.get((Wallpapers.BUILT_IN.indexOf(wallpaper) + 1) % Wallpapers.BUILT_IN.size());
    }

    @Override
    public void tick() {
        if (!Phone.out()) {
            onClose();
            return;
        }
        if (app == App.BROWSER && address != null && !address.isFocused()) {
            String url = Browser.get().getURL();
            if (url != null && !url.equals(address.getValue())) {
                address.setValue(url);
                address.moveCursorToStart(false);
            }
        }
    }

    public void go(String input) {
        if (input.isBlank() || Browser.get() == null) return;
        Browser.get().loadURL(Browser.toUrl(input));
        setFocused(null);
        Browser.get().setFocus(true);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x90000000);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Grow from the size of the phone in your hands.
        float t = Math.min(1, (System.currentTimeMillis() - opened) / 220f);
        float scale = 0.5f + 0.5f * (1 - (1 - t) * (1 - t));
        graphics.pose().pushMatrix();
        graphics.pose().translate(width / 2f, height / 2f);
        graphics.pose().scale(scale, scale);
        graphics.pose().translate(-width / 2f, -height / 2f);

        graphics.fill(px + 3, py, px + pw - 3, py + ph, 0xFF2C2C33);
        graphics.fill(px, py + 3, px + pw, py + ph - 3, 0xFF2C2C33);
        graphics.fill(px + 4, py + 4, px + pw - 4, py + ph - 4, 0xFF101014);
        if (app == App.HOME) cover(graphics, Wallpapers.get(Settings.homeWallpaper()), px + 4, py + 4, pw - 8, ph - 8);
        graphics.drawString(font, Phone.time(), px + 9, py + 7, 0xFFFFFFFF, true);
        if (Phone.headphones()) graphics.drawString(font, "\u266B", px + pw - 16, py + 7, 0xFF7CF08A, true);
        if (Flashlight.on()) graphics.drawString(font, "\u2600", px + pw - 28, py + 7, 0xFFFFE45C, true);

        switch (app) {
            case HOME -> home(graphics, mouseX, mouseY);
            case BROWSER -> browserPage(graphics);
            case GALLERY -> gallery(graphics);
            case FLASHLIGHT -> graphics.renderItem(new ItemStack(Flashlight.on() ? Items.LANTERN : Items.TORCH),
                    cx + cw / 2 - 8, cy + ch / 2 - 30);
            case SETTINGS -> {
                graphics.drawCenteredString(font, "Wallpapers", cx + cw / 2, cy + 8, 0xFFFFFFFF);
                graphics.drawCenteredString(font, "Gallery pictures work too", cx + cw / 2, cy + 72, 0xFFA0A0AA);
                String key = BlockPhone.HEADPHONES.getTranslatedKeyMessage().getString();
                graphics.drawCenteredString(font, "Headphones key: " + key, cx + cw / 2, cy + 90, 0xFFA0A0AA);
            }
            default -> {
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.pose().popMatrix();
    }

    private int iconX(int index) {
        return cx + (cw - 3 * 44) / 2 + index % 3 * 44 + 6;
    }

    private int iconY(int index) {
        return cy + 24 + index / 3 * 52;
    }

    private void home(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawCenteredString(font, "Day " + Phone.day(), px + pw / 2, py + 7, 0xFFFFFFFF);
        for (App item : apps()) {
            int x = iconX(item.ordinal());
            int y = iconY(item.ordinal());
            boolean hover = mouseX >= x && mouseX < x + 32 && mouseY >= y && mouseY < y + 32;
            int grow = hover ? 2 : 0;
            graphics.fill(x - grow, y - grow, x + 32 + grow, y + 32 + grow, item.color);
            graphics.renderItem(item.icon(), x + 8, y + 8);
            graphics.drawCenteredString(font, item.label, x + 16, y + 36, 0xFFFFFFFF);
        }
    }

    private static List<App> apps() {
        List<App> list = new ArrayList<>(List.of(App.values()));
        list.remove(App.HOME);
        return list;
    }

    private void browserPage(GuiGraphics graphics) {
        RinkuBrowser browser = Browser.get();
        if (browser == null) {
            graphics.drawCenteredString(font, "Starting the browser...", cx + cw / 2, cy + ch / 2, 0xFFFFFFFF);
            return;
        }
        fitBrowser();
        if (browser.isTextureReady()) {
            int h = cy + ch - pageTop();
            graphics.blit(RenderPipelines.GUI_TEXTURED, browser.getTextureIdentifier(), cx, pageTop(), 0, 0, cw, h, cw, h);
        }
    }

    /** Fills a rectangle with a picture, cropping what does not fit. */
    private static void cover(GuiGraphics graphics, Photos.Picture picture, int x, int y, int w, int h) {
        int rw = Math.max(1, Math.min(picture.width(), picture.height() * w / h));
        int rh = Math.max(1, Math.min(picture.height(), picture.width() * h / w));
        graphics.blit(RenderPipelines.GUI_TEXTURED, picture.texture(), x, y, (picture.width() - rw) / 2f,
                (picture.height() - rh) / 2f, w, h, rw, rh, picture.width(), picture.height());
    }

    private void gallery(GuiGraphics graphics) {
        if (viewing != null) {
            Photos.Picture picture = Photos.load(viewing);
            if (picture == null) return;
            int maxH = ch - 44;
            float fit = Math.min(cw / (float) picture.width(), maxH / (float) picture.height());
            int w = Math.max(1, (int) (picture.width() * fit));
            int h = Math.max(1, (int) (picture.height() * fit));
            cover(graphics, picture, cx + (cw - w) / 2, cy + (maxH - h) / 2, w, h);
            return;
        }
        List<Path> files = Photos.list();
        if (files.isEmpty()) {
            graphics.drawCenteredString(font, "No pictures yet", cx + cw / 2, cy + ch / 2, 0xFFA0A0AA);
            return;
        }
        int size = (cw - 4) / 3;
        for (int i = 0; i < 9 && page * 9 + i < files.size(); i++) {
            Photos.Picture picture = Photos.load(files.get(page * 9 + i));
            if (picture != null) cover(graphics, picture, cx + i % 3 * (size + 2), cy + 4 + i / 3 * (size + 2), size, size);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double x = event.x();
        double y = event.y();
        if (app == App.HOME) {
            for (App item : apps()) {
                int left = iconX(item.ordinal());
                int top = iconY(item.ordinal());
                if (x >= left && x < left + 32 && y >= top && y < top + 32) {
                    Phone.click(1.5f);
                    open(item);
                    return true;
                }
            }
        } else if (app == App.GALLERY && viewing == null) {
            int size = (cw - 4) / 3;
            List<Path> files = Photos.list();
            for (int i = 0; i < 9 && page * 9 + i < files.size(); i++) {
                int left = cx + i % 3 * (size + 2);
                int top = cy + 4 + i / 3 * (size + 2);
                if (x >= left && x < left + size && y >= top && y < top + size) {
                    view(files.get(page * 9 + i));
                    return true;
                }
            }
        } else if (onPage(x, y)) {
            setFocused(null);
            if (picking) {
                picking = false;
                Browser.savePicture(bx(x), by(y));
            } else {
                Browser.get().setFocus(true);
                Browser.get().sendMousePress(bx(x), by(y), event.button());
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        super.mouseReleased(event);
        if (onPage(event.x(), event.y())) Browser.get().sendMouseRelease(bx(event.x()), by(event.y()), event.button());
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (onPage(x, y)) Browser.get().sendMouseMove(bx(x), by(y));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (!onPage(event.x(), event.y())) return super.mouseDragged(event, dragX, dragY);
        Browser.get().sendMouseMove(bx(event.x()), by(event.y()));
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (!onPage(x, y)) return false;
        Browser.get().sendMouseWheel(bx(x), by(y), scrollY, 0);
        return true;
    }

    private boolean typingOnPage() {
        return app == App.BROWSER && Browser.get() != null && (address == null || !address.isFocused());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (address != null && address.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) go(address.getValue());
            else super.keyPressed(event);
            return true;
        }
        if (typingOnPage()) {
            Browser.get().sendKeyPress(event.key(), event.scancode(), event.modifiers());
            return true;
        }
        // Outside the browser the phone keys still work.
        if (minecraft.options.keySwapOffhand.matches(event)) {
            Phone.putAway(minecraft);
            onClose();
            return true;
        }
        if (BlockPhone.HEADPHONES.matches(event)) {
            Phone.toggleHeadphones(minecraft);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (typingOnPage()) Browser.get().sendKeyRelease(event.key(), event.scancode(), event.modifiers());
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!typingOnPage()) return super.charTyped(event);
        for (char c : Character.toChars(event.codepoint())) Browser.get().sendKeyTyped(c, 0);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
