package dev.blockphone;

import dev.blockphone.ui.PhoneScreen;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** What the phone is doing. Everything lives on the client. */
public final class Phone {
    public enum Stage { AWAY, LOCKED, UNLOCKED, CAMERA }

    /** Ticks to pull the phone out of your pocket. */
    public static final int DRAW = 14;
    private static final int UNLOCK = 16;

    private static Stage stage = Stage.AWAY;
    private static int draw;
    private static int previousDraw;
    private static int unlocking;
    private static int slot;
    private static boolean headphones;
    private static boolean selfie;
    private static boolean sideways;
    /** Held in one hand, so the other is free for the game. */
    private static boolean offhand;
    private static int soundWait;

    private Phone() {}

    public static Stage stage() { return stage; }
    public static boolean out() { return stage != Stage.AWAY; }
    public static boolean headphones() { return headphones; }
    public static boolean selfie() { return selfie; }
    public static boolean sideways() { return sideways; }
    public static boolean offhand() { return offhand; }
    /** True when the phone takes both hands, so you cannot do anything else. */
    public static boolean busy() { return out() && !offhand; }
    /** In one hand with a web page up, the jump key swipes the page. */
    public static boolean swiping() { return out() && offhand && Browser.showing(); }

    public static void switchHands(Minecraft mc) {
        if (!out() || stage == Stage.CAMERA) return;
        offhand = !offhand;
        unlocking = 0;
        stage = Stage.UNLOCKED;
        slot = mc.player.getInventory().getSelectedSlot();
        String zoom = BlockPhone.ZOOM.getTranslatedKeyMessage().getString();
        String hands = BlockPhone.OFFHAND.getTranslatedKeyMessage().getString();
        String jump = mc.options.keyJump.getTranslatedKeyMessage().getString();
        message(mc, offhand ? "[" + jump + "] Swipe   [" + zoom + "] Zoom in   [" + hands + "] Both hands" : "Both hands");
        click(1.3f);
    }
    public static void turn() { sideways = !sideways; }

    /** The long button on the side. */
    public static void volume(int step) {
        Settings.setVolume(Settings.volume() + step);
        Browser.applyVolume();
        click(1.0f + Settings.volume() / 10f);
    }

    /** The short button: everything stops and the phone goes back in your pocket. */
    public static void powerOff(Minecraft mc) {
        headphones = false;
        putAway(mc);
        click(0.8f);
    }

    /** 0 is in the pocket, 1 is fully in your hands. */
    public static float drawn(float partialTick) {
        return (previousDraw + (draw - previousDraw) * partialTick) / DRAW;
    }

    /** Goes 0 to 1 while your thumb taps the screen. */
    public static float tap() {
        return unlocking > UNLOCK - 8 ? (UNLOCK - unlocking) / 8f : 0;
    }

    public static void take(Minecraft mc) {
        stage = Stage.LOCKED;
        slot = mc.player.getInventory().getSelectedSlot();
        offhand = false;
        Browser.ensure(mc);
    }

    public static void putAway(Minecraft mc) {
        if (stage == Stage.CAMERA) leaveCamera(mc);
        stage = Stage.AWAY;
        unlocking = 0;
        if (!headphones) Browser.stop();
    }

    public static void unlock() {
        if (stage == Stage.LOCKED && unlocking == 0) {
            unlocking = UNLOCK;
            click(1.6f);
        }
    }

    public static void zoom(Minecraft mc) {
        if (stage == Stage.UNLOCKED) mc.setScreen(new PhoneScreen());
    }

    public static void toggleHeadphones(Minecraft mc) {
        headphones = !headphones;
        if (!headphones && !out()) Browser.stop();
        message(mc, headphones ? "Headphones on" : "Headphones off");
        click(headphones ? 1.4f : 1.0f);
    }

    public static void openCamera(Minecraft mc) {
        stage = Stage.CAMERA;
        offhand = false;
        selfie = false;
        mc.setScreen(null);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
    }

    public static void flipCamera(Minecraft mc) {
        selfie = !selfie;
        mc.options.setCameraType(selfie ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
    }

    public static void closeCamera(Minecraft mc) {
        leaveCamera(mc);
        stage = Stage.UNLOCKED;
        zoom(mc);
    }

    private static void leaveCamera(Minecraft mc) {
        selfie = false;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
    }

    /** Keeps your hotbar still while both hands hold the phone. In the camera, the wheel zooms instead. */
    static void startTick(Minecraft mc) {
        if (mc.player == null || !busy()) return;
        int now = mc.player.getInventory().getSelectedSlot();
        if (now == slot) return;
        if (stage == Stage.CAMERA) {
            int step = Math.floorMod(now - slot + 4, 9) - 4;
            Shutter.distance = Math.max(0.8f, Math.min(4f, Shutter.distance + step * 0.25f));
        }
        mc.player.getInventory().setSelectedSlot(slot);
    }

    static void tick(Minecraft mc) {
        Alarms.tick(mc);
        if (mc.player == null) return;
        Installs.tick(mc);
        if (out() && !mc.player.isAlive()) putAway(mc);
        previousDraw = draw;
        if (out() && draw < DRAW) draw++;
        if (!out() && draw > 0) draw--;
        if (unlocking > 0) {
            unlocking--;
            if (unlocking == UNLOCK - 6 && stage == Stage.LOCKED) stage = Stage.UNLOCKED;
            if (unlocking == 0 && mc.screen == null) zoom(mc);
        }
        if (out()) Browser.ensure(mc);
        // Out of the zoomed view, the page takes the shape of the phone in your hand.
        if (out() && mc.screen == null && Browser.showing()) {
            Browser.resize(sideways ? 960 : 540, sideways ? 540 : 960);
        }
        if (++soundWait >= 20) {
            soundWait = 0;
            Browser.applyVolume();
        }
    }

    public static void click(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
    }

    public static void message(Minecraft mc, String text) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), true);
    }

    /** The Minecraft time of day, as a clock. */
    public static String time() {
        var level = Minecraft.getInstance().level;
        if (level == null) return "--:--";
        long t = (level.getDayTime() + 6000) % 24000;
        return String.format("%02d:%02d", t / 1000, t % 1000 * 60 / 1000);
    }

    public static long day() {
        var level = Minecraft.getInstance().level;
        return level == null ? 1 : level.getDayTime() / 24000 + 1;
    }

    static void reset() {
        stage = Stage.AWAY;
        draw = previousDraw = unlocking = 0;
        headphones = false;
        selfie = false;
        sideways = false;
        offhand = false;
        Alarms.stop();
        Flashlight.off();
        Browser.stop();
    }
}
