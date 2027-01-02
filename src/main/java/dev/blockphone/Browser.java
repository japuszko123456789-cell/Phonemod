package dev.blockphone;

import de.keksuccino.rinku.Rinku;
import de.keksuccino.rinku.RinkuBrowser;
import net.minecraft.client.Minecraft;
import org.cef.CefSettings;
import org.cef.browser.CefBrowser;
import org.cef.handler.CefDisplayHandlerAdapter;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

/** The web browser behind the phone, including saving pictures to the gallery. */
public final class Browser {
    public static final String HOME = "https://www.google.com";
    private static final int LIMIT = 15_000_000;

    private static RinkuBrowser browser;
    private static boolean listening;
    private static int width;
    private static int height;
    /** Only a message carrying this one-time code counts, so web pages cannot add pictures by themselves. */
    private static String waitingFor;

    private Browser() {}

    private static boolean showing;

    /** True while the browser app is the one open on the phone. */
    public static boolean showing() { return showing; }
    public static void setShowing(boolean value) { showing = value; }

    public static RinkuBrowser get() { return browser; }
    public static int width() { return width; }
    public static int height() { return height; }

    public static boolean ensure(Minecraft mc) {
        if (browser != null) return true;
        if (!Rinku.isInitialized()) return false;
        if (!listening) {
            listening = true;
            Rinku.getClient().addDisplayHandler(new CefDisplayHandlerAdapter() {
                @Override
                public boolean onConsoleMessage(CefBrowser from, CefSettings.LogSeverity level, String message,
                                                String source, int line) {
                    if (!message.startsWith("BLOCKPHONE-PICTURE:")) return false;
                    mc.execute(() -> received(mc, message));
                    return true;
                }
            });
        }
        browser = Rinku.createBrowser(HOME, false);
        browser.useBrowserControls(true);
        width = height = 0;
        resize(540, 960);
        return true;
    }

    public static void resize(int w, int h) {
        if (browser == null || w < 1 || h < 1 || (w == width && h == height)) return;
        width = w;
        height = h;
        browser.resize(w, h);
    }

    public static void js(String code) {
        if (browser != null) browser.executeJavaScript(code, browser.getURL(), 0);
    }

    public static final String TUBE = "https://m.youtube.com/?app=m&persist_app=1";
    /** Whose page is loaded: "site" for the browser, "tube" for the YouTube app. */
    private static String mode = "";

    /** Opens the browser or YouTube where you left it. */
    public static void show(boolean tube) {
        if (browser == null) return;
        String want = tube ? "tube" : "site";
        String url = browser.getURL();
        if (mode.equals(want) && url != null && url.startsWith("http")) return;
        remember();
        mode = want;
        browser.loadURL(Settings.get(want, tube ? TUBE : HOME));
    }

    private static void remember() {
        String url = browser == null ? null : browser.getURL();
        if (url == null || !url.startsWith("http") || mode.isEmpty()) return;
        if (mode.equals("site") || url.contains("youtube.com")) Settings.put(mode, url);
    }

    /** Closes the page, so nothing keeps playing, but remembers where you were. */
    public static void stop() {
        showing = false;
        if (browser == null || mode.isEmpty()) return;
        remember();
        mode = "";
        js("document.querySelectorAll('video,audio').forEach(e=>e.pause())");
        browser.loadURL("about:blank");
    }

    /** Moves the page on by one screen, which is the next video on sites like TikTok and Shorts. */
    public static void swipe() {
        js("(()=>{const h=innerHeight;let e=document.elementFromPoint(innerWidth/2,h/2);"
                + "while(e&&!(e.scrollHeight>e.clientHeight+20&&/(auto|scroll)/.test(getComputedStyle(e).overflowY)))e=e.parentElement;"
                + "const t=e||document.scrollingElement,was=t.scrollTop;"
                + "t.scrollBy({top:e?t.clientHeight:h,behavior:'instant'});"
                // Pages that do not scroll usually move on with the down arrow.
                + "if(t.scrollTop===was)(document.activeElement||document.body).dispatchEvent(new KeyboardEvent('keydown',"
                + "{key:'ArrowDown',code:'ArrowDown',keyCode:40,which:40,bubbles:true}));})()");
    }

    /** The phone's volume, from 0 to 10. Sites like to reset it, so this is repeated. */
    static void applyVolume() {
        js("document.querySelectorAll('video,audio').forEach(e=>e.volume=" + Settings.volume() / 10.0 + ")");
    }
    public static String toUrl(String input) {
        String text = input.trim();
        if (text.matches("^(?i)(https?|data|about):.*")) return text;
        if (!text.contains(" ") && text.matches("^[^/]+\\.[a-zA-Z]{2,}(/.*)?$")) return "https://" + text;
        return "https://www.google.com/search?q=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    /** Saves the picture at this point of the page (in browser pixels). */
    public static void savePicture(int x, int y) {
        waitingFor = "BLOCKPHONE-PICTURE:" + UUID.randomUUID() + ":";
        js("(()=>{const tag='" + waitingFor + "';"
                + "const e=document.elementFromPoint(" + x + "/devicePixelRatio," + y + "/devicePixelRatio);"
                + "const i=e&&(e.tagName==='IMG'?e:(e.closest('a,figure,picture,div')||e).querySelector('img'));"
                + "if(!i){console.log(tag+'none');return;}"
                + "try{const c=document.createElement('canvas');c.width=i.naturalWidth;c.height=i.naturalHeight;"
                + "c.getContext('2d').drawImage(i,0,0);console.log(tag+c.toDataURL('image/png'));}"
                + "catch(_){console.log(tag+(i.currentSrc||i.src));}})()");
    }

    private static void received(Minecraft mc, String message) {
        if (waitingFor == null || !message.startsWith(waitingFor)) return;
        String address = message.substring(waitingFor.length());
        waitingFor = null;
        if (address.equals("none") || address.length() > LIMIT) {
            Phone.message(mc, "No picture there to save");
            return;
        }
        Path file = Photos.newFile(mc, "phone_dl_");
        Thread thread = new Thread(() -> {
            String result;
            try {
                BufferedImage picture = ImageIO.read(new ByteArrayInputStream(bytes(address)));
                if (picture == null) {
                    result = "That picture type is not supported (try a PNG or JPG)";
                } else {
                    Files.createDirectories(file.getParent());
                    ImageIO.write(picture, "png", file.toFile());
                    result = "Picture saved to your gallery";
                }
            } catch (Exception e) {
                result = "Could not save that picture";
            }
            String text = result;
            mc.execute(() -> Phone.message(mc, text));
        }, "Block Phone download");
        thread.setDaemon(true);
        thread.start();
    }

    private static byte[] bytes(String address) throws Exception {
        if (address.startsWith("data:image/")) {
            return Base64.getDecoder().decode(address.substring(address.indexOf(',') + 1));
        }
        URI uri = URI.create(address);
        if (!"https".equals(uri.getScheme()) && !"http".equals(uri.getScheme())) throw new IllegalArgumentException();
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(10)).build();
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20))
                .header("User-Agent", "Mozilla/5.0 BlockPhone").build();
        try (InputStream body = client.send(request, HttpResponse.BodyHandlers.ofInputStream()).body()) {
            byte[] data = body.readNBytes(LIMIT);
            if (data.length >= LIMIT) throw new IllegalStateException("too big");
            return data;
        }
    }

}
