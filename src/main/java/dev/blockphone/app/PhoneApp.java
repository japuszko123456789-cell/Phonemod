package dev.blockphone.app;

import dev.blockphone.ui.RadialScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** To add an app: implement this and put it in Apps.ALL. */
public interface PhoneApp {
    /** The part of a texture to show on the phone in your hand. */
    record View(Identifier texture, float u0, float v0, float u1, float v1) {}

    String name();

    ItemStack icon();

    /** Buttons in the circle menu, usable without going fullscreen. */
    List<RadialScreen.Action> controls(Minecraft mc);

    void openFullscreen(Minecraft mc);

    /** Null shows a blank screen. */
    View view();
}
