package dev.blockphone.ui;

import de.keksuccino.rinku.RinkuBrowser;
import dev.blockphone.Browser;
import dev.blockphone.BlockPhone;
import dev.blockphone.Flashlight;
import dev.blockphone.Phone;
import dev.blockphone.Photos;
import dev.blockphone.Settings;
import dev.blockphone.Wallpapers;
import dev.blockphone.net.Social;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Zoomed into the phone: you cannot move, and the mouse works the screen. */
public class PhoneScreen extends Screen {
    public enum App {
        BROWSER("Browser"), CAMERA("Camera"), GALLERY("Gallery"), YOUTUBE("YouTube"),
        MESSAGES("Messages"), CALLS("Phone"), TORCH("Torch"), SETTINGS("Settings"), HOME("Home");

        private final String label;

        App(String label) {
            this.label = label;
        }

        public net.minecraft.resources.Identifier texture() {
            String file = switch (this) {
                case CALLS -> "phone";
                default -> name().toLowerCase();
            };
            return net.minecraft.resources.Identifier.fromNamespaceAndPath("blockphone", "textures/icon/" + file + ".png");
        }
    }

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
    private UUID chatWith;

    // The phone, and the space for the app inside it, in GUI pixels.
    private int px, py, pw, ph;
    private int cx, cy, cw, ch;

    public PhoneScreen() {
        super(Component.literal("Phone"));
    }

    public static List<App> apps() {
        return List.of(App.BROWSER, App.CAMERA, App.GALLERY, App.YOUTUBE, App.MESSAGES, App.CALLS, App.TORCH, App.SETTINGS);
    }

    public void open(App next) {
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
        chatWith = null;
        page = 0;
        Browser.setShowing(next == App.BROWSER);
        rebuild();
    }

    public void openChat(UUID id) {
        open(App.MESSAGES);
        chatWith = id;
        Social.read(id);
        rebuild();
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
        String typed = field != null ? field.getValue() : "";
        field = null;
        onEnter = null;
        switch (app) {
            case BROWSER -> {
                if (Browser.ensure(minecraft)) {
                    input(cy, "Search or web address", this::go);
                    field.setValue(Browser.get().getURL());
                    field.moveCursorToStart(false);
                    fitBrowser();
                    Browser.get().setFocus(true);
                }
            }
            case MESSAGES -> {
                if (chatWith != null) {
                    input(cy + ch - 16, "Message", text -> {
                        Social.send(chatWith, text);
                        field.setValue("");
                    });
                    field.setValue(typed);
                    setFocused(field);
                }
            }
            case SETTINGS -> {
                input(cy + 88, "Paste relay link, press Enter", link -> {
                    Settings.setRelay(link);
                    Phone.message(minecraft, "Relay link saved");
                    setFocused(null);
                });
                field.setValue(Settings.relay());
                field.moveCursorToStart(false);
            }
            default -> {
            }
        }
    }

