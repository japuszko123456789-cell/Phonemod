package dev.blockphone.test;

import de.keksuccino.rinku.Rinku;
import com.mojang.blaze3d.platform.InputConstants;
import dev.blockphone.BlockPhone;
import dev.blockphone.Flashlight;
import dev.blockphone.Phone;
import dev.blockphone.Settings;
import dev.blockphone.Shutter;
import dev.blockphone.net.Social;
import dev.blockphone.ui.PhoneScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.minecraft.client.gui.screens.LevelLoadingScreen;

import net.minecraft.client.CameraType;

import java.nio.file.Files;
import java.util.UUID;

@SuppressWarnings("UnstableApiUsage")
public class PhoneTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        for (int i = 0; i < 6000 && !context.computeOnClient(mc -> Rinku.isInitialized()); i++) wait(context, 1);
        check(context.computeOnClient(mc -> Rinku.isInitialized()), "browser never started");
        // Build machines have no graphics card. Tick slowly while loading so the world has time to appear.
        int[] loading = {0};
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!(mc.screen instanceof LevelLoadingScreen)) return;
            sleep(100);
            if (++loading[0] == 600) {
                Thread.getAllStackTraces().forEach((thread, stack) -> {
                    if (!thread.getName().matches("Server thread|Worker.*|Render thread")) return;
                    System.out.println("BLOCKPHONE STACK " + thread.getName() + " " + thread.getState());
                    for (int i = 0; i < Math.min(14, stack.length); i++) System.out.println("BLOCKPHONE   " + stack[i]);
                });
            }
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();

            context.getInput().pressKey(o -> o.keySwapOffhand);
            context.waitTicks(5);
            shot(context, "01-reaching-for-pocket");
            wait(context, 20);
            stage(context, Phone.Stage.LOCKED);
            shot(context, "02-lock-screen");

            context.getInput().pressKey(o -> o.keyAttack);
            wait(context, 30);
            stage(context, Phone.Stage.UNLOCKED);
            check(context.computeOnClient(mc -> mc.screen instanceof PhoneScreen), "did not zoom in");
            shot(context, "03-home-screen");

            open(context, PhoneScreen.App.BROWSER);
            wait(context, 80);
            context.runOnClient(mc -> ((PhoneScreen) mc.screen).go(
                    "data:text/html,<body style='font-size:40px'><input autofocus style='font-size:40px;width:90%'></body>"));
            wait(context, 60);
            context.getInput().typeChars("hello from the phone");
            wait(context, 20);
            shot(context, "04-browser");
            context.setScreen(() -> null);
            wait(context, 5);
            shot(context, "05-browser-in-hands");

            context.getInput().pressKey(o -> o.keyAttack);
            context.waitTicks(3);
            open(context, PhoneScreen.App.HOME);
            open(context, PhoneScreen.App.CAMERA);
            stage(context, Phone.Stage.CAMERA);
            wait(context, 10);
            shot(context, "06-camera");
            context.getInput().pressKey(BlockPhone.FLIP_CAMERA);
            context.getInput().pressKey(InputConstants.getKey("key.keyboard.h"));
            wait(context, 10);
            check(context.computeOnClient(mc -> Phone.headphones()), "H did not turn headphones on");
            shot(context, "07-selfie-with-headphones");
            context.getInput().pressKey(o -> o.keyAttack);
            wait(context, 30);
            check(context.computeOnClient(mc -> Shutter.lastFile() != null && Files.exists(Shutter.lastFile())), "photo not saved");
            context.getInput().pressKey(o -> o.keyUse);
            wait(context, 5);
            stage(context, Phone.Stage.UNLOCKED);

            open(context, PhoneScreen.App.GALLERY);
            wait(context, 10);
            shot(context, "08-gallery");
            open(context, PhoneScreen.App.SETTINGS);
            wait(context, 5);
            shot(context, "09-settings");
            open(context, PhoneScreen.App.TORCH);
            context.runOnClient(mc -> Flashlight.toggle());
            context.setScreen(() -> null);
            context.runOnClient(mc -> {
                mc.player.setXRot(60);
            });
            world.getServer().runCommand("time set midnight");
            wait(context, 40);
            shot(context, "10-flashlight-at-night");

            // Third person: arms up, holding the phone.
            context.runOnClient(mc -> {
                mc.player.setXRot(10);
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            });
            world.getServer().runCommand("time set noon");
            wait(context, 20);
            shot(context, "11-third-person");
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

            // Messages and calls, against the pretend second player.
            context.runOnClient(mc -> Settings.setRelay("ws://127.0.0.1:8787/?key=test"));
            for (int i = 0; i < 200 && context.computeOnClient(mc -> Social.peers().isEmpty()); i++) wait(context, 1);
            check(context.computeOnClient(mc -> Social.peers().containsValue("TestBot")), "relay: nobody there");
            UUID bot = context.computeOnClient(mc -> Social.peers().keySet().iterator().next());
            context.getInput().pressKey(o -> o.keyAttack);
            context.waitTicks(3);
            open(context, PhoneScreen.App.MESSAGES);
            context.runOnClient(mc -> ((PhoneScreen) mc.screen).openChat(bot));
            context.waitTicks(3);
            context.getInput().typeChars("call me");
            context.getInput().pressKey(257); // Enter
            for (int i = 0; i < 200 && context.computeOnClient(mc -> Social.call()) != Social.Call.RINGING; i++) wait(context, 1);
            check(context.computeOnClient(mc -> Social.chat(bot).size() >= 2), "no reply to the message");
            System.out.println("BLOCKPHONE message round trip worked");
            shot(context, "12-incoming-call");
            context.runOnClient(mc -> Social.accept());
            wait(context, 40);
            check(context.computeOnClient(mc -> Social.call()) == Social.Call.TALKING, "call did not connect");
            shot(context, "13-talking");
            context.runOnClient(mc -> Social.hangUp());
            System.out.println("BLOCKPHONE call worked");
            open(context, PhoneScreen.App.HOME);
            shot(context, "14-home-again");
            context.setScreen(() -> null);

            context.getInput().pressKey(o -> o.keySwapOffhand);
            wait(context, 30);
            stage(context, Phone.Stage.AWAY);
            shot(context, "11-away");
        }
        System.out.println("BLOCKPHONE TEST PASSED");
    }

    private static void stage(ClientGameTestContext context, Phone.Stage expected) {
        Phone.Stage now = context.computeOnClient(mc -> Phone.stage());
        check(now == expected, "expected " + expected + " but was " + now);
        System.out.println("BLOCKPHONE reached " + expected);
    }

    private static void open(ClientGameTestContext context, PhoneScreen.App app) {
        context.runOnClient(mc -> ((PhoneScreen) mc.screen).open(app));
        context.waitTicks(3);
        System.out.println("BLOCKPHONE opened " + app);
    }

    private static void shot(ClientGameTestContext context, String name) {
        context.takeScreenshot(name);
    }

    /** Lets both real time and game ticks pass, since web pages load in real time. */
    private static void wait(ClientGameTestContext context, int ticks) {
        for (int i = 0; i < ticks; i++) {
            sleep(50);
            context.waitTick();
        }
    }

    private static void sleep(int millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    private static void check(boolean ok, String error) {
        if (!ok) throw new AssertionError(error);
    }
}
