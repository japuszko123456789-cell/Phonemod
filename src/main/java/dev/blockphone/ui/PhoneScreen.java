package dev.blockphone.ui;

import de.keksuccino.rinku.RinkuBrowser;
import dev.blockphone.Alarms;
import dev.blockphone.Browser;
import dev.blockphone.BlockPhone;
import dev.blockphone.Compass;
import dev.blockphone.Flashlight;
import dev.blockphone.Installs;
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
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Zoomed into the phone: you cannot move, and the mouse works the screen. */
public class PhoneScreen extends Screen {
    public enum App {
        CAMERA("Camera"), GALLERY("Gallery"), YOUTUBE("YouTube"), CALCULATOR("Calculator"), TORCH("Torch"),
        ALARM("Alarm"), COMPASS("Compass"), STORE("Store"), SETTINGS("Settings"),
        RUNNER("Block Runner", "Dodge, jump, slide", new BlockRunner()),
        SNAKE("Snake", "Eat the apples", new Snake()),
        BIRD("Block Bird", "Flap through gaps", new BlockBird()),
        SWEEPER("TNT Sweeper", "Find the TNT", new TntSweeper()),
        MERGE("Ore Merge", "Dirt to netherite", new OreMerge()),
        /** Reached through the search bar. */
        BROWSER("Browser"), HOME("Home");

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

    /** A flat, rounded button or row. */
    private record Tap(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private enum Part { NONE, LEFT, RIGHT, TOP, BOTTOM, LOUDER, QUIETER, POWER }

    private static final int GREY = 0xFF34323A, BLUE = 0xFF3F76E4, GREEN = 0xFF3E9B4F, RED = 0xFFC0392B;
    private static final Calculator CALC = new Calculator();

    /** The app stays open if you zoom out and back in. */
    private static App app = App.HOME;

    private final long opened = System.currentTimeMillis();
    private long lastFrame = System.nanoTime();
    private long volumeShown;
    private final List<Tap> taps = new ArrayList<>();
    private EditBox field;
    private Consumer<String> onEnter;
    private boolean picking;
    private boolean appList;
    private int page;
    private Path viewing;
    private boolean confirmDelete;
    private int alarmMinutes = 7 * 60;

    // Moving apps around the home screen.
    private App held;
    private boolean dragging;
    private double heldX, heldY;

    // The phone, the space for the app inside it, and a narrower column for lists, in GUI pixels.
    private int px, py, pw, ph;
    private int cx, cy, cw, ch;
    private int ax, aw;

    public PhoneScreen() {
        super(Component.literal("Phone"));
    }

    /** What is on the home screen, in the order you left it. */
    public static List<App> apps() {
        List<App> list = new ArrayList<>();
        for (App item : App.values()) {
            if (item == App.HOME || item == App.BROWSER) continue;
            if (item.game == null || Settings.installed(item.name()) || Installs.running(item.name())) list.add(item);
        }
        List<String> order = Arrays.asList(Settings.get("order", "").split(","));
        list.sort(Comparator.comparingInt(item -> {
            int at = order.indexOf(item.name());
            return at < 0 ? 100 + item.ordinal() : at;
        }));
        return list;
    }

    /** Puts an app in another place on the home screen. */
    public static void move(App item, int to) {
        List<App> list = new ArrayList<>(apps());
        if (!list.remove(item)) return;
        list.add(Math.max(0, Math.min(list.size(), to)), item);
        Settings.put("order", String.join(",", list.stream().map(App::name).toList()));
    }

    public static Calculator calculator() {
        return CALC;
    }

    public static App current() {
        return app;
    }

    public void open(App next) {
        leaveApp();
        // Closing an app closes its page, so nothing carries on playing.
        if (next != app && (app == App.BROWSER || app == App.YOUTUBE)) Browser.stop();
        if (next == App.CAMERA) {
            app = App.HOME;
            Browser.setShowing(false);
            Phone.openCamera(minecraft);
            return;
        }
        app = next;
        picking = false;
        appList = false;
        viewing = null;
        page = 0;
        held = null;
        if (next.game != null) next.game.best = Math.max(next.game.best, Settings.best(next.name()));
        if (next != App.BROWSER && next != App.YOUTUBE) Browser.setShowing(false);
        lastFrame = System.nanoTime();
        rebuildWidgets();
    }

    /** Games wait for you, and their best score is written down. */
    private static void leaveApp() {
        if (app.game == null) return;
        app.game.pause();
        saveBest();
    }

    private static void saveBest() {
        if (app.game != null && app.game.best > Settings.best(app.name())) Settings.setBest(app.name(), app.game.best);
    }

    @Override
    public void removed() {
        leaveApp();
    }

    private void turn() {
        Phone.turn();
        if (app.game != null) app.game.pause();
        Phone.click(1.2f);
        rebuildWidgets();
    }

    @Override
    protected void init() {
        boolean wide = Phone.sideways();
        if (wide) {
            pw = Math.min(width - 28, (height - 24) * 16 / 9);
            ph = pw * 9 / 16;
        } else {
            ph = height - 12;
            pw = Math.min(width - 28, Math.max(172, ph * 9 / 16));
        }
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        cx = px + (wide ? 16 : 7);
        cy = py + 20;
        cw = pw - (wide ? 32 : 14);
        ch = ph - 20 - 16;
        aw = Math.min(cw, 200);
        ax = cx + (cw - aw) / 2;
        field = null;
        onEnter = null;
        boolean web = app == App.BROWSER || app == App.YOUTUBE;
        if (web && Browser.ensure(minecraft)) {
            Browser.show(app == App.YOUTUBE);
            Browser.setShowing(true);
            if (app == App.BROWSER) {
                field = addRenderableWidget(new EditBox(font, cx + 7, cy + 4, cw - 14, 10, Component.literal("Address")));
                field.setBordered(false);
                field.setMaxLength(2048);
                field.setHint(Component.literal("Search or web address"));
                field.setValue(Browser.get().getURL());
                field.moveCursorToStart(false);
                onEnter = this::go;
            }
            fitBrowser();
            Browser.get().setFocus(true);
        }
    }

    public void go(String text) {
        if (text.isBlank() || Browser.get() == null) return;
        Browser.get().loadURL(Browser.toUrl(text));
        setFocused(null);
        Browser.get().setFocus(true);
    }

    /** YouTube fills the screen; the browser leaves room for its address bar and buttons. */
    private int pageTop() {
        return app == App.YOUTUBE ? cy : cy + 34;
    }

    private void fitBrowser() {
        double scale = minecraft.getWindow().getGuiScale();
        Browser.resize((int) (cw * scale), (int) ((cy + ch - pageTop()) * scale));
    }

    private boolean onPage(double x, double y) {
        return (app == App.BROWSER || app == App.YOUTUBE) && Browser.get() != null
                && x >= cx && x < cx + cw && y >= pageTop() && y < cy + ch;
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
        if (w < 6 || h < 6) return;
        g.fill(x + 3, y, x + w - 3, y + 1, color);
        g.fill(x + 1, y + 1, x + w - 1, y + 3, color);
        g.fill(x, y + 3, x + w, y + h - 3, color);
        g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, color);
        g.fill(x + 3, y + h - 1, x + w - 3, y + h, color);
    }

