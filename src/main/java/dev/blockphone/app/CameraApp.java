package dev.blockphone.app;

import dev.blockphone.Phone;
import dev.blockphone.Shutter;
import dev.blockphone.ui.CameraScreen;
import dev.blockphone.ui.RadialScreen.Action;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

public class CameraApp implements PhoneApp {
    @Override
    public String name() {
        return "Camera";
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.ENDER_EYE);
    }

    @Override
    public List<Action> controls(Minecraft mc) {
        return List.of(
                Action.of("Take photo", Items.PAINTING, () -> Shutter.shoot(mc, false, 0)),
                Action.of("Take selfie", Items.PLAYER_HEAD, () -> Shutter.shoot(mc, true, 0)),
                Action.of("3s selfie", Items.CLOCK, () -> Shutter.shoot(mc, true, 60)));
    }

    @Override
    public void openFullscreen(Minecraft mc) {
        mc.setScreen(new CameraScreen());
    }

    /** The last photo, cropped to fit the phone screen. */
    @Override
    public View view() {
        if (Shutter.photo() == null) return null;
        float photo = Shutter.photoAspect();
        float screen = Phone.aspect();
        float u = Math.min(1, screen / photo) / 2;
        float v = Math.min(1, photo / screen) / 2;
        return new View(Shutter.photo(), 0.5f - u, 0.5f - v, 0.5f + u, 0.5f + v);
    }
}
