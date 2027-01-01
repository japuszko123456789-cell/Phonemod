package dev.blockphone.ui;

import de.keksuccino.rinku.RinkuBrowser;
import dev.blockphone.Browser;
import dev.blockphone.BlockPhone;
import dev.blockphone.Flashlight;
import dev.blockphone.Phone;
import dev.blockphone.Photos;
import dev.blockphone.Settings;
import dev.blockphone.Wallpapers;
import dev.blockphone.games.BlockBird;
import dev.blockphone.games.BlockRunner;
import dev.blockphone.games.Calculator;
import dev.blockphone.games.Canvas;
import dev.blockphone.games.Game;
import dev.blockphone.games.OreMerge;
import dev.blockphone.games.Snake;
import dev.blockphone.games.TntSweeper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Zoomed into the phone: you cannot move, and the mouse works the screen. */
public class PhoneScreen extends Screen {
    public enum App {
        BROWSER("Browser"), CAMERA("Camera"), GALLERY("Gallery"), YOUTUBE("YouTube"),
        CALCULATOR("Calculator"), TORCH("Torch"), STORE("Store"), SETTINGS("Settings"),
        RUNNER("Block Runner", "Dodge, jump, slide", new BlockRunner()),
        SNAKE("Snake", "Eat the apples", new Snake()),
        BIRD("Block Bird", "Flap through gaps", new BlockBird()),
        SWEEPER("TNT Sweeper", "Find the TNT", new TntSweeper()),
        MERGE("Ore Merge", "Dirt to netherite", new OreMerge()),
        HOME("Home");

        private final String label, about;
        /** Null for anything that is not a game from the store. */
        private final Game game;

        App(String label) {
            this(label, "", null);
        }

        App(String label, String about, Game game) {
            this.label = label;
            this.about = about;
            this.game = game;
        }

        public Game game() {
            return game;
        }

        public Identifier texture() {
            return Identifier.fromNamespaceAndPath("blockphone", "textures/icon/" + name().toLowerCase(Locale.ROOT) + ".png");
        }
    }

    private static final Calculator CALC = new Calculator();