    private void tap(GuiGraphics g, int x, int y, int w, int h, String label, int color, Runnable action) {
        taps.add(new Tap(x, y, w, h, action));
        round(g, x, y, w, h, color);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
    }

    /** The side buttons: x, y, width, height. Volume is long, power is short. */
    private int[] button(boolean power) {
        int from = power ? 82 : 34, length = power ? 18 : 42;
        return Phone.sideways() ? new int[]{px + from, py - 4, length, 4} : new int[]{px + pw, py + from, 4, length};
    }

    private Part part(double x, double y) {
        int[] volume = button(false), power = button(true);
        if (inside(volume, x, y, 3)) {
            // The top half is louder; turned on its side, that end is on the left.
            boolean first = Phone.sideways() ? x < volume[0] + volume[2] / 2.0 : y < volume[1] + volume[3] / 2.0;
            return first ? Part.LOUDER : Part.QUIETER;
        }
        if (inside(power, x, y, 3)) return Part.POWER;
        if (x < px - 5 || x >= px + pw + 5 || y < py - 5 || y >= py + ph + 5) return Part.NONE;
        if (x < px + 5) return Part.LEFT;
        if (x >= px + pw - 5) return Part.RIGHT;
        if (y < py + 5) return Part.TOP;
        if (y >= py + ph - 5) return Part.BOTTOM;
        return Part.NONE;
    }

    private static boolean inside(int[] box, double x, double y, int slack) {
        return x >= box[0] - slack && x < box[0] + box[2] + slack && y >= box[1] - slack && y < box[1] + box[3] + slack;
    }

    private static void outline(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y, 0xFFFFFFFF);
        g.fill(x - 1, y + h, x + w + 1, y + h + 1, 0xFFFFFFFF);
        g.fill(x - 1, y, x, y + h, 0xFFFFFFFF);
        g.fill(x + w, y, x + w + 1, y + h, 0xFFFFFFFF);
    }

