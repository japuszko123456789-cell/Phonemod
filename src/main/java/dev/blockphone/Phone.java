package dev.blockphone;

import de.keksuccino.rinku.Rinku;
import de.keksuccino.rinku.RinkuBrowser;
import dev.blockphone.app.Apps;
import dev.blockphone.app.PhoneApp;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

/** The phone's state. Everything lives on the client; the server never hears about it. */
public final class Phone {
    public enum Holding { AWAY, OFF_HAND, MAIN_HAND }

    public static final String HOME = "https://www.google.com";
    /** Height of the toolbar above the page in fullscreen, in GUI pixels. */
    public static final int BAR = 24;

    private static Holding holding = Holding.AWAY;
    private static PhoneApp app = Apps.BROWSER;
    private static boolean portrait;
    private static boolean headphones;
    private static RinkuBrowser browser;
    private static int slotWhenInMainHand;
    private static int pageWidth;
    private static int pageHeight;

    private Phone() {}

    public static Holding holding() { return holding; }
    public static PhoneApp app() { return app; }
    public static boolean portrait() { return portrait; }
    public static boolean headphones() { return headphones; }
    public static RinkuBrowser browser() { return browser; }

    /** Width divided by height of the phone's screen. */
    public static float aspect() {
        if (portrait) return 9f / 16f;
        var window = Minecraft.getInstance().getWindow();
        float height = Math.max(1, window.getGuiScaledHeight() - BAR);
        return Math.max(1f, window.getGuiScaledWidth() / height);
    }

    public static boolean isIn(InteractionHand hand) {
        return holding == (hand == InteractionHand.MAIN_HAND ? Holding.MAIN_HAND : Holding.OFF_HAND);
    }

    public static void get(Minecraft mc) {
        holding = Holding.OFF_HAND;
        ensureBrowser(mc);
        media(true);
        message(mc, "You got your phone. Press F for actions.");
    }

    public static void switchHand(Minecraft mc) {
        if (holding == Holding.OFF_HAND) {
            holding = Holding.MAIN_HAND;
            slotWhenInMainHand = mc.player.getInventory().getSelectedSlot();
        } else if (holding == Holding.MAIN_HAND) {
            holding = Holding.OFF_HAND;
        }
    }

    public static void putAway(Minecraft mc) {
        holding = Holding.AWAY;
        if (!headphones) media(false);
        message(mc, headphones ? "Phone put away. Still playing in your headphones." : "Phone put away.");
    }

    public static void rotate(Minecraft mc) {
        portrait = !portrait;
        fitToWindow(mc);
    }

    public static void toggleHeadphones(Minecraft mc) {
        headphones = !headphones;
        message(mc, headphones ? "Headphones on. Audio keeps playing when the phone is away." : "Headphones off.");
    }

    public static void select(PhoneApp next) {
        app = next;
    }

    public static void open(Minecraft mc) {
        app.openFullscreen(mc);
    }

    static void tick(Minecraft mc) {
        if (mc.player == null) return;
        // Scrolling to another slot moves the phone back to the off hand.
        if (holding == Holding.MAIN_HAND && mc.player.getInventory().getSelectedSlot() != slotWhenInMainHand) {
            holding = Holding.OFF_HAND;
        }
        if (holding != Holding.AWAY) {
            if (browser == null) ensureBrowser(mc);
            else fitToWindow(mc);
        }
    }

    public static boolean ensureBrowser(Minecraft mc) {
        if (!Rinku.isInitialized()) return false;
        if (browser == null) {
            browser = Rinku.createBrowser(HOME, false);
            browser.useBrowserControls(true);
            pageWidth = 0;
        }
        fitToWindow(mc);
        return true;
    }

    public static int pageWidth() { return pageWidth; }
    public static int pageHeight() { return pageHeight; }

    public static void fitToWindow(Minecraft mc) {
        if (browser == null) return;
        double scale = mc.getWindow().getGuiScale();
        int h = Math.max(1, (int) ((mc.getWindow().getGuiScaledHeight() - BAR) * scale));
        int w = portrait ? Math.max(1, h * 9 / 16) : Math.max(1, (int) (mc.getWindow().getGuiScaledWidth() * scale));
        if (w != pageWidth || h != pageHeight) {
            pageWidth = w;
            pageHeight = h;
            browser.resize(w, h);
        }
    }

    /** Pauses videos when the phone is put away, and resumes only those. */
    private static void media(boolean resume) {
        js(resume
                ? "document.querySelectorAll('video,audio').forEach(e=>{if(e.dataset.bp){delete e.dataset.bp;e.play();}})"
                : "document.querySelectorAll('video,audio').forEach(e=>{if(!e.paused){e.dataset.bp='1';e.pause();}})");
    }

    public static void js(String code) {
        if (browser != null) browser.executeJavaScript(code, browser.getURL(), 0);
    }

    public static void message(Minecraft mc, String text) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), true);
    }

    static void reset() {
        holding = Holding.AWAY;
        headphones = false;
        portrait = false;
        app = Apps.BROWSER;
        if (browser != null) {
            browser.close();
            browser = null;
        }
    }
}
