package dev.blockphone.test;

import de.keksuccino.rinku.Rinku;
import dev.blockphone.Phone;
import dev.blockphone.Shutter;
import dev.blockphone.app.Apps;
import dev.blockphone.ui.BrowserScreen;
import dev.blockphone.ui.CameraScreen;
import dev.blockphone.ui.RadialScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.minecraft.client.gui.screens.LevelLoadingScreen;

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

            menu(context);
            shot(context, "01-menu-get-phone");
            choose(context, "Get phone");
            check(context.computeOnClient(mc -> Phone.holding()) == Phone.Holding.OFF_HAND, "no phone after Get phone");
            wait(context, 100);
            shot(context, "02-browser-in-hand");

            menu(context);
            shot(context, "03-menu-actions");
            choose(context, "Other hand");
            check(context.computeOnClient(mc -> Phone.holding()) == Phone.Holding.MAIN_HAND, "hand did not switch");
            menu(context);
            choose(context, "Turn upright");
            wait(context, 40);
            shot(context, "04-upright-main-hand");

            menu(context);
            choose(context, "Browser controls");
            shot(context, "05-browser-controls");
            choose(context, "Scroll down");
            context.setScreen(() -> null);

            context.getInput().pressKey(o -> o.keyUse);
            context.waitTicks(5);
            check(context.computeOnClient(mc -> mc.screen instanceof BrowserScreen), "browser did not open");
            wait(context, 40);
            shot(context, "06-browser-fullscreen");
            context.setScreen(() -> null);

            menu(context);
            choose(context, "Headphones on");
            menu(context);
            choose(context, "Apps");
            choose(context, "Camera");
            check(context.computeOnClient(mc -> Phone.app()) == Apps.CAMERA, "camera not selected");

            menu(context);
            choose(context, "Camera controls");
            choose(context, "Take selfie");
            wait(context, 40);
            check(context.computeOnClient(mc -> Shutter.lastFile() != null && Files.exists(Shutter.lastFile())), "selfie not saved");
            shot(context, "07-selfie-on-phone");

            context.getInput().pressKey(o -> o.keyUse);
            context.waitTicks(5);
            check(context.computeOnClient(mc -> mc.screen instanceof CameraScreen), "camera did not open");
            context.runOnClient(mc -> ((CameraScreen) mc.screen).flip());
            wait(context, 20);
            shot(context, "08-selfie-viewfinder");
            context.setScreen(() -> null);

            menu(context);
            choose(context, "Put away");
            check(context.computeOnClient(mc -> Phone.holding()) == Phone.Holding.AWAY, "phone not put away");
        }
        System.out.println("BLOCKPHONE TEST PASSED");
    }

    private static void menu(ClientGameTestContext context) {
        context.getInput().pressKey(o -> o.keySwapOffhand);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> mc.screen instanceof RadialScreen), "F did not open the menu");
    }

    private static void choose(ClientGameTestContext context, String label) {
        context.runOnClient(mc -> ((RadialScreen) mc.screen).choose(label));
        context.waitTicks(3);
        System.out.println("BLOCKPHONE chose " + label);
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