    /** Switching the torch on moves the phone to your off hand, so you can use the other. */
    public void torchPressed() {
        Flashlight.toggle();
        if (Flashlight.on() && !Phone.offhand()) toOffhand();
    }

    /** Beside the phone, to carry it in one hand. */
    private int[] handsButton() {
        int w = Math.max(14, Math.min(54, px - 10));
        return new int[]{px - w - 7, py + ph - 20, w, 18};
    }

    public void toOffhand() {
        Phone.switchHands(minecraft);
        onClose();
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

        // The screen's faint blue glow, in layers that add up towards the phone.
        for (int i = 6; i >= 1; i--) round(g, px - i * 2, py - i * 2, pw + i * 4, ph + i * 4, 0x0C4A8CFF);
        // Body: stone-grey frame, side buttons, black glass.
        for (boolean power : new boolean[]{false, true}) {
            int[] b = button(power);
            g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], 0xFF9A9AA4);
        }
        round(g, px - 1, py - 1, pw + 2, ph + 2, 0xFF9A9AA4);
        round(g, px + 1, py + 1, pw - 2, ph - 2, 0xFF000000);
        round(g, px + 3, py + 3, pw - 6, ph - 6, 0xFF1F1C22);
        if (app == App.HOME) cover(g, Wallpapers.get(Settings.homeWallpaper()), px + 5, py + 5, pw - 10, ph - 10);
        statusBar(g);

        switch (app) {
            case HOME -> home(g, mouseX, mouseY);
            case BROWSER, YOUTUBE -> webPage(g);
            case GALLERY -> gallery(g);
            case TORCH -> torch(g);
            case SETTINGS -> settings(g);
            case CALCULATOR -> calculatorPage(g);
            case STORE -> store(g);
            case ALARM -> alarm(g);
            case COMPASS -> compass(g);
            default -> {
                if (app.game != null) gamePage(g);
            }
        }
        // Gesture bar: press it to go home.
        taps.add(new Tap(px + pw / 2 - 40, py + ph - 14, 80, 9, () -> open(App.HOME)));
        g.fill(px + pw / 2 - 28, py + ph - 9, px + pw / 2 + 28, py + ph - 7, 0xFFE8E8EE);

        // Whatever the mouse is over on the edge of the phone lights up.
        switch (part(mouseX, mouseY)) {
            case LEFT -> g.fill(px - 2, py + 3, px, py + ph - 3, 0xFFFFFFFF);
            case RIGHT -> g.fill(px + pw, py + 3, px + pw + 2, py + ph - 3, 0xFFFFFFFF);
            case TOP -> g.fill(px + 3, py - 2, px + pw - 3, py, 0xFFFFFFFF);
            case BOTTOM -> g.fill(px + 3, py + ph, px + pw - 3, py + ph + 2, 0xFFFFFFFF);
            case LOUDER, QUIETER -> {
                int[] b = button(false);
                outline(g, b[0], b[1], b[2], b[3]);
            }
            case POWER -> {
                int[] b = button(true);
                outline(g, b[0], b[1], b[2], b[3]);
            }
            default -> {
            }
        }
        if (System.currentTimeMillis() - volumeShown < 1200) {
            int x = px + pw / 2 - 45, y = py + 22;
            round(g, x, y, 90, 18, 0xF0101014);
            g.drawString(font, "\u266A", x + 6, y + 5, 0xFFFFFFFF, false);
            g.fill(x + 18, y + 7, x + 78, y + 11, 0xFF55525E);
            g.fill(x + 18, y + 7, x + 18 + Settings.volume() * 6, y + 11, 0xFF6EA8FF);
        }
        int[] hands = handsButton();
        tap(g, hands[0], hands[1], hands[2], hands[3], hands[2] < 40 ? "G" : "Off hand", GREY, this::toOffhand);

        if (Alarms.ringing() != null) {
            int x = px + pw / 2 - 70, y = py + ph / 2 - 30;
            taps.add(new Tap(px, py, pw, ph, () -> {}));
            round(g, x, y, 140, 62, 0xF8101014);
            g.drawCenteredString(font, "\u23F0 " + Alarms.ringing(), px + pw / 2, y + 10, 0xFFFFD54A);
            tap(g, x + 30, y + 32, 80, 20, "Stop", RED, Alarms::stop);
        }
        super.render(g, mouseX, mouseY, partialTick);
        g.pose().popMatrix();
    }

    private void statusBar(GuiGraphics g) {
        g.drawString(font, Phone.time(), px + 10, py + 8, 0xFFFFFFFF, true);
        // Punch-hole camera: at the top, or at the side when turned.
        int hx = Phone.sideways() ? px + 5 : px + pw / 2 - 5;
        int hy = Phone.sideways() ? py + ph / 2 - 5 : py + 6;
        round(g, hx, hy, 10, 10, 0xFF000000);
        g.fill(hx + 4, hy + 3, hx + 7, hy + 6, 0xFF1C2A4A);
        // Signal bars and battery are just for looks.
        for (int i = 0; i < 3; i++) {
            g.fill(px + pw - 34 + i * 3, py + 14 - i * 3, px + pw - 32 + i * 3, py + 16, 0xFFFFFFFF);
        }
        g.fill(px + pw - 20, py + 9, px + pw - 10, py + 16, 0xFFFFFFFF);
        g.fill(px + pw - 10, py + 11, px + pw - 9, py + 14, 0xFFFFFFFF);
        if (Phone.headphones()) g.drawString(font, "\u266B", px + 44, py + 8, 0xFF7CF08A, true);
        if (Flashlight.on()) g.drawString(font, "\u2600", px + 56, py + 8, 0xFFFFE45C, true);
        if (Alarms.list().stream().anyMatch(Alarms.Alarm::on)) {
            g.drawString(font, "\u23F0", px + 68, py + 8, 0xFFFFFFFF, true);
        }
    }

    // ---- home screen ----

    private int columns() {
        return Phone.sideways() ? 7 : 4;
    }

    private int rowHeight(int count) {
        int rows = Math.max(1, (count + columns() - 1) / columns());
        return Math.min(50, (ch - 30) / rows);
    }

    /** Where the app in this place is drawn: x, y, size. */
    private int[] slot(int index, int count) {
        int cell = cw / columns(), row = rowHeight(count);
        int size = Math.max(16, Math.min(28, row - 11));
        return new int[]{cx + index % columns() * cell + (cell - size) / 2, cy + 30 + index / columns() * row, size};
    }

    private App appAt(double x, double y) {
        List<App> list = apps();
        for (int i = 0; i < list.size(); i++) {
            int[] at = slot(i, list.size());
            if (x >= at[0] && x < at[0] + at[2] && y >= at[1] && y < at[1] + at[2] + 9) return list.get(i);
        }
        return null;
    }

    /** The place on the grid nearest to this point. */
    private int placeAt(double x, double y) {
        int cell = cw / columns(), count = apps().size();
        int col = Math.max(0, Math.min(columns() - 1, (int) (x - cx) / cell));
        int row = Math.max(0, (int) (y - cy - 30) / rowHeight(count));
        return Math.min(count - 1, row * columns() + col);
    }

    private void home(GuiGraphics g, int mouseX, int mouseY) {
        // Search bar: this is the way into the web.
        int bw = Math.min(cw - 4, 220), bx = cx + (cw - bw) / 2;
        round(g, bx, cy + 4, bw, 20, 0xF04A4652);
        g.drawString(font, "G", bx + 8, cy + 10, 0xFF6EA8FF, true);
        g.drawString(font, "Search", bx + 20, cy + 10, 0xFFC8C6D0, false);
        taps.add(new Tap(bx, cy + 4, bw, 20, () -> open(App.BROWSER)));

        List<App> list = apps();
        for (int i = 0; i < list.size(); i++) {
            App item = list.get(i);
            int[] at = slot(i, list.size());
            if (item == held && dragging) continue;
            boolean over = !dragging && mouseX >= at[0] && mouseX < at[0] + at[2] && mouseY >= at[1] && mouseY < at[1] + at[2];
            icon(g, item, at[0], at[1], at[2], over ? 2 : 0);
            boolean loading = Installs.running(item.name());
            if (loading) {
                g.fill(at[0], at[1], at[0] + at[2], at[1] + at[2], 0xB0101014);
                g.drawCenteredString(font, Installs.percent(item.name()) + "%", at[0] + at[2] / 2, at[1] + at[2] / 2 - 4, 0xFFFFFFFF);
            }
            // Long names shrink until they fit their column.
            float small = Math.min(0.75f, (cw / columns() - 2f) / font.width(item.label));
            scaled(g, item.label, at[0] + at[2] / 2, at[1] + at[2] + 2, 0xFFFFFFFF, small);
        }
        if (held != null && dragging) {
            int size = slot(0, list.size())[2];
            icon(g, held, mouseX - size / 2, mouseY - size / 2, size, 3);
        }
    }

    private void icon(GuiGraphics g, App item, int x, int y, int size, int grow) {
        g.blit(RenderPipelines.GUI_TEXTURED, item.texture(), x - grow, y - grow, 0, 0,
                size + grow * 2, size + grow * 2, 24, 24, 24, 24);
    }

    private void scaled(GuiGraphics g, String text, int x, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.drawCenteredString(font, text, 0, 0, color);
        g.pose().popMatrix();
    }

    // ---- apps ----

    private void webPage(GuiGraphics g) {
        RinkuBrowser browser = Browser.get();
        if (browser == null) {
            g.drawCenteredString(font, "Loading...", cx + cw / 2, cy + ch / 2, 0xFFFFFFFF);
            return;
        }
        if (app == App.BROWSER) {
            round(g, cx, cy, cw, 16, GREY);
            int w = cw / 3;
            tap(g, cx, cy + 18, w - 2, 14, "<", GREY, browser::goBack);
            tap(g, cx + w, cy + 18, w - 2, 14, "Reload", GREY, browser::reload);
            tap(g, cx + 2 * w, cy + 18, cw - 2 * w, 14, "Save", picking ? BLUE : GREY, () -> {
                picking = true;
                Phone.message(minecraft, "Click a picture to save it");
            });
        }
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
        g.drawString(font, text, ax + 4, cy + 4, 0xFFFFFFFF, true);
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
            int half = aw / 2;
            String name = viewing.getFileName().toString();
            tap(g, ax, cy + ch - 38, half - 2, 17, "Back", GREY, () -> view(null));
            tap(g, ax + half, cy + ch - 38, aw - half, 17, confirmDelete ? "Really?" : "Delete", RED, () -> {
                if (confirmDelete) {
                    Photos.delete(viewing);
                    view(null);
                } else {
                    confirmDelete = true;
                }
            });
            tap(g, ax, cy + ch - 19, half - 2, 17, "Lock wall", BLUE, () -> Settings.setLockWallpaper(name));
            tap(g, ax + half, cy + ch - 19, aw - half, 17, "Home wall", BLUE, () -> Settings.setHomeWallpaper(name));
            return;
        }
        g.drawString(font, "Gallery", cx + 4, cy + 4, 0xFFFFFFFF, true);
        List<Path> files = Photos.list();
        if (files.isEmpty()) {
            g.drawCenteredString(font, "No pictures yet", cx + cw / 2, cy + ch / 2, 0xFFA0A0AA);
            return;
        }
        int across = Phone.sideways() ? 6 : 3;
        int size = (cw - (across - 1) * 2) / across;
        int down = Math.max(1, (ch - 36) / (size + 2));
        int each = across * down;
        int pages = (files.size() + each - 1) / each;
        page = Math.floorMod(page, pages);
        for (int i = 0; i < each && page * each + i < files.size(); i++) {
            Path file = files.get(page * each + i);
            Photos.Picture picture = Photos.load(file);
            int x = cx + i % across * (size + 2);
            int y = cy + 16 + i / across * (size + 2);
            if (picture != null) cover(g, picture, x, y, size, size);
            taps.add(new Tap(x, y, size, size, () -> view(file)));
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

    private void torch(GuiGraphics g) {
        title(g, "Torch");
        int mid = cx + cw / 2;
        int size = Math.min(64, ch - 70);
        g.blit(RenderPipelines.GUI_TEXTURED, App.TORCH.texture(), mid - size / 2, cy + 22, 0, 0, size, size, 24, 24, 24, 24);
        tap(g, mid - 40, cy + 30 + size, 80, 22, Flashlight.on() ? "Turn off" : "Turn on",
                Flashlight.on() ? 0xFFB8860B : GREY, this::torchPressed);
    }

    private void settings(GuiGraphics g) {
        if (appList) {
            installedList(g);
            return;
        }
        title(g, "Settings");
        wallpapers(g, cy + 18, "Lock screen", Settings.lockWallpaper(), Settings::setLockWallpaper);
        wallpapers(g, cy + 78, "Home screen", Settings.homeWallpaper(), Settings::setHomeWallpaper);
        tap(g, ax, cy + 140, aw, 18, "Apps (" + apps().size() + ")  >", GREY, () -> {
            appList = true;
            page = 0;
        });
        String key = BlockPhone.HEADPHONES.getTranslatedKeyMessage().getString();
        if (ch >= 174) g.drawString(font, "Headphones key: " + key, ax + 4, cy + 164, 0xFFA0A0AA, false);
    }

    private void wallpapers(GuiGraphics g, int y, String name, String chosen, Consumer<String> set) {
        g.drawString(font, name, ax + 4, y, 0xFFC8C6D0, false);
        int w = (aw - 8) / 5;
        for (int i = 0; i < Wallpapers.BUILT_IN.size(); i++) {
            String wall = Wallpapers.BUILT_IN.get(i);
            int x = ax + i * (w + 2), top = y + 10;
            if (wall.equals(chosen)) g.fill(x - 1, top - 1, x + w + 1, top + 47, 0xFFFFFFFF);
            cover(g, Wallpapers.get(wall), x, top, w, 46);
            taps.add(new Tap(x, top, w, 46, () -> set.accept(wall)));
        }
    }

    /** Every app on the phone, as in a real phone's settings. Store games can be removed here. */
    private void installedList(GuiGraphics g) {
        tap(g, ax, cy, 20, 14, "<", GREY, () -> appList = false);
        g.drawString(font, "Apps", ax + 26, cy + 3, 0xFFFFFFFF, true);
        List<App> list = apps();
        int each = Math.max(1, (ch - 36) / 20);
        int pages = (list.size() + each - 1) / each;
        page = Math.floorMod(page, pages);
        for (int i = 0; i < each && page * each + i < list.size(); i++) {
            App item = list.get(page * each + i);
            int y = cy + 18 + i * 20;
            round(g, ax, y, aw, 18, GREY);
            icon(g, item, ax + 3, y + 2, 14, 0);
            g.drawString(font, item.label, ax + 22, y + 5, 0xFFFFFFFF, false);
            if (item.game == null) {
                g.drawString(font, "System", ax + aw - 40, y + 5, 0xFF8A8894, false);
            } else if (Installs.running(item.name())) {
                g.drawString(font, Installs.percent(item.name()) + "%", ax + aw - 26, y + 5, 0xFF7CF08A, false);
            } else {
                tap(g, ax + aw - 52, y + 2, 49, 14, "Uninstall", RED, () -> Settings.setInstalled(item.name(), false));
            }
        }
        if (pages > 1) {
            tap(g, ax, cy + ch - 16, 30, 14, "<", GREY, () -> page--);
            tap(g, ax + aw - 30, cy + ch - 16, 30, 14, ">", GREY, () -> page++);
        }
    }

    private void store(GuiGraphics g) {
        title(g, "App Store");
        int y = cy + 18;
        int row = Math.min(34, (ch - 20) / 5);
        for (App item : App.values()) {
            if (item.game == null) continue;
            boolean has = Settings.installed(item.name());
            round(g, ax, y, aw, row - 2, GREY);
            icon(g, item, ax + 3, y + (row - 24) / 2, 22, 0);
            g.drawString(font, item.label, ax + 29, y + row / 2 - 10, 0xFFFFFFFF, false);
            if (Installs.running(item.name())) {
                int percent = Installs.percent(item.name());
                int length = aw - 68;
                g.fill(ax + 29, y + row / 2 + 3, ax + 29 + length, y + row / 2 + 6, 0xFF55525E);
                g.fill(ax + 29, y + row / 2 + 3, ax + 29 + length * percent / 100, y + row / 2 + 6, GREEN);
                String text = percent < 90 ? percent + "%" : "Install";
                g.drawString(font, text, ax + aw - 4 - font.width(text), y + row / 2 - 4, 0xFF7CF08A, false);
            } else {
                g.pose().pushMatrix();
                g.pose().translate(ax + 29, y + row / 2f + 1);
                g.pose().scale(0.7f, 0.7f);
                g.drawString(font, item.about, 0, 0, 0xFFB8B6C0, false);
                g.pose().popMatrix();
                if (has) tap(g, ax + aw - 34, y + 3, 31, row - 8, "Open", BLUE, () -> open(item));
                else tap(g, ax + aw - 34, y + 3, 31, row - 8, "Get", GREEN, () -> Installs.start(item.name(), item.label));
            }
            y += row;
        }
    }

    private void alarm(GuiGraphics g) {
        title(g, "Alarm");
        int mid = cx + cw / 2;
        round(g, ax, cy + 16, aw, 52, GREY);
        scaled(g, new Alarms.Alarm(alarmMinutes, true).time(), mid, cy + 22, 0xFFFFFFFF, 2);
        int w = (aw - 8) / 4;
        String[] labels = {"-1h", "+1h", "-10m", "+10m"};
        int[] steps = {-60, 60, -10, 10};
        for (int i = 0; i < 4; i++) {
            int step = steps[i];
            tap(g, ax + 2 + i * w, cy + 44, w - 2, 20, labels[i], 0xFF55525E,
                    () -> alarmMinutes = Math.floorMod(alarmMinutes + step, 1440));
        }
        List<Alarms.Alarm> alarms = Alarms.list();
        boolean room = alarms.size() < Alarms.MOST;
        tap(g, ax, cy + 72, aw, 18, room ? "Add alarm" : "Delete one to add more", room ? GREEN : GREY, () -> {
            if (!room) return;
            alarms.add(new Alarms.Alarm(alarmMinutes, true));
            Alarms.save(alarms);
        });
        int row = Math.min(22, (ch - 94) / Alarms.MOST);
        for (int i = 0; i < alarms.size(); i++) {
            int index = i, y = cy + 94 + i * row;
            Alarms.Alarm alarm = alarms.get(i);
            round(g, ax, y, aw, row - 2, GREY);
            g.drawString(font, alarm.time(), ax + 6, y + (row - 10) / 2, alarm.on() ? 0xFFFFFFFF : 0xFF77747E, false);
            tap(g, ax + aw - 52, y + 2, 30, row - 6, alarm.on() ? "On" : "Off", alarm.on() ? BLUE : 0xFF55525E, () -> {
                alarms.set(index, new Alarms.Alarm(alarm.minutes(), !alarm.on()));
                Alarms.save(alarms);
            });
            tap(g, ax + aw - 18, y + 2, 15, row - 6, "x", RED, () -> {
                alarms.remove(index);
                Alarms.save(alarms);
            });
        }
    }

    private void compass(GuiGraphics g) {
        title(g, "Compass");
        if (minecraft.player == null) return;
        float heading = Compass.heading(minecraft.player.getYRot());
        int mid = cx + cw / 2;
        int radius = Math.max(30, Math.min(Math.min(aw / 2 - 10, (ch - 74) / 2), 60));
        int middle = cy + 18 + radius;
        // Dial
        for (int y = -radius; y <= radius; y++) {
            int half = (int) Math.sqrt(radius * radius - y * y);
            g.fill(mid - half, middle + y, mid + half, middle + y + 1, 0xFF2C2A34);
        }
        for (int i = 0; i < 72; i++) {
            double a = Math.toRadians(i * 5 - heading);
            int r = radius - (i % 9 == 0 ? 7 : 3);
            for (int step = r; step < radius; step++) {
                int x = mid + (int) Math.round(Math.sin(a) * step), y = middle - (int) Math.round(Math.cos(a) * step);
                g.fill(x, y, x + 1, y + 1, i % 9 == 0 ? 0xFFFFFFFF : 0xFF77747E);
            }
        }
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(i * 90 - heading);
            int x = mid + (int) Math.round(Math.sin(a) * (radius - 15));
            int y = middle - (int) Math.round(Math.cos(a) * (radius - 15));
            g.drawCenteredString(font, Compass.SHORT[i * 2], x, y - 4, i == 0 ? 0xFFFF5555 : 0xFFFFFFFF);
        }
        // The arrow at the top is the way you face.
        for (int i = 0; i < 6; i++) g.fill(mid - i, middle - radius - 3 + i, mid + i + 1, middle - radius - 2 + i, 0xFFFFD54A);
        int sector = Compass.sector(heading);
        int y = middle + radius + 5;
        g.drawCenteredString(font, Compass.LONG[sector] + " " + Math.round(heading) % 360 + "\u00B0", mid, y, 0xFFFFFFFF);
        var at = minecraft.player.blockPosition();
        g.drawCenteredString(font, "X " + at.getX() + "  Y " + at.getY() + "  Z " + at.getZ(), mid, y + 11, 0xFFA0A0AA);
        tap(g, mid - 55, y + 23, 110, 16, Compass.onScreen() ? "Hide from screen" : "Show on screen",
                Compass.onScreen() ? BLUE : GREY, Compass::toggle);
    }

    private void calculatorPage(GuiGraphics g) {
        title(g, "Calculator");
        int keyHeight = Math.min(24, (ch - 56) / 5);
        int keysTop = cy + ch - 5 * keyHeight;
        round(g, ax, cy + 16, aw, keysTop - cy - 20, GREY);
        String sum = CALC.sum();
        g.drawString(font, sum, ax + aw - 6 - font.width(sum), cy + 20, 0xFFA0A0AA, false);
        String shown = CALC.shown();
        float size = Math.min(2f, (aw - 12f) / font.width(shown));
        g.pose().pushMatrix();
        g.pose().translate(ax + aw - 6, keysTop - 22);
        g.pose().scale(size, size);
        g.drawString(font, shown, -font.width(shown), 0, 0xFFFFFFFF, false);
        g.pose().popMatrix();
        String[] keys = {"C", "<", "%", "\u00f7", "7", "8", "9", "\u00d7", "4", "5", "6", "-", "1", "2", "3", "+", "0", ".", "="};
        int wide = aw / 4;
        for (int i = 0; i < keys.length; i++) {
            String key = keys[i];
            // The equals key takes the last two places.
            int w = key.equals("=") ? wide * 2 : wide;
            int color = key.equals("=") ? BLUE : i % 4 == 3 ? 0xFFB8860B : i < 3 ? 0xFF5A5766 : GREY;
            tap(g, ax + i % 4 * wide, keysTop + i / 4 * keyHeight, w - 2, keyHeight - 2, key, color,
                    () -> CALC.press(key.charAt(0)));
        }
    }

    // ---- games ----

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

            @Override
            public void texture(String name, int x, int y, int w, int h, int u, int v, int uw, int vh, int tint) {
                if (w <= 0 || h <= 0) return;
                // Asking for the game's own textures means resource packs change these too.
                g.blit(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("textures/" + name + ".png"),
                        cx + x, cy + y, u, v, w, h, uw, vh, 16, 16, tint);
            }
        });
        g.disableScissor();
        if (game.playing()) tap(g, cx + cw - 16, cy + 1, 15, 12, "II", 0xC0101014, game::pause);
    }

    // ---- input ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x();
        double y = event.y();
        if (Alarms.ringing() == null) {
            switch (part(x, y)) {
                case LOUDER, QUIETER -> {
                    Phone.volume(part(x, y) == Part.LOUDER ? 1 : -1);
                    volumeShown = System.currentTimeMillis();
                    return true;
                }
                case POWER -> {
                    Phone.powerOff(minecraft);
                    onClose();
                    return true;
                }
                case LEFT, RIGHT, TOP, BOTTOM -> {
                    turn();
                    return true;
                }
                default -> {
                }
            }
            if (super.mouseClicked(event, doubleClick)) return true;
        }
        // Later ones are drawn on top, so they win.
        for (int i = taps.size() - 1; i >= 0; i--) {
            Tap tap = taps.get(i);
            if (tap.contains(x, y)) {
                setFocused(null);
                Phone.click(1.5f);
                tap.action().run();
                return true;
            }
        }
        if (app == App.HOME) {
            // Opens when you let go, unless you drag it somewhere else first.
            held = appAt(x, y);
            heldX = x;
            heldY = y;
            dragging = false;
            if (held != null) return true;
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
        if (held != null) {
            App item = held;
            held = null;
            if (dragging) {
                move(item, placeAt(event.x(), event.y()));
                Phone.click(1.2f);
                dragging = false;
            } else if (!Installs.running(item.name())) {
                Phone.click(1.5f);
                open(item);
            }
            return true;
        }
        if (onPage(event.x(), event.y())) Browser.get().sendMouseRelease(bx(event.x()), by(event.y()), event.button());
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (onPage(x, y)) Browser.get().sendMouseMove(bx(x), by(y));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (held != null) {
            if (Math.abs(event.x() - heldX) + Math.abs(event.y() - heldY) > 6) dragging = true;
            return true;
        }
        if (!onPage(event.x(), event.y())) return super.mouseDragged(event, dragX, dragY);
        Browser.get().sendMouseMove(bx(event.x()), by(event.y()));
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (app == App.GALLERY && viewing == null || appList) {
            page -= (int) Math.signum(scrollY);
            return true;
        }
        if (!onPage(x, y)) return false;
        Browser.get().sendMouseWheel(bx(x), by(y), scrollY, 0);
        return true;
    }

    private boolean typingOnPage() {
        return (app == App.BROWSER || app == App.YOUTUBE) && Browser.get() != null && (field == null || !field.isFocused());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // Esc steps back: out of the app first, then out of the phone.
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (app == App.HOME) onClose();
            else open(App.HOME);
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
            if (event.key() == GLFW.GLFW_KEY_P) {
                if (app.game.paused()) app.game.press(Game.Key.OK);
                else app.game.pause();
                return true;
            }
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
        if (BlockPhone.OFFHAND.matches(event)) {
            toOffhand();
            return true;
        }
        if (minecraft.options.keySwapOffhand.matches(event)) {
            if (Alarms.ringing() != null) {
                Alarms.stop();
                return true;
            }
            Phone.putAway(minecraft);
            onClose();
            return true;
        }
        if (BlockPhone.HEADPHONES.matches(event)) {
            Phone.toggleHeadphones(minecraft);
            return true;
        }
        return true;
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
