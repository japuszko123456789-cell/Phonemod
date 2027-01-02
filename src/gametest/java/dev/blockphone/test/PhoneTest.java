package dev.blockphone.test;

import de.keksuccino.rinku.Rinku;
import com.mojang.blaze3d.platform.InputConstants;
import dev.blockphone.Alarms;
import dev.blockphone.BlockPhone;
import dev.blockphone.Browser;
import dev.blockphone.Installs;
import dev.blockphone.Flashlight;
import dev.blockphone.Phone;
import dev.blockphone.Settings;
import dev.blockphone.Shutter;
import dev.blockphone.ui.PhoneScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.minecraft.client.gui.screens.LevelLoadingScreen;

import net.minecraft.client.CameraType;

import java.nio.file.Files;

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
            check(context.computeOnClient(mc -> {
                try (var in = Files.newInputStream(Shutter.lastFile()); var photo = com.mojang.blaze3d.platform.NativeImage.read(in)) {
                    return photo.getHeight() > photo.getWidth();
                } catch (java.io.IOException e) {
                    return false;
                }
            }), "photo is not cut to the viewfinder");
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

            context.getInput().pressKey(o -> o.keyAttack);
            context.waitTicks(3);

            open(context, PhoneScreen.App.CALCULATOR);
            context.getInput().typeChars("12*3+4");
            context.getInput().pressKey(257); // Enter
            context.waitTicks(3);
            String answer = context.computeOnClient(mc -> PhoneScreen.calculator().shown());
            check(answer.equals("40"), "calculator said " + answer);
            shot(context, "12-calculator");

            open(context, PhoneScreen.App.STORE);
            context.runOnClient(mc -> Installs.start(PhoneScreen.App.RUNNER.name(), "Block Runner"));
            wait(context, 40);
            shot(context, "13-store-installing");
            check(context.computeOnClient(mc -> !Settings.installed("RUNNER")), "installed too fast");
            wait(context, 90);
            check(context.computeOnClient(mc -> Settings.installed("RUNNER")), "never installed");
            context.runOnClient(mc -> {
                for (PhoneScreen.App app : PhoneScreen.App.values()) {
                    if (app.game() != null) Settings.setInstalled(app.name(), true);
                }
                PhoneScreen.move(PhoneScreen.App.RUNNER, 0);
            });
            check(context.computeOnClient(mc -> PhoneScreen.apps().get(0) == PhoneScreen.App.RUNNER), "app did not move");
            open(context, PhoneScreen.App.HOME);
            shot(context, "14-home-with-games");
            for (PhoneScreen.App app : PhoneScreen.App.values()) {
                if (app.game() == null) continue;
                open(context, app);
                context.getInput().pressKey(32); // Space
                wait(context, 20);
                shot(context, "15-game-" + app.name().toLowerCase(java.util.Locale.ROOT));
                context.getInput().pressKey(256); // Esc
                context.waitTicks(3);
                check(context.computeOnClient(mc -> PhoneScreen.current() == PhoneScreen.App.HOME), "Esc did not leave the game");
            }

            open(context, PhoneScreen.App.YOUTUBE);
            wait(context, 100);
            shot(context, "16-youtube");
            open(context, PhoneScreen.App.COMPASS);
            wait(context, 5);
            shot(context, "17-compass");
            open(context, PhoneScreen.App.ALARM);
            shot(context, "18-alarm");

            // Turned on its side.
            context.runOnClient(mc -> Phone.turn());
            for (PhoneScreen.App app : new PhoneScreen.App[]{PhoneScreen.App.HOME, PhoneScreen.App.SETTINGS,
                    PhoneScreen.App.CALCULATOR, PhoneScreen.App.RUNNER}) {
                open(context, app);
                wait(context, 10);
                shot(context, "19-sideways-" + app.name().toLowerCase(java.util.Locale.ROOT));
            }
            open(context, PhoneScreen.App.HOME);
            context.setScreen(() -> null);
            wait(context, 10);
            shot(context, "20-sideways-in-hands");
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            wait(context, 10);
            shot(context, "21-sideways-third-person");
            context.runOnClient(mc -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                Phone.turn();
            });

            // One hand: the page stays up, Space swipes it and you do not jump.
            context.runOnClient(mc -> {
                mc.player.setXRot(0);
                Phone.zoom(mc);
            });
            context.waitTicks(3);
            open(context, PhoneScreen.App.BROWSER);
            wait(context, 20);
            context.runOnClient(mc -> ((PhoneScreen) mc.screen).go("data:text/html,<body style='margin:0;height:600vh'>"
                    + "<script>onscroll=()=>location.href='about:blank?swiped'</script></body>"));
            wait(context, 60);
            // While a web page is up, letters go to the page, so the button beside the phone is used.
            context.runOnClient(mc -> ((PhoneScreen) mc.screen).toOffhand());
            wait(context, 20);
            check(context.computeOnClient(mc -> Phone.offhand() && mc.screen == null), "did not move to the off hand");
            shot(context, "23-off-hand");
            double height = context.computeOnClient(mc -> mc.player.getY());
            context.getInput().pressKey(o -> o.keyJump);
            context.waitTicks(3);
            check(context.computeOnClient(mc -> mc.player.getY()) <= height + 0.01, "jumped instead of swiping");
            wait(context, 20);
            check(context.computeOnClient(mc -> Browser.get().getURL().endsWith("swiped")), "the page did not move");
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            wait(context, 10);
            shot(context, "24-off-hand-third-person");
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(BlockPhone.ZOOM);
            context.waitTicks(3);
            check(context.computeOnClient(mc -> mc.screen instanceof PhoneScreen), "could not zoom from one hand");
            // Closing the app closes its page.
            context.getInput().pressKey(256); // Esc
            wait(context, 20);
            check(context.computeOnClient(mc -> Browser.get().getURL().equals("about:blank")), "the page is still open");
            context.getInput().pressKey(BlockPhone.OFFHAND);
            context.waitTicks(3);
            check(context.computeOnClient(mc -> !Phone.offhand()), "did not go back to both hands");

            context.runOnClient(mc -> Phone.zoom(mc));
            context.waitTicks(3);
            open(context, PhoneScreen.App.TORCH);
            context.runOnClient(mc -> {
                if (Flashlight.on()) Flashlight.toggle();
                ((PhoneScreen) mc.screen).torchPressed();
            });
            wait(context, 20);
            check(context.computeOnClient(mc -> Flashlight.on() && Phone.offhand() && mc.screen == null),
                    "the torch did not move the phone to the off hand");
            shot(context, "27-torch-in-off-hand");
            context.runOnClient(mc -> Flashlight.toggle());
            context.getInput().pressKey(BlockPhone.OFFHAND);
            context.waitTicks(3);

            // The alarm rings when the Minecraft clock passes it (07:05 is tick 1083).
            world.getServer().runCommand("time set 1000");
            wait(context, 10);
            context.runOnClient(mc -> Alarms.save(java.util.List.of(new Alarms.Alarm(7 * 60 + 5, true))));
            wait(context, 10);
            // Test worlds keep the clock still, so move it past the alarm by hand.
            world.getServer().runCommand("time set 1100");
            for (int i = 0; i < 300 && context.computeOnClient(mc -> Alarms.ringing()) == null; i++) wait(context, 1);
            check(context.computeOnClient(mc -> Alarms.ringing()) != null, "alarm did not ring");
            shot(context, "22-alarm-ringing");
            context.runOnClient(mc -> Alarms.stop());
            context.setScreen(() -> null);

            context.runOnClient(mc -> Phone.powerOff(mc));
            wait(context, 30);
            stage(context, Phone.Stage.AWAY);
            shot(context, "26-away");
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