    /** A flat, rounded button or row. */
    private record Tap(int x, int y, int w, int h, String label, int color, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private static final int GREY = 0xFF34323A, BLUE = 0xFF3F76E4, GREEN = 0xFF3E9B4F, RED = 0xFFC0392B;

    /** The app stays open if you zoom out and back in. */
    private static App app = App.HOME;
    private static boolean sideways;

    private final long opened = System.currentTimeMillis();
    private final List<Tap> taps = new ArrayList<>();
    private EditBox field;
    private Consumer<String> onEnter;
    private boolean picking;
    private int page;
    private Path viewing;
    private boolean confirmDelete;
    private long lastFrame = System.nanoTime();

    // The phone, and the space for the app inside it, in GUI pixels.
    private int px, py, pw, ph;
    private int cx, cy, cw, ch;

    public PhoneScreen() {
        super(Component.literal("Phone"));
    }

    /** What is on the home screen: the built-in apps, then the games you got from the store. */
    public static List<App> apps() {
        List<App> list = new ArrayList<>(List.of(App.BROWSER, App.CAMERA, App.GALLERY, App.YOUTUBE,
                App.CALCULATOR, App.TORCH, App.STORE, App.SETTINGS));
        for (App item : App.values()) {
            if (item.game != null && Settings.installed(item.name())) list.add(item);
        }
        return list;
    }

    public static Calculator calculator() {
        return CALC;
    }

    public void open(App next) {
        saveBest();
        if (next == App.CAMERA) {
            app = App.HOME;
            Browser.setShowing(false);
            Phone.openCamera(minecraft);
            return;
        }
        if (next == App.YOUTUBE) {
            if (Browser.ensure(minecraft)) Browser.get().loadURL("https://www.youtube.com");
            next = App.BROWSER;
        }
        app = next;
        picking = false;
        viewing = null;
        page = 0;
        if (next.game != null) next.game.best = Math.max(next.game.best, Settings.best(next.name()));
        Browser.setShowing(next == App.BROWSER);
        rebuild();
    }

    private static void saveBest() {
        if (app.game != null && app.game.best > Settings.best(app.name())) Settings.setBest(app.name(), app.game.best);
    }

    @Override
    public void removed() {
        saveBest();
    }

    private void rebuild() {
        rebuildWidgets();
    }

    @Override
    protected void init() {
        if (app == App.BROWSER && sideways) {
            pw = Math.min(width - 12, (height - 12) * 16 / 9);
            ph = pw * 9 / 16;
        } else {
            ph = height - 12;
            pw = Math.min(width - 12, Math.max(172, ph * 9 / 16));
        }
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        cx = px + 7;
        cy = py + 20;
        cw = pw - 14;
        ch = ph - 20 - 16;
        field = null;
        onEnter = null;
        if (app == App.BROWSER && Browser.ensure(minecraft)) {
            input(cy, "Search or web address", this::go);
            field.setValue(Browser.get().getURL());
            field.moveCursorToStart(false);
            fitBrowser();
            Browser.get().setFocus(true);
        }
    }

    private void input(int y, String hint, Consumer<String> enter) {
        field = addRenderableWidget(new EditBox(font, cx + 7, y + 4, cw - 14, 10, Component.literal(hint)));
        field.setBordered(false);
        field.setMaxLength(2048);
        field.setHint(Component.literal(hint));
        onEnter = enter;
    }

    public void go(String text) {
        if (text.isBlank() || Browser.get() == null) return;
        Browser.get().loadURL(Browser.toUrl(text));
        setFocused(null);
        Browser.get().setFocus(true);
    }

    private int pageTop() {
        return cy + 34;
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

    @Override
    public void tick() {
        if (!Phone.out()) {
            onClose();
            return;
        }
        if (app == App.BROWSER && field != null && !field.isFocused() && Browser.get() != null) {
            String url = Browser.get().getURL();
            if (url != null && !url.equals(field.getValue())) {
                field.setValue(url);
                field.moveCursorToStart(false);
            }
        }
    }

    // ---- drawing ----

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x90000000);
    }