    private void input(int y, String hint, Consumer<String> enter) {
        round(null, 0, 0, 0, 0, 0);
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
        // A ringing phone jumps to the call.
        if (Social.call() == Social.Call.RINGING && app != App.CALLS) open(App.CALLS);
        if (app == App.MESSAGES && chatWith != null) Social.read(chatWith);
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
            case MESSAGES -> messages(g);
            case CALLS -> calls(g);
            case TORCH -> torch(g);
            case SETTINGS -> settings(g);
            default -> {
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
        // Signal bars show the relay; the battery is just for looks.
        boolean online = Social.status().equals("Online");
        for (int i = 0; i < 3; i++) {
            g.fill(px + pw - 34 + i * 3, py + 14 - i * 3, px + pw - 32 + i * 3, py + 16, online ? 0xFFFFFFFF : 0xFF66636E);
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
        int index = 0;
        for (App item : apps()) {
            int x = cx + index % 4 * cell + (cell - 28) / 2;
            int y = cy + 38 + index / 4 * 50;
            index++;
            int grow = mouseX >= x && mouseX < x + 28 && mouseY >= y && mouseY < y + 28 ? 2 : 0;
            g.blit(RenderPipelines.GUI_TEXTURED, item.texture(), x - grow, y - grow, 0, 0,
                    28 + grow * 2, 28 + grow * 2, 24, 24, 24, 24);
            g.pose().pushMatrix();
            g.pose().translate(x + 14, y + 32);
            g.pose().scale(0.8f, 0.8f);
            g.drawCenteredString(font, item.label, 0, 0, 0xFFFFFFFF);
            g.pose().popMatrix();
            int badge = item == App.MESSAGES ? Social.unread() : 0;
            if (badge > 0) {
                round(g, x + 20, y - 4, 12, 12, RED);
                g.drawCenteredString(font, String.valueOf(Math.min(badge, 9)), x + 26, y - 2, 0xFFFFFFFF);
            }
            taps.add(new Tap(x, y, 28, 36, item.label, 0, () -> open(item)));
        }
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

    /** One row per player who can be reached. */
    private void contacts(GuiGraphics g, boolean calling) {
        g.drawString(font, Social.status(), cx + 4, cy + 16, 0xFFA0A0AA, false);
        int y = cy + 30;
        if (Social.peers().isEmpty()) {
            g.drawCenteredString(font, "Nobody else is online", cx + cw / 2, cy + ch / 2, 0xFFA0A0AA);
        }
        for (Map.Entry<UUID, String> peer : Social.peers().entrySet()) {
            if (y > cy + ch - 24) break;
            UUID id = peer.getKey();
            round(g, cx, y, cw, 22, GREY);
            round(g, cx + 3, y + 3, 16, 16, BLUE);
            g.drawCenteredString(font, peer.getValue().substring(0, 1).toUpperCase(), cx + 11, y + 7, 0xFFFFFFFF);
            g.drawString(font, peer.getValue(), cx + 24, y + 7, 0xFFFFFFFF, false);
            if (calling) {
                tap(g, cx + cw - 38, y + 3, 34, 16, "Call", GREEN, () -> Social.startCall(id));
            } else {
                int unread = Social.unread(id);
                if (unread > 0) g.drawString(font, unread + " new", cx + cw - 34, y + 7, 0xFF7CF08A, false);
                taps.add(new Tap(cx, y, cw, 22, peer.getValue(), 0, () -> openChat(id)));
            }
            y += 25;
        }
    }

    private void messages(GuiGraphics g) {
        if (chatWith == null) {
            title(g, "Messages");
            contacts(g, false);
            return;
        }
        tap(g, cx, cy, 20, 14, "<", GREY, () -> open(App.MESSAGES));
        title(g, "     " + Social.peers().getOrDefault(chatWith, "(offline)"));
        round(g, cx, cy + ch - 16, cw, 16, GREY);
        // Newest at the bottom, working upwards.
        List<Social.Line> lines = Social.chat(chatWith);
        int y = cy + ch - 20;
        for (int i = lines.size() - 1; i >= 0; i--) {
            Social.Line line = lines.get(i);
            List<FormattedCharSequence> rows = font.split(Component.literal(line.text()), cw * 3 / 4);
            int wide = rows.stream().mapToInt(font::width).max().orElse(0) + 10;
            y -= rows.size() * 10 + 6;
            if (y < cy + 18) break;
            int x = line.mine() ? cx + cw - wide : cx;
            round(g, x, y, wide, rows.size() * 10 + 4, line.mine() ? BLUE : GREY);
            for (int r = 0; r < rows.size(); r++) g.drawString(font, rows.get(r), x + 5, y + 3 + r * 10, 0xFFFFFFFF, false);
        }
    }

    private void calls(GuiGraphics g) {
        Social.Call call = Social.call();
        if (call == Social.Call.NONE) {
            title(g, "Phone");
            contacts(g, true);
            return;
        }
        int mid = cx + cw / 2;
        round(g, mid - 22, cy + 24, 44, 44, BLUE);
        String name = Social.callName();
        g.drawCenteredString(font, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(), mid, cy + 42, 0xFFFFFFFF);
        g.drawCenteredString(font, name, mid, cy + 76, 0xFFFFFFFF);
        String state = switch (call) {
            case CALLING -> "Calling...";
            case RINGING -> "Incoming call";
            default -> String.format("%d:%02d", Social.seconds() / 60, Social.seconds() % 60);
        };
        g.drawCenteredString(font, state, mid, cy + 90, 0xFFA0A0AA);
        if (call == Social.Call.RINGING) {
            tap(g, mid - 62, cy + ch - 34, 58, 24, "Answer", GREEN, Social::accept);
            tap(g, mid + 4, cy + ch - 34, 58, 24, "Decline", RED, Social::hangUp);
        } else {
            if (call == Social.Call.TALKING) {
                tap(g, mid - 35, cy + ch - 60, 70, 20, Social.muted() ? "Unmute" : "Mute", GREY, Social::toggleMute);
            }
            tap(g, mid - 35, cy + ch - 34, 70, 24, "Hang up", RED, Social::hangUp);
        }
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
        g.drawString(font, "Messages and calls", cx + 4, cy + 68, 0xFFFFFFFF, false);
        g.drawString(font, Social.status(), cx + 4, cy + 78, 0xFFA0A0AA, false);
        round(g, cx, cy + 88, cw, 16, GREY);
        String key = BlockPhone.HEADPHONES.getTranslatedKeyMessage().getString();
        g.drawString(font, "Headphones key: " + key, cx + 4, cy + 112, 0xFFA0A0AA, false);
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
