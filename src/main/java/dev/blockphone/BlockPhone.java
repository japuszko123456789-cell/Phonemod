package dev.blockphone;

import dev.blockphone.net.Social;
import dev.blockphone.ui.CameraHud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class BlockPhone implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("blockphone", "phone"));
    public static final KeyMapping HEADPHONES = new KeyMapping("key.blockphone.headphones", GLFW.GLFW_KEY_H, CATEGORY);
    public static final KeyMapping FLIP_CAMERA = new KeyMapping("key.blockphone.flip", GLFW.GLFW_KEY_R, CATEGORY);

    @Override
    public void onInitializeClient() {
        KeyBindingHelper.registerKeyBinding(HEADPHONES);
        KeyBindingHelper.registerKeyBinding(FLIP_CAMERA);
        Settings.load();
        ClientTickEvents.START_CLIENT_TICK.register(Phone::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(Phone::tick);
        ClientTickEvents.END_CLIENT_TICK.register(Flashlight::tick);
        ClientTickEvents.END_CLIENT_TICK.register(Social::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Phone::reset));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("blockphone", "camera"), CameraHud::render);
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new HeadphonesLayer(avatar));
                helper.register(new HeldPhoneLayer(avatar));
            }
        });
    }
}