    /** A rectangle with stepped, blocky corners. */
    private static void round(GuiGraphics g, int x, int y, int w, int h, int color) {
        if (g == null || w < 6 || h < 6) return;
        g.fill(x + 3, y, x + w - 3, y + 1, color);
        g.fill(x + 1, y + 1, x + w - 1, y + 3, color);
        g.fill(x, y + 3, x + w, y + h - 3, color);
        g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, color);
        g.fill(x + 3, y + h - 1, x + w - 3, y + h, color);
    }

    private void tap(GuiGraphics g, int x, int y, int w, int h, String label, int color, Runnable action) {
        taps.add(new Tap(x, y, w, h, label, color, action));
        round(g, x, y, w, h, color);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Grow from the size of the phone in your hands.
        float t = Math.min(1, (System.currentTimeMillis() - opened) / 220f);
        float scale = 0.5f + 0.5f * (1 - (1 - t) * (1 - t));
        g.pose().pushMatrix();
        g.pose().translate(width / 2f, height / 2f);
        g.pose().scale(scale, scale);
        g.pose().translate(-width / 2f, -height / 2f);
        taps.clear();

        // Body: stone-grey frame, side buttons, black glass.
        g.fill(px + pw, py + 40, px + pw + 2, py + 62, 0xFF9A9AA4);
        g.fill(px + pw, py + 70, px + pw + 2, py + 82, 0xFF9A9AA4);
        round(g, px - 1, py - 1, pw + 2, ph + 2, 0xFF9A9AA4);
        round(g, px + 1, py + 1, pw - 2, ph - 2, 0xFF000000);
        round(g, px + 3, py + 3, pw - 6, ph - 6, 0xFF1F1C22);
        if (app == App.HOME) cover(g, Wallpapers.get(Settings.homeWallpaper()), px + 5, py + 5, pw - 10, ph - 10);
        statusBar(g);

        switch (app) {
            case HOME -> home(g, mouseX, mouseY);
            case BROWSER -> browserPage(g);
            case GALLERY -> gallery(g);
            case CALCULATOR -> calculatorPage(g);
            case STORE -> store(g);
            case SETTINGS -> settings(g);
            default -> {
                if (app.game != null) gamePage(g);
            }
        }
        // Gesture bar: press it to go home.
        taps.add(new Tap(px + pw / 2 - 40, py + ph - 14, 80, 12, "gesture", 0, () -> open(App.HOME)));
        g.fill(px + pw / 2 - 28, py + ph - 9, px + pw / 2 + 28, py + ph - 7, 0xFFE8E8EE);
        super.render(g, mouseX, mouseY, partialTick);
        g.pose().popMatrix();
    }

    private void statusBar(GuiGraphics g) {
        g.drawString(font, Phone.time(), px + 10, py + 8, 0xFFFFFFFF, true);
        // Punch-hole camera
        round(g, px + pw / 2 - 5, py + 6, 10, 10, 0xFF000000);
        g.fill(px + pw / 2 - 1, py + 9, px + pw / 2 + 2, py + 12, 0xFF1C2A4A);
        // Signal bars and battery are just for looks.
        for (int i = 0; i < 3; i++) {
            g.fill(px + pw - 34 + i * 3, py + 14 - i * 3, px + pw - 32 + i * 3, py + 16, 0xFFFFFFFF);
        }
        g.fill(px + pw - 20, py + 9, px + pw - 10, py + 16, 0xFFFFFFFF);
        g.fill(px + pw - 10, py + 11, px + pw - 9, py + 14, 0xFFFFFFFF);
        if (Phone.headphones()) g.drawString(font, "\u266B", px + 44, py + 8, 0xFF7CF08A, true);
        if (Flashlight.on()) g.drawString(font, "\u2600", px + 56, py + 8, 0xFFFFE45C, true);
    }

    private void home(GuiGraphics g, int mouseX, int mouseY) {
        // Search bar
        round(g, cx + 2, cy + 6, cw - 4, 20, 0xF04A4652);
        g.drawString(font, "G", cx + 10, cy + 12, 0xFF6EA8FF, true);
        g.drawString(font, "Search", cx + 22, cy + 12, 0xFFC8C6D0, false);
        taps.add(new Tap(cx + 2, cy + 6, cw - 4, 20, "search", 0, () -> open(App.BROWSER)));

        int cell = cw / 4;
        List<App> list = apps();
        // Rows close up when there are many apps, so they all stay on the screen.
        int rows = (list.size() + 3) / 4;
        int row = Math.min(50, (ch - 32) / rows);
        int size = Math.min(28, row - 11);
        int index = 0;
        for (App item : list) {
            int x = cx + index % 4 * cell + (cell - size) / 2;
            int y = cy + 32 + index / 4 * row;
            index++;
            int grow = mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size ? 2 : 0;
            g.blit(RenderPipelines.GUI_TEXTURED, item.texture(), x - grow, y - grow, 0, 0,
                    size + grow * 2, size + grow * 2, 24, 24, 24, 24);
            // Long names shrink until they fit their column.
            float small = Math.min(0.75f, (cell - 2f) / font.width(item.label));
            scaled(g, item.label, x + size / 2, y + size + 2, 0xFFFFFFFF, small);
            taps.add(new Tap(x, y, size, size + 10, item.label, 0, () -> open(item)));
        }
    }

    private void scaled(GuiGraphics g, String text, int x, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.drawCenteredString(font, text, 0, 0, color);
        g.pose().popMatrix();
    }

    private void browserPage(GuiGraphics g) {
        RinkuBrowser browser = Browser.get();
        if (browser == null) {
            g.drawCenteredString(font, "Starting the browser...", cx + cw / 2, cy + ch / 2, 0xFFFFFFFF);
            return;
        }
        round(g, cx, cy, cw, 16, GREY);
        int w = cw / 4;
        tap(g, cx, cy + 18, w - 2, 14, "<", GREY, browser::goBack);
        tap(g, cx + w, cy + 18, w - 2, 14, "Reload", GREY, browser::reload);
        tap(g, cx + 2 * w, cy + 18, w - 2, 14, "Turn", GREY, () -> {
            sideways = !sideways;
            rebuild();
        });
        tap(g, cx + 3 * w, cy + 18, cw - 3 * w, 14, "Save", picking ? BLUE : GREY, () -> {
            picking = true;
            Phone.message(minecraft, "Click a picture to save it");
        });
        fitBrowser();
        if (browser.isTextureReady()) {
            int h = cy + ch - pageTop();
            g.blit(RenderPipelines.GUI_TEXTURED, browser.getTextureIdentifier(), cx, pageTop(), 0, 0, cw, h, cw, h);
        }
    }

    /** Fills a rectangle with a picture, cropping what does not fit. */
    private static void cover(GuiGraphics g, Photos.Picture picture, int x, int y, int w, int h) {
        int rw = Math.max(1, Math.min(picture.width(), picture.height() * w / h));
        int rh = Math.max(1, Math.min(picture.height(), picture.width() * h / w));
        g.blit(RenderPipelines.GUI_TEXTURED, picture.texture(), x, y, (picture.width() - rw) / 2f,
                (picture.height() - rh) / 2f, w, h, rw, rh, picture.width(), picture.height());
    }

    private void title(GuiGraphics g, String text) {
        g.drawString(font, text, cx + 4, cy + 4, 0xFFFFFFFF, true);
    }

    private void gallery(GuiGraphics g) {
        if (viewing != null) {
            Photos.Picture picture = Photos.load(viewing);
            if (picture == null) return;
            int maxH = ch - 44;
            float fit = Math.min(cw / (float) picture.width(), maxH / (float) picture.height());
            int w = Math.max(1, (int) (picture.width() * fit));
            int h = Math.max(1, (int) (picture.height() * fit));
            cover(g, picture, cx + (cw - w) / 2, cy + (maxH - h) / 2, w, h);
            int half = cw / 2;
            String name = viewing.getFileName().toString();
            tap(g, cx, cy + ch - 38, half - 2, 17, "Back", GREY, () -> view(null));
            tap(g, cx + half, cy + ch - 38, cw - half, 17, confirmDelete ? "Really?" : "Delete", RED, () -> {
                if (confirmDelete) {
                    Photos.delete(viewing);
                    view(null);
                } else {
                    confirmDelete = true;
                }
            });
            tap(g, cx, cy + ch - 19, half - 2, 17, "Lock wall", BLUE, () -> Settings.setLockWallpaper(name));
            tap(g, cx + half, cy + ch - 19, cw - half, 17, "Home wall", BLUE, () -> Settings.setHomeWallpaper(name));
            return;
        }
        title(g, "Gallery");
        List<Path> files = Photos.list();
        if (files.isEmpty()) {
            g.drawCenteredString(font, "No pictures yet", cx + cw / 2, cy + ch / 2, 0xFFA0A0AA);
            return;
        }
        int pages = (files.size() + 8) / 9;
        page = Math.floorMod(page, pages);
        int size = (cw - 4) / 3;
        for (int i = 0; i < 9 && page * 9 + i < files.size(); i++) {
            Path file = files.get(page * 9 + i);
            Photos.Picture picture = Photos.load(file);
            int x = cx + i % 3 * (size + 2);
            int y = cy + 18 + i / 3 * (size + 2);
            if (picture != null) cover(g, picture, x, y, size, size);
            taps.add(new Tap(x, y, size, size, "picture", 0, () -> view(file)));
        }
        if (pages > 1) {
            tap(g, cx, cy + ch - 17, 30, 15, "<", GREY, () -> page--);
            tap(g, cx + cw - 30, cy + ch - 17, 30, 15, ">", GREY, () -> page++);
        }
    }

    private void view(Path file) {
        viewing = file;
        confirmDelete = false;
    }

    private void store(GuiGraphics g) {
        title(g, "App Store");
        int y = cy + 18;
        int row = Math.min(34, (ch - 20) / 5);
        for (App item : App.values()) {
            if (item.game == null) continue;
            boolean has = Settings.installed(item.name());
            round(g, cx, y, cw, row - 2, GREY);
            g.blit(RenderPipelines.GUI_TEXTURED, item.texture(), cx + 3, y + (row - 24) / 2, 0, 0, 22, 22, 24, 24, 24, 24);
            g.drawString(font, item.label, cx + 29, y + row / 2 - 10, 0xFFFFFFFF, false);
            g.pose().pushMatrix();
            g.pose().translate(cx + 29, y + row / 2f + 1);
            g.pose().scale(0.7f, 0.7f);
            g.drawString(font, item.about, 0, 0, 0xFFB8B6C0, false);
            g.pose().popMatrix();
            if (has) {
                tap(g, cx + cw - 34, y + 3, 31, row - 8, "Open", BLUE, () -> open(item));
                tap(g, cx + cw - 47, y + 3, 11, row - 8, "x", RED, () -> Settings.setInstalled(item.name(), false));
            } else {
                tap(g, cx + cw - 34, y + 3, 31, row - 8, "Get", GREEN, () -> {
                    Settings.setInstalled(item.name(), true);
                    Phone.message(minecraft, item.label + " added to your home screen");
                });
            }
            y += row;
        }
    }

    private void calculatorPage(GuiGraphics g) {
        title(g, "Calculator");
        int keysTop = cy + ch - 5 * 24;
        round(g, cx, cy + 18, cw, keysTop - cy - 22, 0xFF34323A);
        String sum = CALC.sum();
        g.drawString(font, sum, cx + cw - 6 - font.width(sum), keysTop - 34, 0xFFA0A0AA, false);
        String shown = CALC.shown();
        float size = Math.min(2f, (cw - 12f) / font.width(shown));
        g.pose().pushMatrix();
        g.pose().translate(cx + cw - 6, keysTop - 22);
        g.pose().scale(size, size);
        g.drawString(font, shown, -font.width(shown), 0, 0xFFFFFFFF, false);
        g.pose().popMatrix();
        String[] keys = {"C", "<", "%", "\u00f7", "7", "8", "9", "\u00d7", "4", "5", "6", "-", "1", "2", "3", "+", "0", ".", "="};
        int wide = cw / 4;
        for (int i = 0; i < keys.length; i++) {
            String key = keys[i];
            // The equals key takes the last two places.
            int w = key.equals("=") ? wide * 2 : wide;
            int color = key.equals("=") ? BLUE : i % 4 == 3 ? 0xFFB8860B : i < 3 ? 0xFF5A5766 : GREY;
            tap(g, cx + i % 4 * wide, keysTop + i / 4 * 24, w - 2, 22, key, color, () -> CALC.press(key.charAt(0)));
        }
    }

    private void gamePage(GuiGraphics g) {
        Game game = app.game;
        game.resize(cw, ch);
        long now = System.nanoTime();
        game.update(Math.min(0.05f, (now - lastFrame) / 1e9f));
        lastFrame = now;
        if (game.over()) saveBest();
        g.enableScissor(cx, cy, cx + cw, cy + ch);
        game.draw(new Canvas() {
            @Override
            public void fill(int x, int y, int w, int h, int color) {
                if (w > 0 && h > 0) g.fill(cx + x, cy + y, cx + x + w, cy + y + h, color);
            }

            @Override
            public void text(String text, int x, int y, int color, float scale) {
                scaled(g, text, cx + x, cy + y, color, scale);
            }
        });
        g.disableScissor();
    }

    private void torch(GuiGraphics g) {
        title(g, "Torch");
        int mid = cx + cw / 2;
        g.blit(RenderPipelines.GUI_TEXTURED, App.TORCH.texture(), mid - 36, cy + 40, 0, 0, 72, 72, 24, 24, 24, 24);
        tap(g, mid - 40, cy + 128, 80, 22, Flashlight.on() ? "Turn off" : "Turn on",
                Flashlight.on() ? 0xFFB8860B : GREY, Flashlight::toggle);
    }

    private void settings(GuiGraphics g) {
        title(g, "Settings");
        tap(g, cx, cy + 18, cw, 18, "Lock wallpaper: " + label(Settings.lockWallpaper()), GREY,
                () -> Settings.setLockWallpaper(after(Settings.lockWallpaper())));
        tap(g, cx, cy + 40, cw, 18, "Home wallpaper: " + label(Settings.homeWallpaper()), GREY,
                () -> Settings.setHomeWallpaper(after(Settings.homeWallpaper())));
        String key = BlockPhone.HEADPHONES.getTranslatedKeyMessage().getString();
        g.drawString(font, "Headphones key: " + key, cx + 4, cy + 68, 0xFFA0A0AA, false);
    }

    private static String label(String wallpaper) {
        return Wallpapers.BUILT_IN.contains(wallpaper) ? wallpaper : "Picture";
    }

    private static String after(String wallpaper) {
        return Wallpapers.BUILT_IN.get((Wallpapers.BUILT_IN.indexOf(wallpaper) + 1) % Wallpapers.BUILT_IN.size());
    }

    // ---- input ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double x = event.x();
        double y = event.y();
        // Later ones are drawn on top, so they win.
        for (int i = taps.size() - 1; i >= 0; i--) {
            Tap tap = taps.get(i);
            if (tap.contains(x, y)) {
                setFocused(null);
                Phone.click(1.5f);
                tap.action().run();
                // Opening an app rebuilds the screen itself.
                return true;
            }
        }
        if (app.game != null && x >= cx && x < cx + cw && y >= cy && y < cy + ch) {
            app.game.click((int) x - cx, (int) y - cy, event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            return true;
        }
        if (onPage(x, y)) {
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
        if (app == App.GALLERY && viewing == null) {
            page -= (int) Math.signum(scrollY);
            return true;
        }
        if (!onPage(x, y)) return false;
        Browser.get().sendMouseWheel(bx(x), by(y), scrollY, 0);
        return true;
    }

    private boolean typingOnPage() {
        return app == App.BROWSER && Browser.get() != null && (field == null || !field.isFocused());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (field != null && field.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) onEnter.accept(field.getValue());
            else super.keyPressed(event);
            return true;
        }
        if (typingOnPage()) {
            Browser.get().sendKeyPress(event.key(), event.scancode(), event.modifiers());
            return true;
        }
        if (app.game != null) {
            Game.Key key = gameKey(event.key());
            if (key != null) {
                app.game.press(key);
                return true;
            }
        }
        if (app == App.CALCULATOR) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) CALC.press('=');
            if (event.key() == GLFW.GLFW_KEY_BACKSPACE) CALC.press('<');
        }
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

    private static Game.Key gameKey(int key) {
        return switch (key) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> Game.Key.LEFT;
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> Game.Key.RIGHT;
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> Game.Key.UP;
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> Game.Key.DOWN;
            case GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_ENTER -> Game.Key.OK;
            default -> null;
        };
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (typingOnPage()) Browser.get().sendKeyRelease(event.key(), event.scancode(), event.modifiers());
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (app == App.CALCULATOR) {
            // Enter and Backspace arrive as key presses.
            if (event.codepoint() < 128 && event.codepoint() != '<') CALC.press((char) event.codepoint());
            return true;
        }
        if (!typingOnPage()) return super.charTyped(event);
        for (char c : Character.toChars(event.codepoint())) Browser.get().sendKeyTyped(c, 0);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
