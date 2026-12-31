package dev.blockphone.app;

import de.keksuccino.rinku.RinkuBrowser;
import dev.blockphone.Phone;
import dev.blockphone.ui.BrowserScreen;
import dev.blockphone.ui.RadialScreen.Action;
import dev.blockphone.ui.SearchScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;

public class BrowserApp implements PhoneApp {
    @Override
    public String name() {
        return "Browser";
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.COMPASS);
    }

    @Override
    public List<Action> controls(Minecraft mc) {
        return List.of(
                Action.of("Search", Items.SPYGLASS, () -> mc.setScreen(new SearchScreen())),
                Action.of("Play / pause", Items.NOTE_BLOCK, () -> Phone.js(
                        "(()=>{const v=document.querySelector('video,audio');if(v){v.paused?v.play():v.pause()}})()")),
                Action.repeat("Skip 10s", Items.CLOCK, () -> Phone.js(
                        "(()=>{const v=document.querySelector('video,audio');if(v)v.currentTime+=10})()")),
                Action.repeat("Scroll down", Items.ARROW, () -> Phone.js("window.scrollBy(0,innerHeight*0.7)")),
                Action.repeat("Scroll up", Items.FEATHER, () -> Phone.js("window.scrollBy(0,-innerHeight*0.7)")),
                Action.of("Back", Items.ENDER_PEARL, () -> with(RinkuBrowser::goBack)),
                Action.of("YouTube", Items.REDSTONE_BLOCK, () -> with(b -> b.loadURL("https://www.youtube.com"))));
    }

    private static void with(Consumer<RinkuBrowser> action) {
        if (Phone.browser() != null) action.accept(Phone.browser());
    }

    @Override
    public void openFullscreen(Minecraft mc) {
        if (!Phone.ensureBrowser(mc)) {
            Phone.message(mc, "The browser is still starting up. Try again in a moment.");
            return;
        }
        mc.setScreen(new BrowserScreen());
    }

    @Override
    public View view() {
        RinkuBrowser browser = Phone.browser();
        if (browser == null || !browser.isTextureReady()) return null;
        return new View(browser.getTextureIdentifier(), 0, 0, 1, 1);
    }

    /** Turns typed text into a web address or a Google search. */
    public static String toUrl(String input) {
        String text = input.trim();
        if (text.matches("^(?i)(https?|data|about):.*")) return text;
        if (!text.contains(" ") && text.matches("^[^/]+\\.[a-zA-Z]{2,}(/.*)?$")) return "https://" + text;
        return "https://www.google.com/search?q=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
