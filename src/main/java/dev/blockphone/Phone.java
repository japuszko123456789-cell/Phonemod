package dev.blockphone;

import de.keksuccino.rinku.Rinku;
import de.keksuccino.rinku.RinkuBrowser;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Everything about the phone lives on the client. The server never hears about it. */
public final class Phone {
    public enum Holding { AWAY, OFF_HAND, MAIN_HAND }

    public static final String HOME = "https://www.google.com";
    /** Height of the toolbar above the page in fullscreen, in GUI pixels. */
    public static final int BAR = 24;

    private static Holding holding = Holding.AWAY;
    private static RinkuBrowser browser;
    private static int slotWhenInMainHand;
    private static int width = 1280;
    private static int height = 672;

    private Phone() {}

    public static Holding holding() { return holding; }
    public static RinkuBrowser browser() { return browser; }
    public static float aspect() { return width / (float) height; }

    public static boolean isIn(InteractionHand hand) {
        return holding == (hand == InteractionHand.MAIN_HAND ? Holding.MAIN_HAND : Holding.OFF_HAND);
    }

    /** The F key: away -> off hand -> main hand -> away. */
    public static void cycle(Minecraft mc) {
        if (mc.player == null) return;
        switch (holding) {
            case AWAY -> {
                holding = Holding.OFF_HAND;
                ensureBrowser(mc);
                media(true);
                message(mc, "Phone in off hand. Right-click to open it.");
            }
            case OFF_HAND -> {
                holding = Holding.MAIN_HAND;
                slotWhenInMainHand = mc.player.getInventory().getSelectedSlot();
                message(mc, "Phone in your hand. Right-click to open it.");
            }
            case MAIN_HAND -> {
                holding = Holding.AWAY;
                media(false);
                message(mc, "Phone put away.");
            }
        }
    }

    public static void open(Minecraft mc) {
        if (!ensureBrowser(mc)) {
            message(mc, "The browser is still starting up. Try again in a moment.");
            return;
        }
        mc.setScreen(new PhoneScreen());
    }

    static void tick(Minecraft mc) {
        if (mc.player == null) return;
        // Scrolling to another slot moves the phone back to the off hand.
        if (holding == Holding.MAIN_HAND && mc.player.getInventory().getSelectedSlot() != slotWhenInMainHand) {
            holding = Holding.OFF_HAND;
        }
        if (holding != Holding.AWAY && browser == null) ensureBrowser(mc);
    }

    static boolean ensureBrowser(Minecraft mc) {
        if (!Rinku.isInitialized()) return false;
        if (browser == null) {
            browser = Rinku.createBrowser(HOME, false);
            browser.useBrowserControls(true);
            width = 0;
        }
        fitToWindow(mc);
        return true;
    }

    static void fitToWindow(Minecraft mc) {
        if (browser == null) return;
        double scale = mc.getWindow().getGuiScale();
        int w = Math.max(1, (int) (mc.getWindow().getGuiScaledWidth() * scale));
        int h = Math.max(1, (int) ((mc.getWindow().getGuiScaledHeight() - BAR) * scale));
        if (w != width || h != height) {
            width = w;
            height = h;
            browser.resize(w, h);
        }
    }

    /** Turns what was typed in the address bar into a web address or a Google search. */
    public static String toUrl(String input) {
        String text = input.trim();
        if (text.matches("^(?i)(https?|data|about):.*")) return text;
        if (!text.contains(" ") && text.matches("^[^/]+\\.[a-zA-Z]{2,}(/.*)?$")) return "https://" + text;
        return "https://www.google.com/search?q=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    /** Pauses videos when the phone is put away, and resumes only those. */
    private static void media(boolean resume) {
        if (browser == null) return;
        String js = resume
                ? "document.querySelectorAll('video,audio').forEach(e=>{if(e.dataset.bp){delete e.dataset.bp;e.play();}})"
                : "document.querySelectorAll('video,audio').forEach(e=>{if(!e.paused){e.dataset.bp='1';e.pause();}})";
        browser.executeJavaScript(js, browser.getURL(), 0);
    }

    private static void message(Minecraft mc, String text) {
        mc.player.displayClientMessage(Component.literal(text), true);
    }

    static void reset() {
        holding = Holding.AWAY;
        if (browser != null) {
            browser.close();
            browser = null;
        }
    }
}
